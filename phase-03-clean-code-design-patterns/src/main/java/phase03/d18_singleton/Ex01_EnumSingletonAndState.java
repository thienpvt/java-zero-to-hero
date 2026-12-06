package phase03.d18_singleton;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Singleton — Bài 1: global state, test order pollution, thread-safety và enum singleton
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 18 (Singleton), câu 1–4, 7.
 * Cần làm trước: d17_proxy.
 * Cách làm: làm lần lượt Q1–Q4 rồi Q7; chạy test trong {@code Ex01_EnumSingletonAndStateTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [DỰ ĐOÁN] Singleton giải quyết vấn đề gì?
 *   Bắt đầu   : điền {@code Q1_SINGLETON_PROBLEM} bằng một giá trị của {@code Problem}.
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q1} nêu đúng ngữ cảnh dùng và khi nào nên inject qua constructor.
 * <p>
 * Q2 [DỰ ĐOÁN] Vì sao Singleton thường bị xem là global state?
 *   Bắt đầu   : đọc {@code GlobalFeatureFlags.INSTANCE} bên dưới. Giả sử Test A gọi
 *               {@code GlobalFeatureFlags.INSTANCE.enable("beta-checkout")} rồi kết thúc mà quên reset;
 *               Test B chạy ngay sau kiểm tra {@code isEnabled("beta-checkout")}.
 *               Điền {@code Q2_SINGLETON_GLOBAL_STATE} và {@code Q2_TEST_B_POLLUTED_WHEN_TEST_A_FORGETS_RESET}.
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} giải thích trạng thái ẩn rò giữa các caller.
 * <p>
 * Q3 [DỰ ĐOÁN] Singleton gây khó testing như thế nào?
 *   Bắt đầu   : điền {@code Q3_SINGLETON_TESTING_PAIN} (true nếu Singleton khiến test khó thay bằng fake
 *               và dễ phụ thuộc thứ tự chạy).
 *   Kiểm chứng: chạy {@code q03_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q3} nêu hai vấn đề: ẩn dependency và test coupling.
 * <p>
 * Q4 [DỰ ĐOÁN] Singleton có mặc định thread-safe không?
 *   Bắt đầu   : đọc {@code BrokenLazySingleton.getInstance()} (kiểm tra {@code instance == null} không đồng bộ).
 *               Điền {@code Q4_SINGLETON_THREAD_SAFE}.
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q4} giải thích race condition khi lazy init và cách khắc phục.
 * <p>
 * Q7 [DỰ ĐOÁN + CODE] Enum singleton có ưu điểm gì trong Java?
 *   Bắt đầu   : điền {@code Q7_REFLECTION_EXCEPTION_SIMPLE_NAME} (tên lớp đơn giản của exception khi thử
 *               gọi {@code Constructor.newInstance} trên constructor của {@code EnumAppConfig}).
 *   Code      : cài {@code EnumAppConfig}:
 *               - {@code put(String key, String value)}: ném {@code NullPointerException} nếu key hoặc value
 *                 null, lưu vào {@code ConcurrentHashMap}.
 *               - {@code get(String key)}: ném {@code NullPointerException} nếu key null, trả giá trị hoặc null.
 *               - {@code reset()}: xóa toàn bộ entries trong map (để test dọn dẹp an toàn).
 *   Kiểm chứng: chạy {@code q07_enumSingletonResistsReflectionAndKeepsSingleInstance} và {@code q07_sharedConfigThreadSafePutGetReset}.
 *   Hoàn thành khi: mọi test {@code q07_*} xanh và {@code ANSWER Q7} nêu serialization và reflection an toàn.
 */
public class Ex01_EnumSingletonAndState {

    /** Vấn đề Singleton giải quyết. */
    public enum Problem {
        FASTER_ALLOCATION,
        SINGLE_SHARED_INSTANCE,
        FEWER_CLASSES
    }

    /** Cho sẵn để minh họa Q2: cờ toàn cục giữ trạng thái xuyên suốt giữa các test nếu quên reset. */
    public enum GlobalFeatureFlags {

        INSTANCE;

        private final ConcurrentHashMap<String, Boolean> flags = new ConcurrentHashMap<>();

        public void enable(String flag) {
            flags.put(Objects.requireNonNull(flag, "flag must not be null"), Boolean.TRUE);
        }

        public boolean isEnabled(String flag) {
            return Boolean.TRUE.equals(flags.get(Objects.requireNonNull(flag, "flag must not be null")));
        }

        public void reset() {
            flags.clear();
        }
    }

    /** Cho sẵn để minh họa Q4: lazy singleton không đồng bộ hóa, không thread-safe. */
    public static final class BrokenLazySingleton {

        private static BrokenLazySingleton instance;

        private BrokenLazySingleton() {
        }

        public static BrokenLazySingleton getInstance() {
            if (instance == null) {
                instance = new BrokenLazySingleton();
            }
            return instance;
        }
    }

    /**
     * Enum singleton lưu cấu hình dùng {@link ConcurrentHashMap} an toàn giữa các thread.
     * JVM bảo đảm chỉ có đúng một {@link #INSTANCE}, không bị phá bởi serialization hay reflection.
     */
    public enum EnumAppConfig {

        INSTANCE;

        private final ConcurrentHashMap<String, String> values = new ConcurrentHashMap<>();

        public void put(String key, String value) {
            // SOLUTION-BEGIN throw Q7
            values.put(
                    Objects.requireNonNull(key, "key must not be null"),
                    Objects.requireNonNull(value, "value must not be null"));
            // SOLUTION-END
        }

        public String get(String key) {
            // SOLUTION-BEGIN throw Q7
            return values.get(Objects.requireNonNull(key, "key must not be null"));
            // SOLUTION-END
        }

        public void reset() {
            // SOLUTION-BEGIN throw Q7
            values.clear();
            // SOLUTION-END
        }
    }

    // Q1 — Singleton giải quyết vấn đề gì.
    static final Problem Q1_SINGLETON_PROBLEM = Problem.SINGLE_SHARED_INSTANCE; // SOLUTION-VALUE
    // Q2a — Singleton là global state.
    static final Boolean Q2_SINGLETON_GLOBAL_STATE = true; // SOLUTION-VALUE
    // Q2b — Test B thấy cờ "beta-checkout" đã bật khi Test A quên reset GlobalFeatureFlags.INSTANCE.
    static final Boolean Q2_TEST_B_POLLUTED_WHEN_TEST_A_FORGETS_RESET = true; // SOLUTION-VALUE
    // Q3 — Singleton gây khó testing.
    static final Boolean Q3_SINGLETON_TESTING_PAIN = true; // SOLUTION-VALUE
    // Q4 — BrokenLazySingleton (lazy init không đồng bộ) KHÔNG thread-safe.
    static final Boolean Q4_SINGLETON_THREAD_SAFE = false; // SOLUTION-VALUE
    // Q7 — Tên lớp đơn giản của exception khi gọi Constructor.newInstance(...) trên enum.
    static final String Q7_REFLECTION_EXCEPTION_SIMPLE_NAME = "IllegalArgumentException"; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Singleton đảm bảo chỉ tồn tại một instance duy nhất trong phạm vi ClassLoader/JVM cho tài nguyên
 * thật sự dùng chung (như registry hoặc config bất biến). Tuy nhiên nếu chỉ cần chia sẻ một service,
 * truyền instance qua constructor (DI) rõ ràng và dễ kiểm soát hơn nhiều.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Singleton mutable giống một biến toàn cục ẩn: mọi class đều có thể âm thầm đọc và ghi qua
 * INSTANCE mà không hề lộ trong constructor hay method signature. Kết quả là trạng thái từ Test A
 * hoặc request trước rò trực tiếp sang Test B hoặc request sau.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Singleton làm test khó theo hai hướng: (1) không thay thế được bằng fake/stub vì caller gọi cứng
 * static INSTANCE, và (2) mọi test dùng chung một vùng nhớ nên nếu test trước quên reset, thứ tự
 * chạy test quyết định test sau xanh hay đỏ (flaky test).
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Không. Lazy singleton không đồng bộ như BrokenLazySingleton có thể để hai thread cùng vượt qua
 * kiểm tra instance == null và tạo ra hai object khác nhau. Cần dùng Initialization-on-demand holder,
 * double-checked locking với volatile, hoặc đơn giản nhất là enum singleton do JVM khởi tạo an toàn.
 * SOLUTION-END
 */

/* ANSWER Q7:
 * SOLUTION-BEGIN
 * Enum singleton trong Java do JVM bảo đảm khởi tạo thread-safe đúng một lần, mặc định giữ nguyên
 * tính duy nhất qua Java Serialization (chỉ đọc theo tên hằng), và JVM/Constructor.newInstance chặn
 * hẳn việc tạo instance enum bằng reflection (ném IllegalArgumentException: Cannot reflectively create
 * enum objects).
 * SOLUTION-END
 */
