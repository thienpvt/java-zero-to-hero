package phase09.d17_caching;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Caching.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 17 (Caching), câu 1–5.
 * Cần làm trước: phân biệt source of truth với dữ liệu dẫn xuất có thể stale.
 * Cách làm: trả lời Q1–Q5, điền dự đoán Q2/Q3 và cài {@link BoundedTtlCacheAside} cho B1;
 * chạy {@code Ex01_CachingTest}.
 * <p>
 * Lưu ý: {@link BoundedTtlCacheAside} là mô hình đơn luồng tất định với đồng hồ giả lập
 * ({@code LongSupplier}) để minh họa TTL, LRU eviction, invalidation và fail-open/fail-closed.
 * <p>
 * Q1 [TỰ TRẢ LỜI] TTL dài giảm tải nhưng tăng loại rủi ro nào?
 *   Bắt đầu: xét dữ liệu đổi ngay sau khi cache được nạp.
 *   Tra cứu: freshness contract, invalidation và dữ liệu stale.
 *   Hoàn thành khi: ANSWER Q1 nêu stale window và ảnh hưởng của nó với nghiệp vụ.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Cache-aside có race condition nào khi cập nhật dữ liệu?
 *   Bắt đầu: giả sử reader đọc DB cũ (A), writer cập nhật DB thành B rồi invalidate cache,
 *            sau đó reader mới ghi giá trị A vào cache. Dữ liệu cache có thể bị stale không?
 *            Điền {@code Q2_CACHE_ASIDE_STALE_WRITE_POSSIBLE} (thay {@code null}).
 *   Tra cứu: thứ tự ghi/xóa và request đang tải giá trị cũ.
 *   Hoàn thành khi: test Q2 xanh và ANSWER Q2 mô tả cách cache cũ có thể được ghi lại sau invalidation.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Cache miss đồng thời nhiều request có thể gây gì?
 *   Bắt đầu: khi 10 request cùng miss một hot key và dùng request coalescing (single-flight),
 *            chỉ có mấy lượt gọi DB xảy ra? Điền {@code Q3_COALESCED_DB_LOADS_ON_10_CONCURRENT_MISSES} (thay {@code null}).
 *   Tra cứu: backend fan-in, hot key và request coalescing.
 *   Hoàn thành khi: test Q3 xanh và ANSWER Q3 nêu stampede và biện pháp giới hạn tải.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Khi nào stale data không chấp nhận được?
 *   Bắt đầu: xác định invariant và hậu quả nếu đọc bản cũ.
 *   Tra cứu: order/inventory so với dữ liệu hiển thị ít rủi ro.
 *   Hoàn thành khi: ANSWER Q4 gắn freshness với requirement, không khẳng định mọi dữ liệu đều cần real-time.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Cache outage nên làm request fail-open hay fail-closed dựa trên điều gì?
 *   Bắt đầu: giả định cache không dùng được và trace đường đọc.
 *   Tra cứu: nguồn dữ liệu, security boundary, backend capacity và stale contract.
 *   Hoàn thành khi: ANSWER Q5 chọn hành vi theo an toàn/capacity và chỉ ra trường hợp fallback không được phép.
 * <p>
 * B1 [CODE]: cài {@link BoundedTtlCacheAside}:
 *   <ul>
 *     <li>Constructor {@code (int maxEntries, long ttlMillis, LongSupplier clockMillis)}:
 *         validate {@code maxEntries > 0}, {@code ttlMillis > 0}, {@code clockMillis != null}.</li>
 *     <li>{@code getOrLoad(key, dbLoader)}: hit nếu {@code now < expiresAtMillis} (cập nhật LRU order, tăng {@code hits});
 *         miss hoặc hết hạn thì gọi {@code dbLoader} (tăng {@code misses} và {@code dbLoads}),
 *         lưu với {@code expiresAtMillis = now + ttlMillis}, đẩy entry ít dùng nhất (LRU) nếu vượt {@code maxEntries}.
 *         Từ chối {@code null} key/loader hoặc kết quả loader {@code null}.</li>
 *     <li>{@code invalidate(key)}: xóa entry khỏi cache.</li>
 *     <li>{@code getWhenCacheDown(key, failOpen, dbFallback)}:
 *         nếu {@code failOpen == false}, ném {@code IllegalStateException} (ví dụ kiểm tra revoked token);
 *         nếu {@code failOpen == true}, tăng {@code dbLoads} và gọi {@code dbFallback.get()}.</li>
 *   </ul>
 */
class Ex01_Caching {

    static final Boolean Q2_CACHE_ASIDE_STALE_WRITE_POSSIBLE = true; // SOLUTION-VALUE
    static final Integer Q3_COALESCED_DB_LOADS_ON_10_CONCURRENT_MISSES = 1; // SOLUTION-VALUE

    static final class BoundedTtlCacheAside<K, V> {

        private record CacheEntry<V>(V value, long expiresAtMillis) {
        }

        private final int maxEntries;
        private final long ttlMillis;
        private final LongSupplier clockMillis;
        private final Map<K, CacheEntry<V>> entries;
        private long hits;
        private long misses;
        private long dbLoads;

        BoundedTtlCacheAside(int maxEntries, long ttlMillis, LongSupplier clockMillis) {
            // SOLUTION-BEGIN throw B1
            if (maxEntries <= 0 || ttlMillis <= 0) {
                throw new IllegalArgumentException("maxEntries and ttlMillis must be positive");
            }
            this.clockMillis = Objects.requireNonNull(clockMillis, "clockMillis");
            this.maxEntries = maxEntries;
            this.ttlMillis = ttlMillis;
            this.entries = new LinkedHashMap<>(16, 0.75f, true);
            // SOLUTION-END
        }

        V getOrLoad(K key, Function<K, V> dbLoader) {
            // SOLUTION-BEGIN throw B1
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(dbLoader, "dbLoader");
            long now = clockMillis.getAsLong();
            CacheEntry<V> existing = entries.get(key);
            if (existing != null) {
                if (now < existing.expiresAtMillis()) {
                    hits++;
                    return existing.value();
                }
                entries.remove(key);
            }
            misses++;
            dbLoads++;
            V loaded = Objects.requireNonNull(dbLoader.apply(key), "dbLoader returned null");
            entries.put(key, new CacheEntry<>(loaded, now + ttlMillis));
            while (entries.size() > maxEntries) {
                var iterator = entries.entrySet().iterator();
                iterator.next();
                iterator.remove();
            }
            return loaded;
            // SOLUTION-END
        }

        void invalidate(K key) {
            // SOLUTION-BEGIN throw B1
            Objects.requireNonNull(key, "key");
            entries.remove(key);
            // SOLUTION-END
        }

        V getWhenCacheDown(K key, boolean failOpen, Supplier<V> dbFallback) {
            // SOLUTION-BEGIN throw B1
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(dbFallback, "dbFallback");
            if (!failOpen) {
                throw new IllegalStateException("Fail-closed: cache unavailable for key " + key);
            }
            dbLoads++;
            return Objects.requireNonNull(dbFallback.get(), "dbFallback returned null");
            // SOLUTION-END
        }

        long hits() {
            // SOLUTION-BEGIN throw B1
            return hits;
            // SOLUTION-END
        }

        long misses() {
            // SOLUTION-BEGIN throw B1
            return misses;
            // SOLUTION-END
        }

        long dbLoads() {
            // SOLUTION-BEGIN throw B1
            return dbLoads;
            // SOLUTION-END
        }

        int size() {
            // SOLUTION-BEGIN throw B1
            return entries.size();
            // SOLUTION-END
        }
    }

    static String cacheDecisionTemplate() {
        return "Read endpoint and source of truth:\nCache key:\nTTL and freshness contract:\n"
                + "Invalidation and stampede:\nMemory/eviction bound:\n"
                + "Outage behavior and metrics:\nEvidence cache reduces a bottleneck:\n";
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * TTL dài giảm lượt đọc nguồn nhưng nới stale window nếu dữ liệu đổi mà cache chưa hết hạn.
 * Rủi ro phụ thuộc invariant: thông tin hiển thị có thể chịu stale, inventory/order có thể không.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Request có thể đọc DB bản cũ trước update, bị trễ, rồi ghi giá trị cũ vào cache sau khi writer đã invalidate.
 * Thứ tự DB/cache không nguyên tử; cần freshness/version strategy theo invariant thay vì cho rằng delete luôn đủ.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Nhiều miss cùng key có thể đồng thời truy vấn backend, gây stampede và khuếch đại tải.
 * Coalesce request, giới hạn concurrency/rate hoặc stagger refresh; theo dõi hot key và backend saturation.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Stale data không phù hợp khi vi phạm invariant hoặc quyền/quyết định có hậu quả, chẳng hạn tồn kho khi đặt order.
 * Chọn freshness theo requirement; không suy ra mọi read đều cần strong consistency.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Chọn theo độ đúng/an toàn của fallback và capacity của source: fail-open chỉ khi đọc nguồn an toàn và chịu tải được.
 * Fail-closed khi fallback vi phạm security/invariant; tránh outage cache làm source quá tải không kiểm soát.
 * SOLUTION-END
 */
