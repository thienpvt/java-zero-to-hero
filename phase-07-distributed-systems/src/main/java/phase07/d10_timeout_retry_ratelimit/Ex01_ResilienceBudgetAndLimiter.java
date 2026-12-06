package phase07.d10_timeout_retry_ratelimit;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Resilience Budget & Rate Limiting — Bài 10: Deadline, Full-Jitter Retry Budget, Bulkhead và Redis Lua Rate Limiter.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 10, câu 1–5.
 * Kết hợp cơ chế JVM deterministic (&lt; 10ms) và Redis Atomic Lua Rate Limiter trên Redis thật.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code computeFullJitterBackoffMs(attempt, baseDelayMs, maxDelayMs, randomUnit)}:
 *     <ul>
 *       <li>Validate {@code attempt >= 1}, {@code baseDelayMs > 0}, {@code maxDelayMs >= baseDelayMs},
 *           {@code 0.0 <= randomUnit < 1.0} (không NaN).</li>
 *       <li>Tính {@code cap = min(maxDelayMs, baseDelayMs * 2^(attempt - 1))} chống tràn số {@code long},
 *           trả về {@code Math.round(cap * randomUnit)}.</li>
 *     </ul>
 *   </li>
 *   <li>{@link DeadlineContext}: nắm giữ {@code deadlineMillis} và {@code nowMillis}.
 *       {@code remainingMillis()} trả {@code deadlineMillis - nowMillis.getAsLong()};
 *       {@code ensureRemainingBeforeCall(minRequiredMs)} validate {@code minRequiredMs > 0} và
 *       ném {@link DeadlineExceededException} nếu {@code remainingMillis() < minRequiredMs} hoặc {@code <= 0}.</li>
 *   <li>{@link RetryBudget}: giới hạn tỷ lệ retry ({@code maxRetryRatio} trong {@code (0.0, 1.0]}).
 *       {@code recordInitialCall()} tăng tổng số request; {@code tryConsumeRetrySlot()} cho phép retry khi
 *       {@code (retries + 1) <= Math.floor(totalCalls * maxRetryRatio)} và tăng bộ đếm retry nguyên tử.</li>
 *   <li>{@link Bulkhead}: bọc {@link Semaphore} công bằng với {@code maxConcurrent >= 1};
 *       {@code execute(action)} dùng {@code tryAcquire()} — nếu đầy ném {@link BulkheadFullException},
 *       ngược lại thực thi và luôn {@code release()} trong {@code finally}.</li>
 *   <li>{@code retryWithBudgetAndDeadline(budget, deadline, maxAttempts, action)}:
 *     <ul>
 *       <li>Gọi {@code budget.recordInitialCall()}, thử tối đa {@code maxAttempts} lần (mỗi lần kiểm tra
 *           {@code deadline.ensureRemainingBeforeCall(1)} trước khi gọi; giữa các lần lỗi kiểm tra {@code budget.tryConsumeRetrySlot()}).
 *           Chỉ retry lỗi {@link TransientCallException}; hết ngân sách hoặc hết lượt ném lại lỗi cuối.</li>
 *     </ul>
 *   </li>
 *   <li>{@link RedisRateLimiter#tryAcquire(RedisCommands, String, int, long)}:
 *     <ul>
 *       <li>Validate {@code redis != null}, {@code bucketKey} non-blank, {@code limit >= 1}, {@code windowMillis >= 1}.</li>
 *       <li>Chạy Lua script nguyên tử trên Redis:
 *           {@code local current = redis.call('incr', KEYS[1]); if current == 1 then redis.call('pexpire', KEYS[1], ARGV[1]); end; if current <= tonumber(ARGV[2]) then return 1 end; return 0}
 *           với {@code ARGV[1] = String.valueOf(windowMillis)}, {@code ARGV[2] = String.valueOf(limit)}.
 *           Trả về {@code true} khi kết quả bằng {@code 1L}.</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Nếu nhiều client cùng retry theo công thức exponential backoff thuần túy không có jitter thì điều gì xảy ra?
 *   Bắt đầu   : điền {@code Q1_NO_JITTER_PROBLEM} bằng {@link NoJitterProblem}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và giải thích rõ hiệu ứng retry đồng bộ.
 * <p>
 * Q2 [CODE] Deadline propagation trong chuỗi nhiều service mang lại lợi ích gì khi hop trước đã gần hết thời gian?
 *   Bắt đầu   : cài {@code computeFullJitterBackoffMs} và {@link DeadlineContext#ensureRemainingBeforeCall(long)}.
 *   Kiểm chứng: chạy {@code q02_fullJitterAndDeadlinePropagationCutWastedCalls} và viết {@code ANSWER Q2}.
 *   Hoàn thành khi: công thức Full Jitter đúng và {@code DeadlineContext} hủy call trước khi gọi hop sau khi hết ngân sách.
 * <p>
 * Q3 [CODE] Retry storm là gì và Retry Budget + Bulkhead bảo vệ hệ thống ra sao?
 *   Bắt đầu   : cài {@link RetryBudget}, {@link Bulkhead} và {@code retryWithBudgetAndDeadline}.
 *   Kiểm chứng: chạy {@code q03_retryBudgetAndBulkheadPreventRetryStormAndThreadExhaustion} và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: retry vượt tỷ lệ bị chặn sớm, bulkhead từ chối khi vượt ngưỡng đồng thời.
 * <p>
 * Q4 [CODE] Cài đặt Redis Rate Limiter nguyên tử bằng Lua script chạy trên Redis thật.
 *   Bắt đầu   : cài {@link RedisRateLimiter#tryAcquire(RedisCommands, String, int, long)}.
 *   Kiểm chứng: chạy {@code q04_redisLuaRateLimiterEnforcesLimitAndAtomicTtl} trên Redis thật và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: đủ {@code limit} request đầu qua, request thứ {@code limit + 1} bị chặn, key luôn có TTL dương.
 * <p>
 * Q5 [DỰ ĐOÁN] Tại sao Rate Limiter trên Redis phải gộp {@code INCR} và {@code PEXPIRE} vào một Lua script thay vì gọi hai lệnh tuần tự?
 *   Bắt đầu   : điền {@code Q5_NON_ATOMIC_INCR_EXPIRE_BUG} bằng {@link NonAtomicRateLimitBug}.
 *   Kiểm chứng: chạy {@code q05_prediction} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: test xanh và mô tả chính xác lỗi crash giữa hai lệnh mạng.
 */
public final class Ex01_ResilienceBudgetAndLimiter {

    public enum NoJitterProblem {
        RETRIES_SPREAD_EVENLY_OVER_TIME,
        SYNCHRONIZED_RETRY_THUNDERING_HERD,
        ZERO_RETRIES_EVER_EXECUTED
    }

    public enum NonAtomicRateLimitBug {
        KEY_WITHOUT_TTL_PERMANENTLY_BLOCKS_USER,
        LUA_SCRIPT_DROPS_ALL_REQUESTS,
        REDIS_AUTOMATICALLY_RETRIES_PEXPIRE
    }

    public static final class DeadlineExceededException extends RuntimeException {
        public DeadlineExceededException(String message) {
            super(message);
        }
    }

    public static final class BulkheadFullException extends RuntimeException {
        public BulkheadFullException(String message) {
            super(message);
        }
    }

    public static final class TransientCallException extends RuntimeException {
        public TransientCallException(String message) {
            super(message);
        }
    }

    // Q1 — Hậu quả khi retry exponential backoff không có jitter.
    static final NoJitterProblem Q1_NO_JITTER_PROBLEM = NoJitterProblem.SYNCHRONIZED_RETRY_THUNDERING_HERD; // SOLUTION-VALUE

    // Q5 — Hậu quả khi tách INCR và PEXPIRE thành 2 lệnh rời rạc rồi sập giữa chừng.
    static final NonAtomicRateLimitBug Q5_NON_ATOMIC_INCR_EXPIRE_BUG = NonAtomicRateLimitBug.KEY_WITHOUT_TTL_PERMANENTLY_BLOCKS_USER; // SOLUTION-VALUE

    private Ex01_ResilienceBudgetAndLimiter() {
    }

    public static long computeFullJitterBackoffMs(
            int attempt,
            long baseDelayMs,
            long maxDelayMs,
            double randomUnit) {
        // SOLUTION-BEGIN throw Q2
        if (attempt < 1 || baseDelayMs <= 0 || maxDelayMs < baseDelayMs) {
            throw new IllegalArgumentException("Invalid backoff parameters");
        }
        if (Double.isNaN(randomUnit) || randomUnit < 0.0 || randomUnit >= 1.0) {
            throw new IllegalArgumentException("randomUnit must be in [0.0, 1.0)");
        }
        long cap = baseDelayMs;
        for (int i = 1; i < attempt; i++) {
            if (cap >= maxDelayMs / 2) {
                cap = maxDelayMs;
                break;
            }
            cap *= 2;
        }
        cap = Math.min(cap, maxDelayMs);
        return Math.round(cap * randomUnit);
        // SOLUTION-END
    }

    public static final class DeadlineContext {

        private final long deadlineMillis;
        private final LongSupplier nowMillis;

        public DeadlineContext(long deadlineMillis, LongSupplier nowMillis) {
            if (nowMillis == null) {
                throw new IllegalArgumentException("nowMillis must not be null");
            }
            this.deadlineMillis = deadlineMillis;
            this.nowMillis = nowMillis;
        }

        public long remainingMillis() {
            return deadlineMillis - nowMillis.getAsLong();
        }

        public void ensureRemainingBeforeCall(long minRequiredMs) {
            // SOLUTION-BEGIN throw Q2
            if (minRequiredMs <= 0) {
                throw new IllegalArgumentException("minRequiredMs must be > 0");
            }
            long remaining = remainingMillis();
            if (remaining <= 0 || remaining < minRequiredMs) {
                throw new DeadlineExceededException("Deadline budget exhausted, remainingMs=" + remaining);
            }
            // SOLUTION-END
        }
    }

    public static final class RetryBudget {

        private final double maxRetryRatio;
        private final AtomicInteger totalCalls = new AtomicInteger();
        private final AtomicInteger retries = new AtomicInteger();

        public RetryBudget(double maxRetryRatio) {
            if (Double.isNaN(maxRetryRatio) || maxRetryRatio <= 0.0 || maxRetryRatio > 1.0) {
                throw new IllegalArgumentException("maxRetryRatio must be in (0.0, 1.0]");
            }
            this.maxRetryRatio = maxRetryRatio;
        }

        public void recordInitialCall() {
            // SOLUTION-BEGIN throw Q3
            totalCalls.incrementAndGet();
            // SOLUTION-END
        }

        public synchronized boolean tryConsumeRetrySlot() {
            // SOLUTION-BEGIN throw Q3
            int allowed = (int) Math.floor(totalCalls.get() * maxRetryRatio);
            if (retries.get() + 1 <= allowed) {
                retries.incrementAndGet();
                return true;
            }
            return false;
            // SOLUTION-END
        }

        public int totalCalls() {
            return totalCalls.get();
        }

        public int retriesUsed() {
            return retries.get();
        }
    }

    public static final class Bulkhead {

        private final Semaphore semaphore;

        public Bulkhead(int maxConcurrent) {
            if (maxConcurrent < 1) {
                throw new IllegalArgumentException("maxConcurrent must be >= 1");
            }
            this.semaphore = new Semaphore(maxConcurrent, true);
        }

        public <T> T execute(Supplier<T> action) {
            // SOLUTION-BEGIN throw Q3
            if (action == null) {
                throw new IllegalArgumentException("action must not be null");
            }
            if (!semaphore.tryAcquire()) {
                throw new BulkheadFullException("Bulkhead concurrency limit reached");
            }
            try {
                return action.get();
            } finally {
                semaphore.release();
            }
            // SOLUTION-END
        }
    }

    public static <T> T retryWithBudgetAndDeadline(
            RetryBudget budget,
            DeadlineContext deadline,
            int maxAttempts,
            Supplier<T> action) {
        // SOLUTION-BEGIN throw Q3
        if (budget == null || deadline == null || action == null || maxAttempts < 1) {
            throw new IllegalArgumentException("Invalid retry parameters");
        }
        budget.recordInitialCall();
        TransientCallException lastError = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            deadline.ensureRemainingBeforeCall(1);
            try {
                return action.get();
            } catch (TransientCallException ex) {
                lastError = ex;
                if (attempt == maxAttempts || !budget.tryConsumeRetrySlot()) {
                    throw ex;
                }
            }
        }
        throw lastError;
        // SOLUTION-END
    }

    public static final class RedisRateLimiter {

        private static final String FIXED_WINDOW_LUA =
                "local current = redis.call('incr', KEYS[1])\n"
                        + "if current == 1 then redis.call('pexpire', KEYS[1], ARGV[1]) end\n"
                        + "if current <= tonumber(ARGV[2]) then return 1 end\n"
                        + "return 0";

        private RedisRateLimiter() {
        }

        public static boolean tryAcquire(
                RedisCommands<String, String> redis,
                String bucketKey,
                int limit,
                long windowMillis) {
            // SOLUTION-BEGIN throw Q4
            if (redis == null || bucketKey == null || bucketKey.isBlank()
                    || limit < 1 || windowMillis < 1) {
                throw new IllegalArgumentException("Invalid RedisRateLimiter parameters");
            }
            Long allowed = redis.eval(
                    FIXED_WINDOW_LUA,
                    ScriptOutputType.INTEGER,
                    new String[] {bucketKey},
                    String.valueOf(windowMillis),
                    String.valueOf(limit));
            return allowed != null && allowed == 1L;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Nếu 1.000 client cùng gặp lỗi tại t=0 và dùng exponential backoff cố định (100ms, 200ms, 400ms...), tất
 * cả sẽ tỉnh dậy và đánh vào server cùng một mili-giây tạo thành sóng thundering herd liên tiếp. Thêm
 * Full Jitter phân tán đều thời điểm retry trên khoảng [0, cap].
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Deadline propagation truyền ngân sách thời gian còn lại từ caller xuống các hop sau. Nếu hop trước đã
 * tiêu tốn hết thời gian mà client ban đầu có thể chấp nhận, hop sau hủy ngay trước khi thực hiện I/O,
 * tránh lãng phí CPU/DB cho kết quả mà client sẽ vứt bỏ.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Retry storm xảy ra khi mỗi tầng đều tự retry (3x3x3 lần) nhân tải lên gấp nhiều lần lúc downstream đang
 * suy yếu. Retry Budget giới hạn tổng tỷ lệ retry trên toàn traffic (ví dụ <= 20%), còn Bulkhead cô lập
 * số request đồng thời tới một dependency chậm để không làm cạn thread pool chung.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Lua script chạy nguyên tử trên server Redis bảo đảm khi bộ đếm tăng từ 0 lên 1 thì PEXPIRE chắc chắn
 * được thiết lập ngay trong cùng một bước thực thi, mọi worker từ nhiều instance ứng dụng nhìn thấy cùng
 * một bộ đếm nhất quán.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Nếu gọi INCR xong mà client crash hoặc mất kết nối trước khi gọi PEXPIRE, key đếm trên Redis sẽ không
 * bao giờ có TTL (pttl = -1). Khi giá trị vượt ngưỡng limit, user hoặc tenant đó sẽ bị chặn vĩnh viễn cho
 * tới khi có người xóa key thủ công.
 * SOLUTION-END
 */
