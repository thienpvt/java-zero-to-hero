package phase07.d09_circuit_breaker;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Circuit Breaker — Bài 9: Sliding Window, Slow-Call Detection và Phân loại Exception 4xx vs 5xx.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 9, câu 1–5. Thuần JVM deterministic (&lt; 10ms, clock tiêm vào).
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@link BreakerConfig}: {@code windowSize >= 1}, {@code 1 <= minimumCalls <= windowSize},
 *       {@code 1 <= failureRateThresholdPct <= 100}, {@code openWaitMillis >= 1},
 *       {@code permittedHalfOpenCalls >= 1}, {@code slowCallThresholdMillis >= 1}.</li>
 *   <li>{@code isCountedAsDownstreamFailure(Throwable ex)}:
 *     <ul>
 *       <li>Validate {@code ex != null}.</li>
 *       <li>{@link BusinessValidationException} (đại diện lỗi client 4xx) trả về {@code false} (IGNORED —
 *           vẫn trả lỗi cho caller nhưng KHÔNG làm tăng failure rate).</li>
 *       <li>Mọi lỗi hạ tầng khác (như {@link DownstreamException}, timeout, runtime exception) trả về {@code true}.</li>
 *     </ul>
 *   </li>
 *   <li>{@link SlidingWindowCircuitBreaker#execute(Supplier)}:
 *     <ul>
 *       <li>Kiểm tra trạng thái hiện tại theo {@code nowMillis.getAsLong()}:
 *           nếu đang {@code OPEN} và đã qua {@code openWaitMillis} kể từ lúc mở mạch, chuyển sang {@code HALF_OPEN}
 *           (reset bộ đếm probe). Nếu vẫn {@code OPEN}, ném {@link CircuitOpenException} ngay (fail-fast).</li>
 *       <li>Ở {@code HALF_OPEN}, chỉ cho phép tối đa {@code permittedHalfOpenCalls} lượt thăm dò;
 *           vượt quá ném {@link CircuitOpenException}.</li>
 *       <li>Đo thời gian thực thi {@code elapsed = nowMillis.getAsLong() - start}.
 *           Nếu ném {@link BusinessValidationException} -> ném thẳng ra ngoài, không ghi vào cửa sổ và không đổi trạng thái.</li>
 *       <li>Nếu ném exception hạ tầng -> ghi thất bại; nếu thành công nhưng {@code elapsed >= slowCallThresholdMillis}
 *           -> coi như slow-call thất bại; ngược lại ghi thành công.</li>
 *       <li>Ở {@code CLOSED}: thêm kết quả vào cửa sổ trượt tối đa {@code windowSize}. Khi đủ {@code minimumCalls}
 *           và {@code (failures * 100.0 / window.size()) >= failureRateThresholdPct} -> chuyển sang {@code OPEN}.</li>
 *       <li>Ở {@code HALF_OPEN}: bất kỳ lỗi/slow-call nào -> quay ngay về {@code OPEN};
 *           đủ {@code permittedHalfOpenCalls} probe thành công -> đóng về {@code CLOSED} và xóa cửa sổ cũ.</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Circuit Breaker giải quyết vấn đề gì mà Retry không giải quyết được (thậm chí làm nặng thêm)?
 *   Bắt đầu   : điền {@code Q1_CIRCUIT_BREAKER_GOAL} bằng {@link BreakerGoal}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và phân biệt rõ vai trò fail-fast của breaker với retry.
 * <p>
 * Q2 [DỰ ĐOÁN] Khi hết thời gian chờ {@code openWaitMillis}, trạng thái {@code OPEN} chuyển sang trạng thái nào?
 *   Bắt đầu   : điền {@code Q2_STATE_AFTER_OPEN_WAIT} bằng {@link BreakerState}.
 *   Kiểm chứng: chạy {@code q02_prediction} và viết {@code ANSWER Q2}.
 *   Hoàn thành khi: test xanh và mô tả cơ chế thăm dò có kiểm soát của {@code HALF_OPEN}.
 * <p>
 * Q3 [CODE] Tại sao {@code minimumCalls} và {@code slowCallThresholdMillis} cần thiết cho Sliding Window Circuit Breaker?
 *   Bắt đầu   : cài {@link SlidingWindowCircuitBreaker#execute(Supplier)}.
 *   Kiểm chứng: chạy {@code q03_slidingWindowTransitionsClosedOpenHalfOpenAndDetectsSlowCalls} và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: không mở mạch sớm trước {@code minimumCalls}, slow call mở mạch đúng ngưỡng, fail-fast khi {@code OPEN} và đóng lại sau {@code HALF_OPEN}.
 * <p>
 * Q4 [CODE] Vì sao lỗi nghiệp vụ 4xx ({@link BusinessValidationException}) phải được cấu hình là {@code IGNORED} thay vì tính là failure?
 *   Bắt đầu   : cài {@code isCountedAsDownstreamFailure(Throwable)}.
 *   Kiểm chứng: chạy {@code q04_business4xxExceptionsNeverTripCircuitBreaker} và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: 10 lỗi {@link BusinessValidationException} liên tiếp vẫn giữ mạch ở trạng thái {@code CLOSED}.
 * <p>
 * Q5 [DỰ ĐOÁN] Nếu cấu hình circuit breaker tính cả lỗi 400/404 từ client vào failure rate thì rủi ro vận hành nào xảy ra?
 *   Bắt đầu   : điền {@code Q5_COUNTING_4XX_RISK} bằng {@link Counting4xxRisk}.
 *   Kiểm chứng: chạy {@code q05_prediction} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: test xanh và nêu rõ cách phân tách lỗi client vs lỗi hạ tầng.
 */
public final class Ex01_SlidingWindowCircuitBreaker {

    public enum BreakerGoal {
        INCREASE_RETRIES_WHEN_DOWNSTREAM_IS_DOWN,
        FAIL_FAST_AND_PROTECT_DEGRADED_DOWNSTREAM,
        PERSIST_FAILED_REQUESTS_TO_DISK
    }

    public enum BreakerState {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    public enum Counting4xxRisk {
        CLIENT_ERRORS_FALSELY_TRIP_BREAKER_FOR_ALL_USERS,
        BREAKER_STAYS_CLOSED_FOREVER,
        SERVER_AUTO_FIXES_INVALID_CLIENT_INPUT
    }

    public static final class BusinessValidationException extends RuntimeException {
        public BusinessValidationException(String message) {
            super(message);
        }
    }

    public static final class DownstreamException extends RuntimeException {
        public DownstreamException(String message) {
            super(message);
        }
    }

    public static final class CircuitOpenException extends RuntimeException {
        public CircuitOpenException(String message) {
            super(message);
        }
    }

    public record BreakerConfig(
            int windowSize,
            int minimumCalls,
            int failureRateThresholdPct,
            long openWaitMillis,
            int permittedHalfOpenCalls,
            long slowCallThresholdMillis) {

        public BreakerConfig {
            if (windowSize < 1 || minimumCalls < 1 || minimumCalls > windowSize) {
                throw new IllegalArgumentException("Invalid windowSize or minimumCalls");
            }
            if (failureRateThresholdPct < 1 || failureRateThresholdPct > 100) {
                throw new IllegalArgumentException("failureRateThresholdPct must be in 1..100");
            }
            if (openWaitMillis < 1 || permittedHalfOpenCalls < 1 || slowCallThresholdMillis < 1) {
                throw new IllegalArgumentException("openWaitMillis, permittedHalfOpenCalls, slowCallThresholdMillis must be >= 1");
            }
        }
    }

    // Q1 — Mục tiêu cốt lõi của Circuit Breaker.
    static final BreakerGoal Q1_CIRCUIT_BREAKER_GOAL = BreakerGoal.FAIL_FAST_AND_PROTECT_DEGRADED_DOWNSTREAM; // SOLUTION-VALUE

    // Q2 — Trạng thái chuyển tiếp sau khi hết openWaitMillis.
    static final BreakerState Q2_STATE_AFTER_OPEN_WAIT = BreakerState.HALF_OPEN; // SOLUTION-VALUE

    // Q5 — Rủi ro khi tính nhầm lỗi 4xx của client vào failure rate của circuit breaker.
    static final Counting4xxRisk Q5_COUNTING_4XX_RISK = Counting4xxRisk.CLIENT_ERRORS_FALSELY_TRIP_BREAKER_FOR_ALL_USERS; // SOLUTION-VALUE

    private Ex01_SlidingWindowCircuitBreaker() {
    }

    public static boolean isCountedAsDownstreamFailure(Throwable failure) {
        // SOLUTION-BEGIN throw Q4
        if (failure == null) {
            throw new IllegalArgumentException("failure must not be null");
        }
        return !(failure instanceof BusinessValidationException);
        // SOLUTION-END
    }

    public static final class SlidingWindowCircuitBreaker {

        private final BreakerConfig config;
        private final LongSupplier nowMillis;
        private final Deque<Boolean> window = new ArrayDeque<>();
        private BreakerState state = BreakerState.CLOSED;
        private long openedAtMillis = 0L;
        private int halfOpenAttempts = 0;
        private int halfOpenSuccesses = 0;

        public SlidingWindowCircuitBreaker(BreakerConfig config, LongSupplier nowMillis) {
            if (config == null || nowMillis == null) {
                throw new IllegalArgumentException("config and nowMillis must not be null");
            }
            this.config = config;
            this.nowMillis = nowMillis;
        }

        public synchronized BreakerState state() {
            refreshOpenTimeoutIfElapsed();
            return state;
        }

        public <T> T execute(Supplier<T> supplier) {
            // SOLUTION-BEGIN throw Q3
            if (supplier == null) {
                throw new IllegalArgumentException("supplier must not be null");
            }
            BreakerState entryState;
            synchronized (this) {
                refreshOpenTimeoutIfElapsed();
                if (state == BreakerState.OPEN) {
                    throw new CircuitOpenException("Circuit breaker is OPEN");
                }
                if (state == BreakerState.HALF_OPEN) {
                    if (halfOpenAttempts >= config.permittedHalfOpenCalls()) {
                        throw new CircuitOpenException("HALF_OPEN probe limit reached");
                    }
                    halfOpenAttempts++;
                }
                entryState = state;
            }

            long start = nowMillis.getAsLong();
            try {
                T result = supplier.get();
                long elapsed = Math.max(0L, nowMillis.getAsLong() - start);
                boolean isSlow = elapsed >= config.slowCallThresholdMillis();
                recordOutcome(entryState, isSlow);
                return result;
            } catch (RuntimeException ex) {
                if (!isCountedAsDownstreamFailure(ex)) {
                    synchronized (this) {
                        if (entryState == BreakerState.HALF_OPEN && halfOpenAttempts > 0) {
                            halfOpenAttempts--;
                        }
                    }
                    throw ex;
                }
                recordOutcome(entryState, true);
                throw ex;
            }
            // SOLUTION-END
        }

        private void refreshOpenTimeoutIfElapsed() {
            if (state == BreakerState.OPEN
                    && nowMillis.getAsLong() - openedAtMillis >= config.openWaitMillis()) {
                state = BreakerState.HALF_OPEN;
                halfOpenAttempts = 0;
                halfOpenSuccesses = 0;
            }
        }

        private synchronized void recordOutcome(BreakerState entryState, boolean failedOrSlow) {
            if (entryState == BreakerState.HALF_OPEN) {
                if (failedOrSlow) {
                    state = BreakerState.OPEN;
                    openedAtMillis = nowMillis.getAsLong();
                    halfOpenAttempts = 0;
                    halfOpenSuccesses = 0;
                } else {
                    halfOpenSuccesses++;
                    if (halfOpenSuccesses >= config.permittedHalfOpenCalls()) {
                        state = BreakerState.CLOSED;
                        window.clear();
                        halfOpenAttempts = 0;
                        halfOpenSuccesses = 0;
                    }
                }
                return;
            }
            if (state != BreakerState.CLOSED) {
                return;
            }
            if (window.size() == config.windowSize()) {
                window.removeFirst();
            }
            window.addLast(failedOrSlow);
            if (window.size() >= config.minimumCalls()) {
                long failures = window.stream().filter(Boolean::booleanValue).count();
                double ratePct = (failures * 100.0) / window.size();
                if (ratePct >= config.failureRateThresholdPct()) {
                    state = BreakerState.OPEN;
                    openedAtMillis = nowMillis.getAsLong();
                }
            }
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Khi downstream đã quá tải hoặc sập, Retry tiếp tục dội thêm request làm downstream chết hẳn và giữ thread
 * của caller chờ timeout. Circuit Breaker ngắt mạch để fail-fast tức thì, bảo vệ tài nguyên thread ở
 * caller và tạo khoảng nghỉ cho downstream hồi phục.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Sau khi hết thời gian chờ openWaitMillis, mạch chuyển từ OPEN sang HALF_OPEN để cho phép một số lượng nhỏ
 * request thăm dò (permittedHalfOpenCalls) đi qua. Nếu toàn bộ lượt thăm dò thành công, mạch đóng về
 * CLOSED; nếu có bất kỳ lỗi hoặc slow-call nào, mạch quay lại OPEN ngay lập tức.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * minimumCalls ngăn tình trạng mới có 1-2 request lúc khởi động gặp lỗi đã nhảy sang OPEN (nhiễu thống kê).
 * slowCallThresholdMillis bắt được trạng thái downstream treo chậm (grey failure) mà không ném exception,
 * vốn có thể làm cạn toàn bộ thread pool của ứng dụng gọi.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Lỗi 4xx như dữ liệu đầu vào không hợp lệ là lỗi hợp đồng từ phía client, trong khi dịch vụ downstream
 * vẫn hoàn toàn khỏe mạnh. Đánh dấu nhóm ngoại lệ này là IGNORED bảo đảm lỗi trả đúng cho client nhưng
 * không làm sai lệch chỉ số sức khỏe của downstream.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Nếu đếm lỗi 400/404 vào tỷ lệ lỗi của breaker, chỉ cần một client hoặc bot gửi hàng loạt request sai định
 * dạng là circuit breaker sẽ mở OPEN, cắt đứt dịch vụ đối với toàn bộ người dùng hợp lệ khác (tự tạo DoS).
 * SOLUTION-END
 */
