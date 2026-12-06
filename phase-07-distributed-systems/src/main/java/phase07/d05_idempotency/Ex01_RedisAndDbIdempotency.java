package phase07.d05_idempotency;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.Supplier;
import javax.sql.DataSource;

/**
 * Idempotency — Bài 5: Redis IN_PROGRESS Lock + Payload Hash + PostgreSQL Idempotency Ledger.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 5, câu 1–5.
 * Chạy trên Redis thật và PostgreSQL 18 thật qua {@code DistributedContainers}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@link RedisIdempotencyStore#execute(RedisCommands, String, String, long, long, Supplier)}:
 *     <ul>
 *       <li>Validate {@code redis != null}, {@code idempotencyKey} non-blank, {@code payloadHash} non-blank và không chứa {@code '\n'},
 *           {@code lockTtlMillis > 0}, {@code resultTtlMillis > 0}, {@code operation != null}.</li>
 *       <li>Key Redis: {@code "idem:" + idempotencyKey}. Dùng {@code SET key ("IN_PROGRESS:" + payloadHash) NX PX lockTtlMillis}.</li>
 *       <li>Nếu giành được lock: chạy {@code operation.get()}. Thành công -> lưu {@code "DONE:" + payloadHash + "\n" + result}
 *           với {@code PX resultTtlMillis} và trả {@link Status#EXECUTED}. Nếu {@code operation.get()} ném {@link RuntimeException}
 *           -> nhả lock bằng Lua CAS (chỉ xóa nếu giá trị vẫn là {@code "IN_PROGRESS:" + payloadHash}) rồi ném lại lỗi.</li>
 *       <li>Nếu không giành được lock: đọc {@code GET key}. Nếu bắt đầu bằng {@code "IN_PROGRESS:"} -> trả
 *           {@link Status#PAYLOAD_MISMATCH} nếu hash khác, ngược lại {@link Status#IN_PROGRESS_CONFLICT}.
 *           Nếu bắt đầu bằng {@code "DONE:"} -> tách hash trước {@code '\n'} và result sau {@code '\n'}:
 *           trả {@link Status#REPLAYED} nếu hash khớp, {@link Status#PAYLOAD_MISMATCH} nếu hash khác.</li>
 *     </ul>
 *   </li>
 *   <li>{@link DbIdempotencyLedger#chargeOrderIdempotently(DataSource, String, String, String, long)}:
 *     <ul>
 *       <li>Validate {@code ds != null}, {@code idempotencyKey}, {@code payloadHash}, {@code orderId} non-blank, {@code amountCents > 0}.</li>
 *       <li>Trong 1 transaction PostgreSQL ({@code setAutoCommit(false)}):
 *           {@code INSERT INTO idempotency_records(idem_key, payload_hash, response_body) VALUES (?, ?, '') ON CONFLICT (idem_key) DO NOTHING}.
 *           Nếu insert được 1 dòng -> ghi {@code ledger_charges(order_id, amount_cents)}, cập nhật {@code response_body = "CHARGED:" + orderId + ":" + amountCents},
 *           commit và trả {@link Status#EXECUTED}.
 *           Nếu 0 dòng -> đọc {@code payload_hash, response_body} từ {@code idempotency_records}: khớp hash trả {@link Status#REPLAYED},
 *           lệch hash trả {@link Status#PAYLOAD_MISMATCH}. Mọi lỗi đều rollback nguyên tử (gắn {@code addSuppressed} nếu rollback lỗi).</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Khi client gửi request thanh toán và server đã xử lý xong nhưng response bị rớt mạng, retry không có {@code Idempotency-Key} gây lỗi gì?
 *   Bắt đầu   : điền {@code Q1_RETRY_AFTER_TIMEOUT_RISK} bằng {@link RetryRisk}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và giải thích rõ retry từ client là giao dịch at-least-once.
 * <p>
 * Q2 [DỰ ĐOÁN] Nếu hai request có cùng {@code Idempotency-Key} đến song song cùng thời điểm, server nên xử lý request thứ hai thế nào?
 *   Bắt đầu   : điền {@code Q2_CONCURRENT_IN_PROGRESS_OUTCOME} bằng {@link Status}.
 *   Kiểm chứng: chạy {@code q02_prediction} và viết {@code ANSWER Q2}.
 *   Hoàn thành khi: test xanh và giải thích vì sao không được chạy song song lần 2.
 * <p>
 * Q3 [CODE] Vì sao server phải so sánh {@code payloadHash} khi nhận request trùng {@code Idempotency-Key} và xóa lock khi lỗi transient?
 *   Bắt đầu   : cài {@link RedisIdempotencyStore#execute(RedisCommands, String, String, long, long, Supplier)}.
 *   Kiểm chứng: chạy {@code q03_redisIdempotencyHandlesReplayMismatchConflictAndTransientRelease} trên Redis thật và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: replay trả kết quả cũ, đổi payload trả {@code PAYLOAD_MISMATCH}, lock lỗi transient được nhả bằng Lua CAS.
 * <p>
 * Q4 [CODE] Vì sao chỉ dựa vào Redis TTL mà không lưu idempotency record trong DB vẫn có lỗ hổng đối với giao dịch quan trọng?
 *   Bắt đầu   : cài {@link DbIdempotencyLedger#chargeOrderIdempotently(DataSource, String, String, String, long)}.
 *   Kiểm chứng: chạy {@code q04_dbIdempotencyLedgerIsAtomicWithBusinessWrite} trên PostgreSQL thật và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: retry không trừ trùng, lỗi ghi nghiệp vụ rollback luôn bản ghi idempotency.
 * <p>
 * Q5 [DỰ ĐOÁN] Nếu chỉ dùng Redis TTL ngắn để chống trùng, điều gì xảy ra sau khi key hết hạn hoặc bị eviction nếu client retry lại?
 *   Bắt đầu   : điền {@code Q5_REDIS_ONLY_EXPIRY_RISK} bằng {@link RedisExpiryRisk}.
 *   Kiểm chứng: chạy {@code q05_prediction} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: test xanh và nêu rõ vai trò tầng Redis (nhanh) kết hợp DB ledger (bền vững).
 */
public final class Ex01_RedisAndDbIdempotency {

    public enum RetryRisk {
        SERVER_AUTO_ROLLS_BACK_ON_NETWORK_DROP,
        DUPLICATE_SIDE_EFFECT_WITHOUT_IDEMPOTENCY,
        TCP_GUARANTEES_EXACTLY_ONCE_DELIVERY
    }

    public enum Status {
        EXECUTED,
        REPLAYED,
        IN_PROGRESS_CONFLICT,
        PAYLOAD_MISMATCH
    }

    public enum RedisExpiryRisk {
        POSTGRES_BLOCKS_ALL_RETRIES_FOREVER,
        REEXECUTION_AFTER_TTL_OR_EVICTION,
        REDIS_NEVER_EVICTS_KEYS
    }

    public record IdempotencyOutcome(Status status, String result) {
    }

    // Q1 — Rủi ro khi retry sau timeout mà không có Idempotency-Key.
    static final RetryRisk Q1_RETRY_AFTER_TIMEOUT_RISK = RetryRisk.DUPLICATE_SIDE_EFFECT_WITHOUT_IDEMPOTENCY; // SOLUTION-VALUE

    // Q2 — Kết quả trả cho request thứ 2 đến khi request đầu vẫn IN_PROGRESS.
    static final Status Q2_CONCURRENT_IN_PROGRESS_OUTCOME = Status.IN_PROGRESS_CONFLICT; // SOLUTION-VALUE

    // Q5 — Rủi ro khi chỉ giữ idempotency ở Redis TTL ngắn mà không có DB ledger.
    static final RedisExpiryRisk Q5_REDIS_ONLY_EXPIRY_RISK = RedisExpiryRisk.REEXECUTION_AFTER_TTL_OR_EVICTION; // SOLUTION-VALUE

    private Ex01_RedisAndDbIdempotency() {
    }

    public static final class RedisIdempotencyStore {

        private static final String RELEASE_IF_MATCH_LUA =
                "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";

        private RedisIdempotencyStore() {
        }

        public static IdempotencyOutcome execute(
                RedisCommands<String, String> redis,
                String idempotencyKey,
                String payloadHash,
                long lockTtlMillis,
                long resultTtlMillis,
                Supplier<String> operation) {
            // SOLUTION-BEGIN throw Q3
            if (redis == null || idempotencyKey == null || idempotencyKey.isBlank()
                    || payloadHash == null || payloadHash.isBlank() || payloadHash.contains("\n")
                    || lockTtlMillis <= 0 || resultTtlMillis <= 0 || operation == null) {
                throw new IllegalArgumentException("Invalid Redis idempotency arguments");
            }
            String redisKey = "idem:" + idempotencyKey;
            String inProgressValue = "IN_PROGRESS:" + payloadHash;
            String lockReply = redis.set(redisKey, inProgressValue, SetArgs.Builder.nx().px(lockTtlMillis));
            if ("OK".equals(lockReply)) {
                try {
                    String result = operation.get();
                    if (result == null) {
                        result = "";
                    }
                    redis.set(redisKey, "DONE:" + payloadHash + "\n" + result,
                            SetArgs.Builder.px(resultTtlMillis));
                    return new IdempotencyOutcome(Status.EXECUTED, result);
                } catch (RuntimeException ex) {
                    redis.eval(RELEASE_IF_MATCH_LUA, ScriptOutputType.INTEGER,
                            new String[] {redisKey}, inProgressValue);
                    throw ex;
                }
            }

            String existing = redis.get(redisKey);
            if (existing == null || existing.startsWith("IN_PROGRESS:")) {
                if (existing != null && existing.startsWith("IN_PROGRESS:")) {
                    String lockedHash = existing.substring("IN_PROGRESS:".length());
                    if (!lockedHash.equals(payloadHash)) {
                        return new IdempotencyOutcome(Status.PAYLOAD_MISMATCH, null);
                    }
                }
                return new IdempotencyOutcome(Status.IN_PROGRESS_CONFLICT, null);
            }
            if (existing.startsWith("DONE:")) {
                int nl = existing.indexOf('\n');
                if (nl < 0) {
                    throw new IllegalStateException("Corrupt idempotency record for " + redisKey);
                }
                String storedHash = existing.substring("DONE:".length(), nl);
                String storedResult = existing.substring(nl + 1);
                if (!storedHash.equals(payloadHash)) {
                    return new IdempotencyOutcome(Status.PAYLOAD_MISMATCH, null);
                }
                return new IdempotencyOutcome(Status.REPLAYED, storedResult);
            }
            throw new IllegalStateException("Unexpected idempotency state: " + existing);
            // SOLUTION-END
        }
    }

    public static final class DbIdempotencyLedger {

        private DbIdempotencyLedger() {
        }

        public static IdempotencyOutcome chargeOrderIdempotently(
                DataSource ds,
                String idempotencyKey,
                String payloadHash,
                String orderId,
                long amountCents) throws SQLException {
            // SOLUTION-BEGIN throw Q4
            if (ds == null || idempotencyKey == null || idempotencyKey.isBlank()
                    || payloadHash == null || payloadHash.isBlank()
                    || orderId == null || orderId.isBlank() || amountCents <= 0) {
                throw new IllegalArgumentException("Invalid DB idempotency arguments");
            }
            try (Connection conn = ds.getConnection()) {
                boolean prevAuto = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try {
                    int inserted;
                    try (PreparedStatement insIdem = conn.prepareStatement(
                            "INSERT INTO idempotency_records(idem_key, payload_hash, response_body) "
                                    + "VALUES (?, ?, '') ON CONFLICT (idem_key) DO NOTHING")) {
                        insIdem.setString(1, idempotencyKey);
                        insIdem.setString(2, payloadHash);
                        inserted = insIdem.executeUpdate();
                    }

                    IdempotencyOutcome outcome;
                    if (inserted == 1) {
                        try (PreparedStatement insCharge = conn.prepareStatement(
                                "INSERT INTO ledger_charges(order_id, amount_cents) VALUES (?, ?)")) {
                            insCharge.setString(1, orderId);
                            insCharge.setLong(2, amountCents);
                            insCharge.executeUpdate();
                        }
                        String response = "CHARGED:" + orderId + ":" + amountCents;
                        try (PreparedStatement upd = conn.prepareStatement(
                                "UPDATE idempotency_records SET response_body = ? WHERE idem_key = ?")) {
                            upd.setString(1, response);
                            upd.setString(2, idempotencyKey);
                            upd.executeUpdate();
                        }
                        outcome = new IdempotencyOutcome(Status.EXECUTED, response);
                    } else {
                        try (PreparedStatement sel = conn.prepareStatement(
                                "SELECT payload_hash, response_body FROM idempotency_records WHERE idem_key = ?")) {
                            sel.setString(1, idempotencyKey);
                            try (ResultSet rs = sel.executeQuery()) {
                                if (!rs.next()) {
                                    throw new IllegalStateException("Missing idempotency record after conflict");
                                }
                                String storedHash = rs.getString(1);
                                String storedResponse = rs.getString(2);
                                outcome = storedHash.equals(payloadHash)
                                        ? new IdempotencyOutcome(Status.REPLAYED, storedResponse)
                                        : new IdempotencyOutcome(Status.PAYLOAD_MISMATCH, null);
                            }
                        }
                    }
                    conn.commit();
                    return outcome;
                } catch (Throwable ex) {
                    try {
                        conn.rollback();
                    } catch (Throwable rbEx) {
                        ex.addSuppressed(rbEx);
                    }
                    throw ex;
                } finally {
                    try {
                        conn.setAutoCommit(prevAuto);
                    } catch (SQLException ignored) {
                    }
                }
            }
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Mạng chỉ giao tiếp ở mức gói tin; nếu server đã commit thanh toán rồi response bị rớt do timeout, client
 * không thể biết request đã chạy hay chưa và sẽ retry. Không có Idempotency-Key, server coi retry là yêu cầu
 * mới và trừ tiền hoặc tạo đơn hàng lần thứ hai.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Khi request đầu còn đang chạy (trạng thái IN_PROGRESS), request trùng khóa thứ hai không được phép chạy
 * song song cũng như chưa có kết quả để replay. Server phải từ chối bằng xung đột tạm thời (409 Conflict /
 * 425 Too Early) để client đợi rồi thử lại sau.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * So sánh payloadHash phát hiện lỗi client tái sử dụng nhầm Idempotency-Key cho một payload hoàn toàn khác,
 * tránh trả nhầm kết quả cũ. Còn khi thao tác gặp lỗi transient và chưa commit, phải xóa key lock bằng Lua
 * CAS đúng token đang giữ để lần retry hợp lệ tiếp theo không bị kẹt IN_PROGRESS tới hết TTL.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Redis nằm ngoài biên ACID của PostgreSQL: nếu ghi DB thành công mà ghi kết quả lên Redis bị lỗi hoặc
 * Redis mất key khi failover/eviction, hệ thống mất vết idempotency. Lưu idempotency_records cùng một
 * transaction với bảng nghiệp vụ bảo đảm hai trạng thái luôn đồng bộ tuyệt đối khi commit hoặc rollback.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Khi Redis TTL hết hạn hoặc Redis evict key dưới áp lực RAM, retry muộn hoặc replay sự kiện sẽ không thấy
 * khóa cũ và thực thi lại giao dịch từ đầu. Vì vậy Redis phù hợp làm lớp chặn nhanh ở edge, còn DB ledger
 * (hoặc khóa duy nhất nghiệp vụ như unique order_id) giữ bất biến lâu dài.
 * SOLUTION-END
 */
