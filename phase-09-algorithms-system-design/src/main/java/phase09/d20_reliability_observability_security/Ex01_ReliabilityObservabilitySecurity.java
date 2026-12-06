package phase09.d20_reliability_observability_security;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Reliability, observability và security.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 20, câu 1–5 và Bài thực hành.
 * Cần làm trước: SLI/SLO, dependency budget, authn/authz, log/metric/trace và secret handling.
 * Cách làm: điền ANSWER Q1–Q5, điền dự đoán Q2/Q3 và cài {@link SimpleCircuitBreaker} cùng
 * {@link #sanitizeLogEntry(String, String, Map)} cho B1; chạy {@code Ex01_ReliabilityObservabilitySecurityTest}.
 * <p>
 * Lưu ý: {@link SimpleCircuitBreaker} là mô hình state machine tất định với đồng hồ giả lập
 * ({@code LongSupplier}), còn failure injection trên app Phase05 thật vẫn cần thực hiện tách biệt.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Vì sao p99 latency có thể quan trọng hơn average?
 *   Bắt đầu: cho 99 request nhanh và một request rất chậm.
 *   Tra cứu: tail latency, fan-out và latency SLO.
 *   Hoàn thành khi: ANSWER Q1 nêu average che đuôi phân bố nhưng percentile cần sample/window.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Timeout và circuit breaker giải quyết vấn đề khác nhau nào?
 *   Bắt đầu: khi breaker chuyển sang {@code HALF_OPEN} và request probe tiếp tục thất bại,
 *            breaker quay về trạng thái nào? Điền {@code Q2_BREAKER_STATE_ON_HALF_OPEN_FAILURE} (thay {@code null}).
 *   Tra cứu: per-call deadline, open/half-open và concurrency limit.
 *   Hoàn thành khi: test Q2 xanh và ANSWER Q2 không coi circuit breaker thay timeout hoặc capacity bound.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Cardinality cao trong metric có thể gây cost gì?
 *   Bắt đầu: với 1 endpoint và 100,000 user khác nhau, nếu gắn {@code userId} làm metric label,
 *            ta tạo ra tối thiểu bao nhiêu time series (so với 3 status class)?
 *            Điền {@code Q3_METRIC_SERIES_WITH_USER_ID_LABEL} (thay {@code null}).
 *   Tra cứu: time series, label combinations và retention/storage.
 *   Hoàn thành khi: test Q3 xanh và ANSWER Q3 có chi phí ingest/query và label thay thế bounded.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Correlation ID giúp điều tra luồng qua service thế nào?
 *   Bắt đầu: trace một request qua API, outbox và consumer.
 *   Tra cứu: propagation, structured log và trace context.
 *   Hoàn thành khi: ANSWER Q4 nối event nhưng không coi ID là quyền truy cập hay metric label.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Dữ liệu nào không nên ghi vào application log?
 *   Bắt đầu: kiểm tra header/token, body và exception path.
 *   Tra cứu: secrets, PII, least privilege, retention và redaction.
 *   Hoàn thành khi: ANSWER Q5 có allowlist thông tin an toàn và cả failure path.
 * <p>
 * B1 [CODE]: cài {@link SimpleCircuitBreaker} và {@link #sanitizeLogEntry(String, String, Map)}:
 *   <ul>
 *     <li>{@code SimpleCircuitBreaker(int failureThreshold, long openDurationMs, LongSupplier clockMillis)}:
 *         validate {@code failureThreshold >= 1}, {@code openDurationMs > 0}, {@code clockMillis != null}.
 *         {@code CLOSED -> OPEN} khi đạt {@code failureThreshold} lỗi liên tiếp (ghi {@code openedAtMillis});
 *         {@code OPEN -> HALF_OPEN} khi {@code clockMillis.getAsLong() - openedAtMillis >= openDurationMs};
 *         khi {@code OPEN} ném {@code IllegalStateException} không gọi {@code action};
 *         trong {@code HALF_OPEN}: thành công về {@code CLOSED} (reset lỗi), lỗi quay về {@code OPEN} với {@code openedAtMillis} mới.</li>
 *     <li>{@code sanitizeLogEntry(correlationId, message, attributes)}:
 *         validate {@code correlationId} non-blank, {@code message != null}, {@code attributes != null};
 *         thay {@code \r} và {@code \n} bằng {@code '_'} (chống CRLF log injection);
 *         mọi key attribute chứa (không phân biệt hoa thường) {@code "password"}, {@code "token"}, {@code "secret"}
 *         hoặc {@code "authorization"} bị che thành {@code "[REDACTED]"};
 *         sắp key theo thứ tự từ điển, trả chuỗi {@code "corr=<cid> msg=<msg> attrs={k1=v1, k2=v2}"}.</li>
 *   </ul>
 */
class Ex01_ReliabilityObservabilitySecurity {

    enum State {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    static final State Q2_BREAKER_STATE_ON_HALF_OPEN_FAILURE = State.OPEN; // SOLUTION-VALUE
    static final Integer Q3_METRIC_SERIES_WITH_USER_ID_LABEL = 100_000; // SOLUTION-VALUE

    static final class SimpleCircuitBreaker {

        private final int failureThreshold;
        private final long openDurationMs;
        private final LongSupplier clockMillis;
        private State state;
        private int consecutiveFailures;
        private long openedAtMillis;

        SimpleCircuitBreaker(int failureThreshold, long openDurationMs, LongSupplier clockMillis) {
            // SOLUTION-BEGIN throw B1
            if (failureThreshold < 1 || openDurationMs <= 0) {
                throw new IllegalArgumentException("failureThreshold >= 1 and openDurationMs > 0 required");
            }
            this.clockMillis = Objects.requireNonNull(clockMillis, "clockMillis");
            this.failureThreshold = failureThreshold;
            this.openDurationMs = openDurationMs;
            this.state = State.CLOSED;
            this.consecutiveFailures = 0;
            this.openedAtMillis = 0L;
            // SOLUTION-END
        }

        State currentState() {
            // SOLUTION-BEGIN throw B1
            if (state == State.OPEN && clockMillis.getAsLong() - openedAtMillis >= openDurationMs) {
                state = State.HALF_OPEN;
            }
            return state;
            // SOLUTION-END
        }

        <T> T execute(Supplier<T> action) {
            // SOLUTION-BEGIN throw B1
            Objects.requireNonNull(action, "action");
            State effective = currentState();
            if (effective == State.OPEN) {
                throw new IllegalStateException("Circuit breaker is OPEN");
            }
            try {
                T result = action.get();
                consecutiveFailures = 0;
                state = State.CLOSED;
                return result;
            } catch (RuntimeException failure) {
                if (effective == State.HALF_OPEN) {
                    state = State.OPEN;
                    openedAtMillis = clockMillis.getAsLong();
                    consecutiveFailures = failureThreshold;
                } else {
                    consecutiveFailures++;
                    if (consecutiveFailures >= failureThreshold) {
                        state = State.OPEN;
                        openedAtMillis = clockMillis.getAsLong();
                    }
                }
                throw failure;
            }
            // SOLUTION-END
        }
    }

    static String sanitizeLogEntry(String correlationId, String message, Map<String, String> attributes) {
        // SOLUTION-BEGIN throw B1
        if (correlationId == null || correlationId.isBlank()) {
            throw new IllegalArgumentException("correlationId must be non-blank");
        }
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(attributes, "attributes");
        TreeMap<String, String> sorted = new TreeMap<>(attributes);
        List<String> pairs = new ArrayList<>(sorted.size());
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            String key = Objects.requireNonNull(entry.getKey(), "attribute key");
            String lower = key.toLowerCase(Locale.ROOT);
            boolean sensitive = lower.contains("password") || lower.contains("token")
                    || lower.contains("secret") || lower.contains("authorization");
            String safeVal = sensitive
                    ? "[REDACTED]"
                    : (entry.getValue() == null ? "null" : stripCrlf(entry.getValue()));
            pairs.add(stripCrlf(key) + "=" + safeVal);
        }
        return "corr=" + stripCrlf(correlationId) + " msg=" + stripCrlf(message)
                + " attrs={" + String.join(", ", pairs) + "}";
        // SOLUTION-END
    }

    private static String stripCrlf(String value) {
        return value.replace('\r', '_').replace('\n', '_');
    }

    static String failureMatrixTemplate() {
        return "Scenario | Signal/SLI | Timeout/concurrency/load bound | User behavior | Recovery/owner/evidence\n"
                + "Slow dependency | | | |\nDB unavailable | | | |\nInstance loss | | | |\n"
                + "Authn/authz and record ownership:\nInput validation/rate limit:\n"
                + "Secret source/least privilege/log allowlist/retention:\n"
                + "Retry budget/backpressure/circuit recovery:\nAssumptions versus measured evidence:\n";
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Average có thể thấp dù nhóm request đuôi rất chậm, làm user timeout hoặc vi phạm SLO.
 * Fan-out chờ nhánh chậm nhất càng nhạy tail. p99 cần đủ mẫu/window và error/saturation đi kèm;
 * không dùng percentile từ vài mẫu làm bằng chứng chắc chắn hoặc lấy mean của các percentile.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Timeout chặn một call chờ quá budget; breaker ngừng gửi thêm khi dependency lỗi/chậm liên tục,
 * rồi probe half-open để hồi phục. Breaker không cancel mọi in-flight call, không thay timeout,
 * concurrency bound, retry budget hay xử lý lỗi nghiệp vụ; fallback vẫn phải giữ invariant.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Mỗi tổ hợp label tạo time series, user/request ID làm số series tăng lớn, tốn RAM, ingest,
 * storage/retention và query CPU, có thể mất signal do quota. Dùng route template/status class/owner bounded;
 * ID chi tiết thuộc log/trace với sampling và privacy policy, không metric label.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * ID được propagate qua request/event nối structured log và trace của cùng luồng, giúp tìm điểm lỗi/chậm.
 * Validate/bound ID do client cung cấp hoặc tạo ID mới để tránh log injection; không chứa PII.
 * ID không chứng minh identity/authorization và không dùng làm high-cardinality metric label.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không log password, bearer/JWT, API key, cookie/session, connection-string secret, payment data
 * hoặc PII/raw request/response body không cần thiết; exception/URL cũng có thể lộ chúng.
 * Allowlist route template/status/error code/duration và correlation ID đã kiểm tra; redaction,
 * access control/retention/audit theo requirement, không dựa vào debug flag để bảo vệ secret.
 * SOLUTION-END
 */
/* MODEL B1:
 * SOLUTION-BEGIN
 * Bảng giả định, chưa injection trên app thật:
 * dependency chậm | p95/p99, timeout, saturation | per-call deadline trong request budget + bulkhead
 * | lỗi ổn định hoặc fallback chỉ khi an toàn | giảm tải, probe bounded, retry jitter có cap.
 * DB unavailable | acquisition error, DB health, HTTP errors | short timeout + queue/concurrency bound
 * | không xác nhận order chưa commit, không fallback inventory stale | reconnect/backoff, reconcile unknown commit.
 * mất instance | health/LB errors và tải instance còn sống | shared quota/pool budget, drain
 * | idempotent retry có deadline, không phụ thuộc session memory | LB loại instance, rollout/restart và kiểm capacity.
 * Authn/authz kiểm record owner ở server, input bound/rate limit trước effect; secrets từ env/store least privilege.
 * Log allowlist không token/body/PII; correlation ID bounded, metrics label bounded; recovery có owner và SLO.
 * Bounded local pool measurement đã chạy; xem README và evidence/2026-10-05-pool-comparison/measurement.txt.
 * Failure injection vẫn NOT RUN; phép đo này không xác nhận production SLO hay failure behavior.
 * SOLUTION-END
 */
