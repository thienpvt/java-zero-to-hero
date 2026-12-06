package phase07.d02_cache_stampede_consistency;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Cache Stampede & Consistency — Bài 2: Single-Flight, TTL Jitter và Stale-Put Race.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 2, câu 1–5. Thuần JVM deterministic (&lt; 10ms, không sleep).
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@link SingleFlightLoader#load(String, Supplier)}:
 *     <ul>
 *       <li>Validate {@code key != null && !key.isBlank()} và {@code loader != null} (ném {@link IllegalArgumentException}).</li>
 *       <li>Dùng {@code ConcurrentHashMap<String, CompletableFuture<V>>} để mọi caller đồng thời gọi cùng {@code key}
 *           chỉ kích hoạt đúng một lần thực thi {@code loader.get()}.</li>
 *       <li>Leader xóa entry khỏi map trong {@code finally} (sau khi hoàn tất thành công hoặc thất bại) để lần gọi sau
 *           có thể thử lại khi lỗi. Nếu {@code loader.get()} ném {@link RuntimeException}, giữ nguyên và ném lại đúng lỗi đó
 *           cho caller (nhiều caller chờ cùng future nếu nhận lỗi đều thấy failure thay vì treo vô hạn).</li>
 *     </ul>
 *   </li>
 *   <li>{@code computeJitteredTtlMillis(long baseTtlMillis, double jitterRatio, double randomUnit)}:
 *     <ul>
 *       <li>Validate {@code baseTtlMillis > 0}, {@code 0.0 <= jitterRatio <= 0.5}, {@code 0.0 <= randomUnit < 1.0}.</li>
 *       <li>Tính {@code baseTtlMillis + Math.round(baseTtlMillis * jitterRatio * randomUnit)} (luôn >= {@code baseTtlMillis}).</li>
 *     </ul>
 *   </li>
 *   <li>{@code reproduceStalePutRace(db, cache, key, staleReaderGateEntered, writerCommittedGate, staleValue, newValue)}:
 *     <ul>
 *       <li>Mô phỏng xác định race giữa Reader R1 và Writer W bằng {@link CountDownLatch} (không dùng {@code sleep}):
 *           R1 đọc {@code staleValue} từ DB -> báo hiệu {@code staleReaderGateEntered} -> đợi {@code writerCommittedGate};
 *           trong khi đó W cập nhật DB thành {@code newValue} và {@code cache.remove(key)} rồi mở {@code writerCommittedGate};
 *           cuối cùng R1 ghi đè {@code cache.put(key, staleValue)}.</li>
 *     </ul>
 *   </li>
 *   <li>{@code updateDbThenInvalidateCache(Map<String, String> db, Map<String, String> cache, String key, String newValue)}:
 *     validate tham số, cập nhật {@code db.put(key, newValue)} trước rồi {@code cache.remove(key)} sau.</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Khi 20 luồng đồng thời miss cùng một key, Single-Flight giảm số lần query DB xuống còn bao nhiêu?
 *   Bắt đầu   : điền {@code Q1_SINGLE_FLIGHT_DB_LOADS}.
 *   Kiểm chứng: chạy {@code q01_prediction} và {@code q02_singleFlightCoalescesConcurrentMisses}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q1} giải thích phạm vi hiệu lực của Single-Flight (mỗi JVM instance).
 * <p>
 * Q2 [CODE] Nếu lần nạp DB bên trong Single-Flight ném exception mà không xóa entry khỏi map đang bay, chuyện gì xảy ra?
 *   Bắt đầu   : cài {@link SingleFlightLoader#load(String, Supplier)}.
 *   Kiểm chứng: chạy {@code q02_singleFlightCoalescesConcurrentMisses} và {@code q02_singleFlightEvictsEntryOnFailure}.
 *   Hoàn thành khi: 20 caller đồng thời kích hoạt 1 lần load DB và lần gọi sau khi failure vẫn chạy lại được.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] TTL jitter ngăn ngừa hiện tượng gì ở quy mô hàng nghìn key?
 *   Bắt đầu   : điền {@code Q3_TTL_JITTER_PURPOSE} bằng {@link JitterPurpose} và cài {@code computeJitteredTtlMillis}.
 *   Kiểm chứng: chạy {@code q03_predictionAndJitterFormula}.
 *   Hoàn thành khi: công thức tính đúng biên độ và {@code ANSWER Q3} phân biệt stampede với avalanche.
 * <p>
 * Q4 [DỰ ĐOÁN] Trong cuộc đua giữa Reader đọc chậm và Writer xóa cache trước khi Reader {@code SET} lại, giá trị cuối cùng nằm trong cache là mới hay cũ?
 *   Bắt đầu   : giả sử DB ban đầu là {@code "v1"}, Writer cập nhật DB thành {@code "v2"} và {@code DEL} cache giữa lúc
 *               Reader đã đọc {@code "v1"} và sắp {@code SET} cache. Điền {@code Q4_STALE_PUT_RACE_CACHE_VALUE}.
 *   Kiểm chứng: chạy {@code q04_predictionAndDeterministicStaleRace}.
 *   Hoàn thành khi: test tái hiện giá trị {@code "v1"} trong cache dù DB đã là {@code "v2"}.
 * <p>
 * Q5 [CODE] Ngoài Single-Flight trong một JVM, hệ thống nhiều instance còn cách nào giảm stampede và xử lý race?
 *   Bắt đầu   : cài {@code reproduceStalePutRace} và {@code updateDbThenInvalidateCache}.
 *   Kiểm chứng: chạy {@code q05_updateDbThenInvalidateCache} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: mọi test xanh và {@code ANSWER Q5} nêu rõ probabilistic early expiration / lock phân tán / TTL ngắn.
 */
public final class Ex01_StampedeAndStaleRace {

    public enum JitterPurpose {
        ENCRYPT_CACHE_KEYS,
        SPREAD_EXPIRATION_TO_PREVENT_AVALANCHE,
        BYPASS_REDIS_EVICTION
    }

    // Q1 — Số lần query DB khi 20 luồng cùng miss 1 key qua SingleFlightLoader.
    static final Integer Q1_SINGLE_FLIGHT_DB_LOADS = 1; // SOLUTION-VALUE

    // Q3 — Mục đích chính của TTL jitter.
    static final JitterPurpose Q3_TTL_JITTER_PURPOSE = JitterPurpose.SPREAD_EXPIRATION_TO_PREVENT_AVALANCHE; // SOLUTION-VALUE

    // Q4 — Giá trị cuối trong cache khi R1 đọc v1 chậm, W ghi v2 + DEL cache, rồi R1 mới PUT v1.
    static final String Q4_STALE_PUT_RACE_CACHE_VALUE = "v1"; // SOLUTION-VALUE

    private Ex01_StampedeAndStaleRace() {
    }

    public static final class SingleFlightLoader<V> {

        private final ConcurrentHashMap<String, CompletableFuture<V>> inFlight = new ConcurrentHashMap<>();

        public V load(String key, Supplier<V> loader) {
            // SOLUTION-BEGIN throw Q2
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("key must not be null or blank");
            }
            if (loader == null) {
                throw new IllegalArgumentException("loader must not be null");
            }
            CompletableFuture<V> created = new CompletableFuture<>();
            CompletableFuture<V> existing = inFlight.putIfAbsent(key, created);
            if (existing == null) {
                try {
                    V value = loader.get();
                    created.complete(value);
                    return value;
                } catch (Throwable ex) {
                    created.completeExceptionally(ex);
                    if (ex instanceof RuntimeException re) {
                        throw re;
                    }
                    if (ex instanceof Error err) {
                        throw err;
                    }
                    throw new CompletionException(ex);
                } finally {
                    inFlight.remove(key, created);
                }
            }
            try {
                return existing.get();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted waiting for single-flight key " + key, ie);
            } catch (ExecutionException ee) {
                Throwable cause = ee.getCause();
                if (cause instanceof RuntimeException re) {
                    throw re;
                }
                if (cause instanceof Error err) {
                    throw err;
                }
                throw new CompletionException(cause);
            }
            // SOLUTION-END
        }

        public int inFlightCount() {
            return inFlight.size();
        }
    }

    public static long computeJitteredTtlMillis(long baseTtlMillis, double jitterRatio, double randomUnit) {
        // SOLUTION-BEGIN throw Q3
        if (baseTtlMillis <= 0) {
            throw new IllegalArgumentException("baseTtlMillis must be > 0");
        }
        if (jitterRatio < 0.0 || jitterRatio > 0.5 || Double.isNaN(jitterRatio)) {
            throw new IllegalArgumentException("jitterRatio must be in [0.0, 0.5]");
        }
        if (randomUnit < 0.0 || randomUnit >= 1.0 || Double.isNaN(randomUnit)) {
            throw new IllegalArgumentException("randomUnit must be in [0.0, 1.0)");
        }
        return baseTtlMillis + Math.round(baseTtlMillis * jitterRatio * randomUnit);
        // SOLUTION-END
    }

    public static void updateDbThenInvalidateCache(
            Map<String, String> db,
            Map<String, String> cache,
            String key,
            String newValue) {
        // SOLUTION-BEGIN throw Q5
        if (db == null || cache == null || key == null || key.isBlank() || newValue == null) {
            throw new IllegalArgumentException("db, cache, key, newValue must be valid");
        }
        db.put(key, newValue);
        cache.remove(key);
        // SOLUTION-END
    }

    public static String reproduceStalePutRace(
            Map<String, String> db,
            Map<String, String> cache,
            String key,
            String newValue) {
        // SOLUTION-BEGIN throw Q5
        Objects.requireNonNull(db);
        Objects.requireNonNull(cache);
        if (key == null || key.isBlank() || newValue == null) {
            throw new IllegalArgumentException("key and newValue must be valid");
        }
        CountDownLatch readerReadDb = new CountDownLatch(1);
        CountDownLatch writerInvalidated = new CountDownLatch(1);

        CompletableFuture<Void> reader = CompletableFuture.runAsync(() -> {
            String staleRead = db.get(key);
            readerReadDb.countDown();
            try {
                if (!writerInvalidated.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Timed out waiting for writer");
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(ie);
            }
            cache.put(key, staleRead);
        });

        try {
            if (!readerReadDb.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for reader");
            }
            updateDbThenInvalidateCache(db, cache, key, newValue);
            writerInvalidated.countDown();
            reader.join();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ie);
        }
        return cache.get(key);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Single-Flight gom mọi miss đồng thời của cùng một key trên một JVM instance thành một lần gọi DB duy nhất,
 * giúp 20 luồng chỉ tạo 1 truy vấn DB. Lưu ý: nếu cụm có N instance ứng dụng chạy song song, tối đa vẫn có
 * N truy vấn (1 truy vấn mỗi instance) trừ khi kết hợp thêm distributed lock hoặc request routing theo key.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Nếu entry CompletableFuture không được xóa trong khối finally khi loader ném exception, mọi request sau
 * tiếp tục lấy lại future lỗi đó và thất bại vĩnh viễn dù DB đã hồi phục. Luôn gỡ cặp (key, created) bằng
 * inFlight.remove(key, created) ngay cả khi lỗi xảy ra.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * TTL jitter cộng khoảng ngẫu nhiên vào TTL gốc để hàng nghìn key được nạp cùng lúc không hết hạn tại cùng
 * một giây, nhờ đó tránh hiệu ứng cache avalanche tạo đỉnh tải đột ngột lên DB.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Cache giữ lại giá trị cũ "v1" vì lệnh cache.put(key, "v1") của Reader chậm thực thi sau lệnh cache.remove(key)
 * của Writer. Dữ liệu cache bị lệch với DB cho tới khi key hết TTL hoặc được cập nhật lại.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Ở quy mô nhiều instance có thể dùng distributed lock khi nạp key nóng (có fallback đọc stale tạm thời),
 * Probabilistic Early Expiration (làm mới trước khi hết TTL), hoặc delayed double-delete / CDC (Debezium)
 * đẩy sự kiện cập nhật bất đồng bộ từ transaction log DB ra xóa cache theo đúng thứ tự phiên bản.
 * SOLUTION-END
 */
