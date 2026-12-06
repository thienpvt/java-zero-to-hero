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
    static final RetryRisk Q1_RETRY_AFTER_TIMEOUT_RISK = null;

    // Q2 — Kết quả trả cho request thứ 2 đến khi request đầu vẫn IN_PROGRESS.
    static final Status Q2_CONCURRENT_IN_PROGRESS_OUTCOME = null;

    // Q5 — Rủi ro khi chỉ giữ idempotency ở Redis TTL ngắn mà không có DB ledger.
    static final RedisExpiryRisk Q5_REDIS_ONLY_EXPIRY_RISK = null;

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
            throw new UnsupportedOperationException("TODO Q3");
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
            throw new UnsupportedOperationException("TODO Q4");
        }
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
