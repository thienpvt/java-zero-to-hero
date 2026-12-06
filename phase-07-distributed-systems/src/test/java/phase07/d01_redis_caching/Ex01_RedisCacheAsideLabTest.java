package phase07.d01_redis_caching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase07.support.Predictions.assertPrediction;

import io.lettuce.core.RedisClient;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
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
import phase07.d01_redis_caching.Ex01_RedisCacheAsideLab.CacheAsideMissOrder;
import phase07.support.DistributedContainers;

@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
@Timeout(60)
class Ex01_RedisCacheAsideLabTest {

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
    @DisplayName("Q1 dự đoán: thứ tự thao tác khi cache miss trong Cache-Aside")
    void q01_prediction() {
        assertPrediction(
                "Q1_CACHE_ASIDE_MISS_FLOW",
                CacheAsideMissOrder.READ_CACHE_THEN_DB_THEN_POPULATE_WITH_TTL,
                Ex01_RedisCacheAsideLab.Q1_CACHE_ASIDE_MISS_FLOW,
                "Cache-Aside đọc cache trước, miss mới đọc DB rồi ghi lại cache kèm TTL.");
    }

    @Test
    @DisplayName("Q2 dự đoán + code: negative caching chặn cache penetration trên Redis thật")
    void q02_predictionAndNegativeCaching() {
        AtomicInteger dbLoads = new AtomicInteger();
        for (int i = 0; i < 5; i++) {
            String value = Ex01_RedisCacheAsideLab.getProductOrLoad(
                    redis, "product:missing-99", 5_000, 2_000, () -> {
                        dbLoads.incrementAndGet();
                        return null;
                    });
            assertNull(value);
        }

        assertPrediction(
                "Q2_DB_LOADS_ON_REPEATED_MISSING_KEY",
                dbLoads.get(),
                Ex01_RedisCacheAsideLab.Q2_DB_LOADS_ON_REPEATED_MISSING_KEY,
                "Lần đầu ghi sentinel __MISS__ vào Redis nên 4 lần sau đọc cache mà không gọi DB.");
        assertEquals(Ex01_RedisCacheAsideLab.NEGATIVE_SENTINEL, redis.get("product:missing-99"));
        assertTrue(redis.pttl("product:missing-99") > 0, "Negative cache phải có TTL hữu hạn.");

        AtomicInteger hitLoads = new AtomicInteger();
        String p1First = Ex01_RedisCacheAsideLab.getProductOrLoad(
                redis, "product:1", 5_000, 2_000, () -> {
                    hitLoads.incrementAndGet();
                    return "laptop:1500";
                });
        String p1Second = Ex01_RedisCacheAsideLab.getProductOrLoad(
                redis, "product:1", 5_000, 2_000, () -> {
                    hitLoads.incrementAndGet();
                    return "laptop:9999";
                });
        assertEquals("laptop:1500", p1First);
        assertEquals("laptop:1500", p1Second);
        assertEquals(1, hitLoads.get());

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_RedisCacheAsideLab.getProductOrLoad(redis, " ", 1000, 1000, () -> "x"));
    }

    @Test
    @DisplayName("Q3: explicit invalidation xóa cache và buộc lần đọc sau nạp bản DB mới")
    void q03_explicitInvalidation() {
        AtomicReference<String> dbPrice = new AtomicReference<>("100");
        String v1 = Ex01_RedisCacheAsideLab.getProductOrLoad(
                redis, "product:42", 10_000, 2_000, dbPrice::get);
        assertEquals("100", v1);

        dbPrice.set("125");
        assertTrue(Ex01_RedisCacheAsideLab.invalidate(redis, "product:42"));
        assertFalse(Ex01_RedisCacheAsideLab.invalidate(redis, "product:42"));

        String v2 = Ex01_RedisCacheAsideLab.getProductOrLoad(
                redis, "product:42", 10_000, 2_000, dbPrice::get);
        assertEquals("125", v2);

        assertThrows(IllegalArgumentException.class, () -> Ex01_RedisCacheAsideLab.invalidate(redis, ""));
    }

    @Test
    @DisplayName("Q4 dự đoán: DEL mù sau khi hết lease TTL xóa nhầm lock của Worker B")
    void q04_blindDelBreaksMutualExclusionPrediction() throws InterruptedException {
        String lockKey = "lock:order-7";
        assertEquals("OK", redis.set(lockKey, "tok-A", SetArgs.Builder.nx().px(60)));
        Thread.sleep(120);

        assertEquals("OK", redis.set(lockKey, "tok-B", SetArgs.Builder.nx().px(5_000)));
        // Worker A tỉnh dậy sau pause và gọi DEL mù không kiểm tra ownerToken
        redis.del(lockKey);

        boolean cAcquiredWhileBRunning = "OK".equals(
                redis.set(lockKey, "tok-C", SetArgs.Builder.nx().px(5_000)));
        assertPrediction(
                "Q4_BLIND_DEL_BREAKS_OTHER_OWNER",
                cAcquiredWhileBRunning,
                Ex01_RedisCacheAsideLab.Q4_BLIND_DEL_BREAKS_OTHER_OWNER,
                "DEL mù đã xóa key của tok-B nên tok-C chiếm được lock ngay.");
    }

    @Test
    @DisplayName("Q5: acquireLock NX PX và releaseLock bằng Lua CAS bảo toàn ownership")
    void q05_safeLockAcquireAndLuaCasRelease() {
        String lockKey = "lock:inventory-10";
        assertTrue(Ex01_RedisCacheAsideLab.acquireLock(redis, lockKey, "worker-1", 5_000));
        assertFalse(Ex01_RedisCacheAsideLab.acquireLock(redis, lockKey, "worker-2", 5_000));

        assertFalse(Ex01_RedisCacheAsideLab.releaseLock(redis, lockKey, "worker-2"),
                "Owner không khớp tuyệt đối không được xóa lock.");
        assertEquals("worker-1", redis.get(lockKey));

        assertTrue(Ex01_RedisCacheAsideLab.releaseLock(redis, lockKey, "worker-1"));
        assertTrue(Ex01_RedisCacheAsideLab.acquireLock(redis, lockKey, "worker-2", 5_000));

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_RedisCacheAsideLab.acquireLock(redis, lockKey, " ", 1000));
    }
}
