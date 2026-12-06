package phase09.d17_caching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d17_caching.Ex01_Caching.BoundedTtlCacheAside;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_CachingTest {

    private static final String HINT_Q2 =
            "Reader chậm có thể đọc giá trị cũ rồi ghi đè vào cache sau khi writer đã invalidate.";
    private static final String HINT_Q3 =
            "Request coalescing (single-flight) gộp các miss đồng thời trên cùng hot key thành 1 lần gọi DB.";

    @Test
    @DisplayName("Q2 dự đoán: cache-aside có race condition ghi lại dữ liệu cũ sau invalidation")
    void q02_cacheAsideStaleWrite_prediction() {
        assertPrediction("Q2_CACHE_ASIDE_STALE_WRITE_POSSIBLE", Boolean.TRUE,
                Ex01_Caching.Q2_CACHE_ASIDE_STALE_WRITE_POSSIBLE, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: coalescing gộp 10 miss đồng thời cùng hot key thành 1 DB load")
    void q03_coalescedDbLoads_prediction() {
        assertPrediction("Q3_COALESCED_DB_LOADS_ON_10_CONCURRENT_MISSES", 1,
                Ex01_Caching.Q3_COALESCED_DB_LOADS_ON_10_CONCURRENT_MISSES, HINT_Q3);
    }

    @Test
    @DisplayName("B1 code: BoundedTtlCacheAside hit trước TTL, reload sau TTL và sau invalidate")
    void b01_ttlAndInvalidation() {
        AtomicLong now = new AtomicLong(1_000L);
        AtomicInteger dbVersion = new AtomicInteger(0);
        BoundedTtlCacheAside<String, String> cache = new BoundedTtlCacheAside<>(4, 500L, now::get);

        assertEquals("v1", cache.getOrLoad("p-1", k -> "v" + dbVersion.incrementAndGet()));
        assertEquals("v1", cache.getOrLoad("p-1", k -> "v" + dbVersion.incrementAndGet()));
        assertEquals(1L, cache.hits());
        assertEquals(1L, cache.misses());
        assertEquals(1L, cache.dbLoads());

        now.set(1_500L); // Đúng mốc expiresAtMillis => hết hạn.
        assertEquals("v2", cache.getOrLoad("p-1", k -> "v" + dbVersion.incrementAndGet()));
        assertEquals(2L, cache.dbLoads());

        cache.invalidate("p-1");
        assertEquals("v3", cache.getOrLoad("p-1", k -> "v" + dbVersion.incrementAndGet()));
        assertEquals(3L, cache.dbLoads());
    }

    @Test
    @DisplayName("B1 code: BoundedTtlCacheAside đẩy LRU entry khi vượt maxEntries")
    void b01_lruEviction() {
        AtomicLong now = new AtomicLong(0L);
        BoundedTtlCacheAside<String, String> cache = new BoundedTtlCacheAside<>(2, 10_000L, now::get);

        cache.getOrLoad("k1", k -> "val-" + k);
        cache.getOrLoad("k2", k -> "val-" + k);
        // Truy cập k1 làm k2 trở thành entry ít dùng nhất (LRU).
        cache.getOrLoad("k1", k -> "reload-" + k);
        cache.getOrLoad("k3", k -> "val-" + k);

        assertEquals(2, cache.size());
        // k1 vẫn còn (hit), k2 đã bị đẩy (miss -> reload).
        assertEquals("val-k1", cache.getOrLoad("k1", k -> "reload-" + k));
        assertEquals("reload-k2", cache.getOrLoad("k2", k -> "reload-" + k));
    }

    @Test
    @DisplayName("B1 code: outage policy phân biệt fail-open và fail-closed")
    void b01_outageFailOpenVsFailClosed() {
        BoundedTtlCacheAside<String, String> cache = new BoundedTtlCacheAside<>(2, 1_000L, () -> 0L);

        assertEquals("catalog-item", cache.getWhenCacheDown("p-1", true, () -> "catalog-item"));
        assertEquals(1L, cache.dbLoads());

        assertThrows(IllegalStateException.class,
                () -> cache.getWhenCacheDown("revoked:jti-9", false, () -> "false"));
        assertThrows(IllegalArgumentException.class,
                () -> new BoundedTtlCacheAside<>(0, 100L, () -> 0L));
        assertThrows(NullPointerException.class,
                () -> cache.getOrLoad(null, k -> "x"));
    }
}
