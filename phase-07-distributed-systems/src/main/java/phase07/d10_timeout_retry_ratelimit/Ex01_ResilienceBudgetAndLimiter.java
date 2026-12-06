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
    static final NoJitterProblem Q1_NO_JITTER_PROBLEM = null;

    // Q5 — Hậu quả khi tách INCR và PEXPIRE thành 2 lệnh rời rạc rồi sập giữa chừng.
    static final NonAtomicRateLimitBug Q5_NON_ATOMIC_INCR_EXPIRE_BUG = null;

    private Ex01_ResilienceBudgetAndLimiter() {
    }

    public static long computeFullJitterBackoffMs(
            int attempt,
            long baseDelayMs,
            long maxDelayMs,
            double randomUnit) {
        throw new UnsupportedOperationException("TODO Q2");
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
            throw new UnsupportedOperationException("TODO Q2");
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
            throw new UnsupportedOperationException("TODO Q3");
        }

        public synchronized boolean tryConsumeRetrySlot() {
            throw new UnsupportedOperationException("TODO Q3");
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
            throw new UnsupportedOperationException("TODO Q3");
        }
    }

    public static <T> T retryWithBudgetAndDeadline(
            RetryBudget budget,
            DeadlineContext deadline,
            int maxAttempts,
            Supplier<T> action) {
        throw new UnsupportedOperationException("TODO Q3");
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
