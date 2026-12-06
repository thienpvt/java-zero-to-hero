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

    static final State Q2_BREAKER_STATE_ON_HALF_OPEN_FAILURE = null;
    static final Integer Q3_METRIC_SERIES_WITH_USER_ID_LABEL = null;

    static final class SimpleCircuitBreaker {

        private final int failureThreshold;
        private final long openDurationMs;
        private final LongSupplier clockMillis;
        private State state;
        private int consecutiveFailures;
        private long openedAtMillis;

        SimpleCircuitBreaker(int failureThreshold, long openDurationMs, LongSupplier clockMillis) {
            throw new UnsupportedOperationException("TODO B1");
        }

        State currentState() {
            throw new UnsupportedOperationException("TODO B1");
        }

        <T> T execute(Supplier<T> action) {
            throw new UnsupportedOperationException("TODO B1");
        }
    }

    static String sanitizeLogEntry(String correlationId, String message, Map<String, String> attributes) {
        throw new UnsupportedOperationException("TODO B1");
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
/* MODEL B1:
 *
 */
