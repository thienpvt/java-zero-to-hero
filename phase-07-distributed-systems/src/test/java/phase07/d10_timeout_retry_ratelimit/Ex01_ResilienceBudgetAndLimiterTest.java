package phase07.d10_timeout_retry_ratelimit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase07.support.Predictions.assertPrediction;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.Bulkhead;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.BulkheadFullException;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.DeadlineContext;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.DeadlineExceededException;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.NoJitterProblem;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.NonAtomicRateLimitBug;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.RedisRateLimiter;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.RetryBudget;
import phase07.d10_timeout_retry_ratelimit.Ex01_ResilienceBudgetAndLimiter.TransientCallException;
import phase07.support.DistributedContainers;

@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
@Timeout(60)
class Ex01_ResilienceBudgetAndLimiterTest {

    private static RedisClient client;
    private static StatefulRedisConnection<String, String> connection;
    private RedisCommands<String, String> redis;

    @BeforeAll
    static void initRedis() {
        client = RedisClient.create(DistributedContainers.redisUri());
        connection = client.connect();
    }

    @AfterAll
    static void closeRedis() {
        if (connection != null) {
            connection.close();
        }
        if (client != null) {
            client.shutdown();
        }
    }

    @BeforeEach
    void flush() {
        redis = connection.sync();
        redis.flushall();
    }

    @Test
    @DisplayName("Q1 dự đoán: vấn đề khi exponential backoff thiếu jitter")
    void q01_prediction() {
        assertPrediction(
                "Q1_NO_JITTER_PROBLEM",
                NoJitterProblem.SYNCHRONIZED_RETRY_THUNDERING_HERD,
                Ex01_ResilienceBudgetAndLimiter.Q1_NO_JITTER_PROBLEM,
                "Thiếu jitter làm mọi client cùng retry tại đúng một thời điểm.");
    }

    @Test
    @DisplayName("Q2: Full Jitter backoff và DeadlineContext hủy hop sau khi hết ngân sách")
    void q02_fullJitterAndDeadlinePropagationCutWastedCalls() {
        assertEquals(0L, Ex01_ResilienceBudgetAndLimiter.computeFullJitterBackoffMs(1, 100L, 1_000L, 0.0));
        assertEquals(200L, Ex01_ResilienceBudgetAndLimiter.computeFullJitterBackoffMs(3, 100L, 1_000L, 0.5));
        assertEquals(500L, Ex01_ResilienceBudgetAndLimiter.computeFullJitterBackoffMs(10, 100L, 1_000L, 0.5));

        AtomicLong clock = new AtomicLong(1_000L);
        DeadlineContext deadline = new DeadlineContext(1_500L, clock::get);
        deadline.ensureRemainingBeforeCall(200L);

        clock.set(1_450L);
        assertThrows(DeadlineExceededException.class, () -> deadline.ensureRemainingBeforeCall(100L));
    }

    @Test
    @DisplayName("Q3: RetryBudget chặn retry storm và Bulkhead giới hạn concurrency")
    void q03_retryBudgetAndBulkheadPreventRetryStormAndThreadExhaustion() throws Exception {
        RetryBudget budget = new RetryBudget(0.2); // tối đa 20% retry trên tổng call
        AtomicLong clock = new AtomicLong(0L);
        DeadlineContext deadline = new DeadlineContext(10_000L, clock::get);

        for (int i = 0; i < 10; i++) {
            String res = Ex01_ResilienceBudgetAndLimiter.retryWithBudgetAndDeadline(
                    budget, deadline, 3, () -> "ok");
            assertEquals("ok", res);
        }
        assertEquals(10, budget.totalCalls());

        // Tổng call = 11 -> floor(11 * 0.2) = 2 retry tối đa. Call này dùng hết 2 slot retry và thành công ở lần 3!
        AtomicInteger attempts = new AtomicInteger();
        String recovered = Ex01_ResilienceBudgetAndLimiter.retryWithBudgetAndDeadline(
                budget, deadline, 3, () -> {
                    if (attempts.incrementAndGet() < 3) {
                        throw new TransientCallException("blip");
                    }
                    return "recovered";
                });
        assertEquals("recovered", recovered);
        assertEquals(2, budget.retriesUsed());

        // Call thứ 12 lỗi ở lần 1: floor(12 * 0.2) = 2 đã dùng hết -> không được retry thêm, ném ngay lần 1!
        AtomicInteger blockedCalls = new AtomicInteger();
        assertThrows(TransientCallException.class, () ->
                Ex01_ResilienceBudgetAndLimiter.retryWithBudgetAndDeadline(
                        budget, deadline, 3, () -> {
                            blockedCalls.incrementAndGet();
                            throw new TransientCallException("down");
                        }));
        assertEquals(1, blockedCalls.get(), "Hết retry budget phải dừng retry ngay.");

        // Kiểm tra Bulkhead giới hạn 1 luồng đồng thời
        Bulkhead bulkhead = new Bulkhead(1);
        assertEquals("fast", bulkhead.execute(() -> "fast"));

        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<String> holder = CompletableFuture.supplyAsync(() -> bulkhead.execute(() -> {
            inside.countDown();
            try {
                assertTrue(release.await(5, TimeUnit.SECONDS));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            return "held";
        }));
        assertTrue(inside.await(5, TimeUnit.SECONDS));
        assertThrows(BulkheadFullException.class, () -> bulkhead.execute(() -> "rejected"));
        release.countDown();
        assertEquals("held", holder.get(5, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("Q4: RedisRateLimiter Lua script giới hạn request và đặt TTL nguyên tử trên Redis thật")
    void q04_redisLuaRateLimiterEnforcesLimitAndAtomicTtl() {
        String key = "rl:user-77";
        assertTrue(RedisRateLimiter.tryAcquire(redis, key, 3, 10_000));
        assertTrue(RedisRateLimiter.tryAcquire(redis, key, 3, 10_000));
        assertTrue(RedisRateLimiter.tryAcquire(redis, key, 3, 10_000));
        assertFalse(RedisRateLimiter.tryAcquire(redis, key, 3, 10_000));

        assertTrue(redis.pttl(key) > 0, "Lua script phải đảm bảo key luôn có TTL hữu hạn.");
        assertThrows(IllegalArgumentException.class, () -> RedisRateLimiter.tryAcquire(redis, " ", 3, 1000));
    }

    @Test
    @DisplayName("Q5 dự đoán: lỗi khi tách INCR và PEXPIRE thành 2 lệnh rời rạc")
    void q05_prediction() {
        assertPrediction(
                "Q5_NON_ATOMIC_INCR_EXPIRE_BUG",
                NonAtomicRateLimitBug.KEY_WITHOUT_TTL_PERMANENTLY_BLOCKS_USER,
                Ex01_ResilienceBudgetAndLimiter.Q5_NON_ATOMIC_INCR_EXPIRE_BUG,
                "Crash sau INCR nhưng trước PEXPIRE để lại key sống vĩnh viễn chặn user.");
    }
}
