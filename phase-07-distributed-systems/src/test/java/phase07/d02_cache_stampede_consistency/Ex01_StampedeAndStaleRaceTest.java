package phase07.d02_cache_stampede_consistency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase07.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase07.d02_cache_stampede_consistency.Ex01_StampedeAndStaleRace.JitterPurpose;
import phase07.d02_cache_stampede_consistency.Ex01_StampedeAndStaleRace.SingleFlightLoader;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_StampedeAndStaleRaceTest {

    @Test
    @DisplayName("Q1 dự đoán: 20 luồng cùng miss 1 key chỉ tạo 1 lần nạp DB với Single-Flight")
    void q01_prediction() {
        assertPrediction(
                "Q1_SINGLE_FLIGHT_DB_LOADS",
                1,
                Ex01_StampedeAndStaleRace.Q1_SINGLE_FLIGHT_DB_LOADS,
                "Single-Flight gom 20 request đồng thời cùng key vào một CompletableFuture duy nhất.");
    }

    @Test
    @DisplayName("Q2: SingleFlightLoader gom 20 caller đồng thời thành 1 lần gọi loader")
    void q02_singleFlightCoalescesConcurrentMisses() throws Exception {
        SingleFlightLoader<String> sf = new SingleFlightLoader<>();
        assertEquals("warm", sf.load("warmup-key", () -> "warm"));
        AtomicInteger dbCalls = new AtomicInteger();
        CountDownLatch ready = new CountDownLatch(20);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch leaderEntered = new CountDownLatch(1);
        CountDownLatch releaseLeader = new CountDownLatch(1);

        try (var pool = Executors.newFixedThreadPool(20)) {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                Callable<String> task = () -> {
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return sf.load("hot-product-1", () -> {
                        int n = dbCalls.incrementAndGet();
                        leaderEntered.countDown();
                        try {
                            assertTrue(releaseLeader.await(5, TimeUnit.SECONDS));
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                        }
                        return "payload-" + n;
                    });
                };
                futures.add(pool.submit(task));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertTrue(leaderEntered.await(5, TimeUnit.SECONDS));
            releaseLeader.countDown();

            for (Future<String> future : futures) {
                assertEquals("payload-1", future.get(5, TimeUnit.SECONDS));
            }
        }
        assertEquals(1, dbCalls.get());
        assertEquals(0, sf.inFlightCount());
    }

    @Test
    @DisplayName("Q2: SingleFlightLoader dọn entry khi loader ném exception để lần gọi sau thử lại được")
    void q02_singleFlightEvictsEntryOnFailure() {
        SingleFlightLoader<String> sf = new SingleFlightLoader<>();
        assertEquals("ok", sf.load("k-ok", () -> "ok"));
        AtomicInteger attempts = new AtomicInteger();

        assertThrows(IllegalStateException.class, () -> sf.load("k-err", () -> {
            attempts.incrementAndGet();
            throw new IllegalStateException("db-timeout");
        }));
        assertEquals(0, sf.inFlightCount(), "Entry lỗi phải được xóa khỏi map inFlight.");

        String recovered = sf.load("k-err", () -> {
            attempts.incrementAndGet();
            return "ok-value";
        });
        assertEquals("ok-value", recovered);
        assertEquals(2, attempts.get());

        assertThrows(IllegalArgumentException.class, () -> sf.load(" ", () -> "x"));
    }

    @Test
    @DisplayName("Q3 dự đoán + code: TTL jitter phân tán thời điểm hết hạn")
    void q03_predictionAndJitterFormula() {
        assertPrediction(
                "Q3_TTL_JITTER_PURPOSE",
                JitterPurpose.SPREAD_EXPIRATION_TO_PREVENT_AVALANCHE,
                Ex01_StampedeAndStaleRace.Q3_TTL_JITTER_PURPOSE,
                "TTL jitter tránh hàng nghìn key cùng expire tại một thời điểm.");

        assertEquals(60_000L, Ex01_StampedeAndStaleRace.computeJitteredTtlMillis(60_000L, 0.2, 0.0));
        assertEquals(66_000L, Ex01_StampedeAndStaleRace.computeJitteredTtlMillis(60_000L, 0.2, 0.5));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_StampedeAndStaleRace.computeJitteredTtlMillis(60_000L, 0.2, 1.0));
    }

    @Test
    @DisplayName("Q4 dự đoán + tái hiện xác định race stale-put giữ giá trị cũ trong cache")
    void q04_predictionAndDeterministicStaleRace() {
        Map<String, String> db = new ConcurrentHashMap<>();
        Map<String, String> cache = new ConcurrentHashMap<>();
        db.put("item:1", "v1");

        String finalCache = Ex01_StampedeAndStaleRace.reproduceStalePutRace(db, cache, "item:1", "v2");

        assertEquals("v2", db.get("item:1"), "DB giữ giá trị mới v2.");
        assertPrediction(
                "Q4_STALE_PUT_RACE_CACHE_VALUE",
                finalCache,
                Ex01_StampedeAndStaleRace.Q4_STALE_PUT_RACE_CACHE_VALUE,
                "Reader đọc v1 trước khi Writer xóa cache nhưng PUT v1 sau khi Writer đã DEL.");
    }

    @Test
    @DisplayName("Q5: updateDbThenInvalidateCache cập nhật DB trước rồi xóa cache")
    void q05_updateDbThenInvalidateCache() {
        Map<String, String> db = new ConcurrentHashMap<>();
        Map<String, String> cache = new ConcurrentHashMap<>();
        db.put("item:9", "old");
        cache.put("item:9", "old");

        Ex01_StampedeAndStaleRace.updateDbThenInvalidateCache(db, cache, "item:9", "new");
        assertEquals("new", db.get("item:9"));
        assertNull(cache.get("item:9"));

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_StampedeAndStaleRace.updateDbThenInvalidateCache(db, cache, "", "x"));
    }
}
