package phase03.d06_di;

/**
 * DI — Bài 1: ba cách đưa dependency vào
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 6 (Dependency Injection), câu 1–4.
 * Cần làm trước: d05_dip.
 * Cách làm: làm lần lượt từng câu; chạy test tương ứng trong Ex01_InjectionStylesTest
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] DI giải quyết vấn đề gì?
 *   Bắt đầu   : đọc {@code TightlyCoupledReportService} (tự {@code new SystemClock()} bên trong)
 *               và {@code ConstructorInjectedService}; điền hằng số {@code Q1_DI_PROBLEM}
 *               bằng một giá trị của {@code Problem} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test {@code q01_prediction} xanh và viết xong khối {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] DI và IoC khác nhau thế nào?
 *   Bắt đầu   : điền hằng số {@code Q2_IOC_BROADER_THAN_DI} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test {@code q02_prediction} xanh và {@code ANSWER Q2} phân biệt rõ
 *               IoC là nguyên lý đảo quyền điều khiển, còn DI là một cách thực hiện IoC.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Vì sao constructor injection thường được ưu tiên hơn setter injection?
 *   Bắt đầu   : đọc {@code SetterInjectedService} bên dưới; điền hằng số
 *               {@code Q3_SETTER_BEFORE_SET_THROWS_NPE} (thay {@code null}) cho kịch bản gọi
 *               {@code new SetterInjectedService().render("bc")} khi chưa gọi {@code setClock}.
 *               Sau đó cài {@code ConstructorInjectedService} (constructor, {@code render},
 *               {@code withClock}).
 *   Kiểm chứng: chạy các test {@code q03_*}.
 *   Code      : constructor từ chối {@code clock == null} bằng {@code IllegalArgumentException}.
 *               {@code render(title)} từ chối {@code title == null || title.isBlank()} bằng
 *               {@code IllegalArgumentException}, hợp lệ thì trả về {@code title + "@" + clock.now()}.
 *               {@code withClock(other)} trả về một {@code ConstructorInjectedService} mới dùng
 *               {@code other}, không sửa instance hiện tại.
 *   Hoàn thành khi: mọi test {@code q03_*} xanh và viết xong khối {@code ANSWER Q3}.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Field injection gây khó khăn gì cho unit test?
 *   Bắt đầu   : đọc {@code FieldInjectedService} (field {@code private Clock clock;} không có
 *               constructor hay setter); điền hằng số
 *               {@code Q4_FIELD_INJECTED_WITHOUT_CONTAINER_THROWS_NPE} (thay {@code null}) cho
 *               kịch bản gọi {@code new FieldInjectedService().render("bc")} bằng Java thuần.
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test {@code q04_prediction} xanh và viết xong khối {@code ANSWER Q4}.
 */
public class Ex01_InjectionStyles {

    /** Vấn đề cốt lõi mà DI giải quyết. */
    public enum Problem {
        SLOW_STARTUP,
        OBJECT_BUILDS_ITS_OWN_DEPENDENCIES,
        FEWER_CLASSES
    }

    /** Cổng thời gian để tách phụ thuộc đồng hồ thật khỏi nghiệp vụ. */
    public interface Clock {

        String now();
    }

    /** Clock cố định dùng cho test tất định. */
    public static final class FixedClock implements Clock {

        private final String value;

        public FixedClock(String value) {
            this.value = value;
        }

        @Override
        public String now() {
            return value;
        }
    }

    /** Cho sẵn (phản ví dụ): tự tạo dependency bằng new nên không thay được trong test. */
    public static final class TightlyCoupledReportService {

        private final Clock clock = new FixedClock("hardcoded-system-clock");

        public String render(String title) {
            return title + "@" + clock.now();
        }
    }

    /**
     * Cho sẵn (phản ví dụ): mô phỏng field injection không qua constructor hay setter.
     * Nếu không có container hoặc reflection bơm vào {@code clock}, field luôn là {@code null}.
     */
    public static final class FieldInjectedService {

        @SuppressWarnings("unused")
        private Clock clock;

        public String render(String title) {
            return title + "@" + clock.now();
        }
    }

    /**
     * Cho sẵn: setter injection cho phép tạo object ở trạng thái chưa đủ dependency.
     * Gọi {@code render} trước {@code setClock} sẽ ném {@code NullPointerException}.
     */
    public static final class SetterInjectedService {

        private Clock clock;

        public void setClock(Clock clock) {
            this.clock = clock;
        }

        public String render(String title) {
            return title + "@" + clock.now();
        }
    }

    /**
     * Constructor injection: dependency bắt buộc phải có ngay lúc khởi tạo.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Constructor ném {@code IllegalArgumentException} nếu {@code clock == null}.</li>
     *   <li>{@code render(title)} ném {@code IllegalArgumentException} nếu {@code title == null || title.isBlank()};
     *       ngược lại trả về {@code title + "@" + clock.now()}.</li>
     *   <li>{@code withClock(other)} trả về instance mới dùng {@code other} (ném {@code IllegalArgumentException}
     *       nếu {@code other == null}) và giữ nguyên instance hiện tại.</li>
     * </ul>
     */
    public static final class ConstructorInjectedService {

        private final Clock clock;

        public ConstructorInjectedService(Clock clock) {
            // SOLUTION-BEGIN throw Q3
            if (clock == null) {
                throw new IllegalArgumentException("Clock không được null.");
            }
            this.clock = clock;
            // SOLUTION-END
        }

        public String render(String title) {
            // SOLUTION-BEGIN throw Q3
            if (title == null || title.isBlank()) {
                throw new IllegalArgumentException("Title không được rỗng.");
            }
            return title + "@" + clock.now();
            // SOLUTION-END
        }

        public ConstructorInjectedService withClock(Clock other) {
            // SOLUTION-BEGIN throw Q3
            return new ConstructorInjectedService(other);
            // SOLUTION-END
        }
    }

    // Q1 — DI giải quyết vấn đề nào.
    static final Problem Q1_DI_PROBLEM = Problem.OBJECT_BUILDS_ITS_OWN_DEPENDENCIES; // SOLUTION-VALUE

    // Q2 — IoC rộng hơn DI (DI chỉ là một cách thực hiện IoC)?
    static final Boolean Q2_IOC_BROADER_THAN_DI = true; // SOLUTION-VALUE

    // Q3 — Gọi new SetterInjectedService().render("bc") trước khi setClock(...) có ném NullPointerException?
    static final Boolean Q3_SETTER_BEFORE_SET_THROWS_NPE = true; // SOLUTION-VALUE

    // Q4 — Gọi new FieldInjectedService().render("bc") trực tiếp ngoài container có ném NullPointerException?
    static final Boolean Q4_FIELD_INJECTED_WITHOUT_CONTAINER_THROWS_NPE = true; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * DI giải quyết việc object tự khởi tạo dependency bằng từ khóa new bên trong nó.
 * Khi dependency được truyền từ bên ngoài, test có thể thay bằng fake tất định (như FixedClock)
 * và cấu hình có thể đổi mà không phải sửa code nghiệp vụ.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * IoC (Inversion of Control) là nguyên lý đảo quyền điều khiển: luồng bên ngoài quyết định
 * khi nào và với thành phần nào code của bạn chạy (ví dụ framework gọi callback, event loop).
 * DI (Dependency Injection) là một dạng cụ thể của IoC cho việc cung cấp dependency:
 * nơi khác truyền dependency vào thay vì object tự lấy hoặc tự new.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Constructor injection đảm bảo mọi dependency bắt buộc có mặt ngay tại thời điểm khởi tạo,
 * nên object không bao giờ tồn tại ở trạng thái nửa vời (tránh NullPointerException lúc gọi method
 * như SetterInjectedService khi quên gọi setClock). Ngoài ra, danh sách tham số constructor
 * phơi bày rõ số lượng dependency và cho phép khai báo field final (immutable).
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Field injection giấu dependency vào field private mà không có tham số constructor hay setter.
 * Trong unit test Java thuần, không thể truyền fake bằng lệnh new bình thường: phải dựng
 * cả DI container hoặc dùng reflection dễ vỡ khi đổi tên field.
 * SOLUTION-END
 */
