package phase07.d01_redis_caching;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Redis & Cache-Aside — Bài 1: Cache-Aside, Negative Caching, Invalidation và Distributed Lock bằng Lua CAS.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 1, câu 1–5.
 * Chạy trên Redis thật qua {@code DistributedContainers.redisUri()} và Lettuce {@code RedisCommands<String, String>}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code NEGATIVE_SENTINEL = "__MISS__"}: giá trị đánh dấu key không tồn tại trong DB để tránh cache penetration.</li>
 *   <li>{@code getProductOrLoad(redis, key, ttlMillis, negativeTtlMillis, dbLoader)}:
 *     <ul>
 *       <li>Validate trước: {@code redis != null}, {@code key != null && !key.isBlank()}, {@code ttlMillis > 0},
 *           {@code negativeTtlMillis > 0}, {@code dbLoader != null} (vi phạm ném {@link IllegalArgumentException}).</li>
 *       <li>Đọc {@code redis.get(key)}: nếu bằng {@code NEGATIVE_SENTINEL} trả {@code null} mà không gọi {@code dbLoader};
 *           nếu khác null trả giá trị cache.</li>
 *       <li>Nếu miss: gọi {@code dbLoader.get()}. Nếu kết quả null, ghi {@code NEGATIVE_SENTINEL} với {@code PX negativeTtlMillis}
 *           và trả {@code null}. Nếu kết quả bằng {@code NEGATIVE_SENTINEL}, ném {@link IllegalArgumentException}.
 *           Nếu có giá trị, ghi vào Redis với {@code PX ttlMillis} và trả giá trị đó.</li>
 *     </ul>
 *   </li>
 *   <li>{@code invalidate(redis, key)}: validate {@code redis != null}, {@code key} non-blank; xóa key qua {@code DEL}
 *       và trả {@code true} nếu đã xóa ít nhất 1 key.</li>
 *   <li>{@code acquireLock(redis, lockKey, ownerToken, ttlMillis)}: validate {@code redis != null},
 *       {@code lockKey} và {@code ownerToken} non-blank, {@code ttlMillis > 0}. Dùng {@code SET lockKey ownerToken NX PX ttlMillis};
 *       trả {@code true} chỉ khi Redis trả {@code "OK"}.</li>
 *   <li>{@code releaseLock(redis, lockKey, ownerToken)}: validate tương tự; thực thi Lua script nguyên tử
 *       {@code if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end}
 *       qua {@link ScriptOutputType#INTEGER} và trả {@code true} chỉ khi kết quả bằng {@code 1L}.</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Trong Cache-Aside, khi cache miss thì thứ tự thao tác diễn ra ra sao và TTL dùng để làm gì?
 *   Bắt đầu   : điền {@code Q1_CACHE_ASIDE_MISS_FLOW} bằng giá trị của {@link CacheAsideMissOrder}.
 *   Kiểm chứng: chạy {@code q01_prediction} và hoàn thành {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và nêu rõ vai trò TTL chống stale vô hạn và dọn RAM.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Cache penetration là gì và negative caching xử lý nó thế nào?
 *   Bắt đầu   : giả sử gọi {@code getProductOrLoad} 5 lần liên tiếp cho một {@code productId} không tồn tại trong DB
 *               với {@code negativeTtlMillis = 5000}. Điền {@code Q2_DB_LOADS_ON_REPEATED_MISSING_KEY} (số lần {@code dbLoader}
 *               thực sự được gọi) và cài {@code getProductOrLoad}.
 *   Kiểm chứng: chạy {@code q02_predictionAndNegativeCaching}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} giải thích vì sao cần TTL ngắn cho sentinel {@code "__MISS__"}.
 * <p>
 * Q3 [CODE] Khi DB cập nhật dữ liệu, vì sao thường chọn xóa cache ({@code DEL}) thay vì cập nhật đồng thời cả hai?
 *   Bắt đầu   : cài {@code invalidate(RedisCommands, String)} và chạy {@code q03_explicitInvalidation}.
 *   Kiểm chứng: test {@code q03_explicitInvalidation} xanh và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: xóa key có thật trả {@code true}, xóa lại trả {@code false}, đọc kế tiếp nạp lại giá trị DB mới.
 * <p>
 * Q4 [DỰ ĐOÁN] Vì sao {@code DEL lockKey} mù (hoặc {@code GET} rồi {@code DEL} tách rời) có thể phá vỡ mutual exclusion?
 *   Bắt đầu   : Worker A giữ lock {@code tok-A} với {@code ttl = 80ms}, bị pause 150ms nên lock hết hạn;
 *               Worker B giành được lock {@code tok-B}; Worker A tỉnh dậy và gọi {@code redis.del(lockKey)} mù.
 *               Điền {@code Q4_BLIND_DEL_BREAKS_OTHER_OWNER} (true nếu Worker C sau đó chiếm được lock dù B chưa xong).
 *   Kiểm chứng: chạy {@code q04_blindDelBreaksMutualExclusionPrediction} và hoàn thành {@code ANSWER Q4}.
 *   Hoàn thành khi: test chứng minh trên Redis thật và câu trả lời nêu rõ lỗi TOCTOU / mất owner check.
 * <p>
 * Q5 [CODE] Đoạn Lua script nhả lock Redis đảm bảo tính chất nguyên tử gì mà hai lệnh Java rời rạc không làm được?
 *   Bắt đầu   : cài {@code acquireLock} và {@code releaseLock} dùng {@code SetArgs.Builder.nx().px(ttlMillis)}
 *               và Lua CAS {@code eval(..., ScriptOutputType.INTEGER, new String[]{lockKey}, ownerToken)}.
 *   Kiểm chứng: chạy {@code q05_safeLockAcquireAndLuaCasRelease} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: owner sai không xóa được lock (trả {@code false}), owner đúng xóa được (trả {@code true}).
 */
public final class Ex01_RedisCacheAsideLab {

    public static final String NEGATIVE_SENTINEL = "__MISS__";

    /** Thứ tự thao tác chuẩn của Cache-Aside khi miss. */
    public enum CacheAsideMissOrder {
        READ_DB_ONLY_IGNORE_CACHE,
        READ_CACHE_THEN_DB_THEN_POPULATE_WITH_TTL,
        WRITE_CACHE_BEFORE_DB_WITHOUT_TTL
    }

    // Q1 — Thứ tự thao tác khi cache miss trong Cache-Aside.
    static final CacheAsideMissOrder Q1_CACHE_ASIDE_MISS_FLOW = CacheAsideMissOrder.READ_CACHE_THEN_DB_THEN_POPULATE_WITH_TTL; // SOLUTION-VALUE

    // Q2 — Số lần dbLoader bị gọi khi tra 5 lần liên tiếp cùng key không tồn tại có negative caching.
    static final Integer Q2_DB_LOADS_ON_REPEATED_MISSING_KEY = 1; // SOLUTION-VALUE

    // Q4 — DEL mù của Worker A sau khi lock hết TTL có làm Worker C chiếm được lock của Worker B không?
    static final Boolean Q4_BLIND_DEL_BREAKS_OTHER_OWNER = true; // SOLUTION-VALUE

    private Ex01_RedisCacheAsideLab() {
    }

    public static String getProductOrLoad(
            RedisCommands<String, String> redis,
            String key,
            long ttlMillis,
            long negativeTtlMillis,
            Supplier<String> dbLoader) {
        // SOLUTION-BEGIN throw Q2
        validateRedisKey(redis, key);
        if (ttlMillis <= 0 || negativeTtlMillis <= 0) {
            throw new IllegalArgumentException("TTL must be > 0");
        }
        if (dbLoader == null) {
            throw new IllegalArgumentException("dbLoader must not be null");
        }
        String cached = redis.get(key);
        if (NEGATIVE_SENTINEL.equals(cached)) {
            return null;
        }
        if (cached != null) {
            return cached;
        }
        String loaded = dbLoader.get();
        if (loaded == null) {
            redis.set(key, NEGATIVE_SENTINEL, SetArgs.Builder.px(negativeTtlMillis));
            return null;
        }
        if (NEGATIVE_SENTINEL.equals(loaded)) {
            throw new IllegalArgumentException("dbLoader value collides with negative sentinel");
        }
        redis.set(key, loaded, SetArgs.Builder.px(ttlMillis));
        return loaded;
        // SOLUTION-END
    }

    public static boolean invalidate(RedisCommands<String, String> redis, String key) {
        // SOLUTION-BEGIN throw Q3
        validateRedisKey(redis, key);
        Long deleted = redis.del(key);
        return deleted != null && deleted > 0L;
        // SOLUTION-END
    }

    public static boolean acquireLock(
            RedisCommands<String, String> redis,
            String lockKey,
            String ownerToken,
            long ttlMillis) {
        // SOLUTION-BEGIN throw Q5
        validateLockArgs(redis, lockKey, ownerToken);
        if (ttlMillis <= 0) {
            throw new IllegalArgumentException("ttlMillis must be > 0");
        }
        String reply = redis.set(lockKey, ownerToken, SetArgs.Builder.nx().px(ttlMillis));
        return "OK".equals(reply);
        // SOLUTION-END
    }

    public static boolean releaseLock(
            RedisCommands<String, String> redis,
            String lockKey,
            String ownerToken) {
        // SOLUTION-BEGIN throw Q5
        validateLockArgs(redis, lockKey, ownerToken);
        String lua = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
        Long deleted = redis.eval(lua, ScriptOutputType.INTEGER, new String[] {lockKey}, ownerToken);
        return deleted != null && deleted == 1L;
        // SOLUTION-END
    }

    private static void validateRedisKey(RedisCommands<String, String> redis, String key) {
        if (redis == null) {
            throw new IllegalArgumentException("redis must not be null");
        }
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
    }

    private static void validateLockArgs(
            RedisCommands<String, String> redis,
            String lockKey,
            String ownerToken) {
        validateRedisKey(redis, lockKey);
        if (ownerToken == null || ownerToken.isBlank()) {
            throw new IllegalArgumentException("ownerToken must not be null or blank");
        }
        Objects.requireNonNull(ownerToken);
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Trong Cache-Aside, ứng dụng đọc Redis trước; nếu hit thì trả luôn, nếu miss mới truy vấn DB rồi ghi vào
 * Redis kèm TTL và trả kết quả. TTL bảo đảm dữ liệu cũ tự hết hạn ngay cả khi sự kiện invalidation bị mất,
 * đồng thời cho phép Redis giải phóng bộ nhớ đối với dữ liệu ít truy cập.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Cache penetration xảy ra khi nhiều request hỏi liên tục các khóa không tồn tại trong DB, khiến mọi
 * request đều miss cache và dồn thẳng xuống DB. Negative caching lưu sentinel "__MISS__" kèm TTL ngắn
 * (ví dụ vài giây) để các lần hỏi lặp chỉ hits Redis; TTL phải ngắn để khi dữ liệu thật được tạo mới,
 * hệ thống sớm đọc lại từ DB.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Cập nhật đồng thời cả DB và cache dễ gây race condition khiến hai nơi giữ hai phiên bản khác nhau khi hai
 * writer chạy xen kẽ. Xóa key cache (DEL) sau khi DB thay đổi đơn giản hơn, idempotent và để lần đọc tiếp
 * theo tự nạp bản mới nhất từ DB.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Nếu Worker A bị pause lâu hơn TTL của lock, Redis tự hủy lock cũ và cho Worker B chiếm lock mới với
 * ownerToken riêng. Khi Worker A tỉnh dậy và gọi DEL mù (hoặc GET rồi DEL tách hai lệnh), nó có thể xóa
 * đúng key đang thuộc về Worker B, khiến Worker C cũng vào vùng găng song song với B.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Redis thực thi Lua script trên một luồng đơn lệnh một cách nguyên tử (không bị lệnh của client khác xen
 * giữa GET và DEL). Nhờ đó thao tác kiểm tra chủ sở hữu và xóa lock gộp thành một bước duy nhất, loại bỏ
 * cửa sổ race condition giữa hai lần gọi mạng Java.
 * SOLUTION-END
 */
