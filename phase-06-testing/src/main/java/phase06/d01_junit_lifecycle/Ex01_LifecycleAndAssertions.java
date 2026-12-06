package phase06.d01_junit_lifecycle;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * JUnit 5 Lifecycle và Assertions — Bài 1: Lifecycle PER_METHOD, assertAll, assertThrows và BigDecimal
 *
 * <p>Nguồn: 06-testing.md, mục 1 (JUnit 5 Lifecycle và Assertions), câu 1–5.
 * Cách làm: lần lượt điền dự đoán hoặc cài đặt code cho Q1–Q5, hoàn thành các khối ANSWER Q1–Q5
 * và chạy {@code Ex01_LifecycleAndAssertionsTest}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code validateOrderLine(String sku, int quantity, BigDecimal unitPrice)}:
 *       <ul>
 *         <li>Kiểm tra đủ 3 điều kiện (không dừng sớm ở lỗi đầu tiên) và gom vào {@code List<String> errors}:
 *             {@code sku == null || sku.isBlank()} -> {@code "sku must not be blank"};
 *             {@code quantity <= 0} -> {@code "quantity must be > 0"};
 *             {@code unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0} -> {@code "unitPrice must be > 0"}.</li>
 *         <li>Nếu có ít nhất 1 lỗi, ném {@link OrderValidationException} mang danh sách lỗi bất biến theo đúng thứ tự kiểm tra trên.</li>
 *         <li>Nếu hợp lệ, trả về {@link OrderLine} đã trim {@code sku} và chuẩn hóa {@code unitPrice} về scale 2 ({@link RoundingMode#HALF_UP}).</li>
 *       </ul>
 *   </li>
 *   <li>{@code parsePositiveAmount(String raw)}:
 *       <ul>
 *         <li>Nếu {@code raw == null || raw.isBlank()}, ném {@link InvalidAmountException} với {@code rawInput = raw} và {@code cause = null}.</li>
 *         <li>Parse bằng {@code new BigDecimal(raw.trim())}; nếu ném {@link NumberFormatException}, bọc lại thành
 *             {@link InvalidAmountException} giữ nguyên {@code rawInput = raw} và {@code cause = NumberFormatException}.</li>
 *         <li>Nếu giá trị {@code <= 0}, ném {@link InvalidAmountException} với {@code rawInput = raw} và {@code cause = null}.</li>
 *         <li>Hợp lệ trả về {@link BigDecimal} giữ giá trị đã parse.</li>
 *       </ul>
 *   </li>
 *   <li>{@code normalizeMoney(BigDecimal amount)}: nếu {@code amount == null} ném {@link IllegalArgumentException};
 *       ngược lại trả về {@code amount.setScale(2, RoundingMode.HALF_UP)}.</li>
 *   <li>{@code hasSameMonetaryValue(BigDecimal a, BigDecimal b)}: nếu {@code a == null || b == null} ném {@link IllegalArgumentException};
 *       trả về {@code a.compareTo(b) == 0} (không dùng {@code BigDecimal.equals}).</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Mặc định ({@code PER_METHOD}), JUnit 5 tạo instance test class như thế nào cho mỗi {@code @Test}?
 *   Bắt đầu   : đọc {@code simulatePerMethodLifecycle()} bên dưới. Nếu mỗi test chạy trên một instance mới
 *               có field {@code counter = 0} và tăng {@code counter++}, giá trị {@code counter} ở test thứ hai
 *               là bao nhiêu? Điền {@code Q1_SECOND_TEST_COUNTER} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_perMethodLifecycleCreatesFreshInstance} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Thứ tự chạy {@code @BeforeAll}, {@code @BeforeEach}, {@code @Test}, {@code @AfterEach},
 * {@code @AfterAll} là gì, và khi {@code @BeforeEach} ném lỗi thì {@code @AfterEach} có chạy không?
 *   Bắt đầu   : đọc {@code simulateLifecycleWhenBeforeEachFails()} bên dưới. Khi {@code @BeforeEach} ném exception,
 *               {@code @AfterEach} có vẫn được thực thi để dọn tài nguyên không? Điền
 *               {@code Q2_AFTER_EACH_RUNS_WHEN_BEFORE_EACH_FAILS} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q02_afterEachRunsWhenBeforeEachFails} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE + TỰ TRẢ LỜI] {@code assertAll} giải quyết nhược điểm gì so với việc viết nhiều {@code assertEquals} liên tiếp?
 *   Bắt đầu   : cài đặt {@code validateOrderLine(String, int, BigDecimal)} theo đúng hợp đồng API để test dùng
 *               {@code assertAll} kiểm tra đồng thời nhiều trường hợp lệ và toàn bộ danh sách lỗi khi dữ liệu sai.
 *   Kiểm chứng: chạy {@code q03_validateOrderLineCollectsAllErrors} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE + TỰ TRẢ LỜI] Làm sao kiểm tra {@code getCause()} và thông tin lỗi chi tiết sau khi dùng {@code assertThrows}?
 *   Bắt đầu   : cài đặt {@code parsePositiveAmount(String)} theo đúng hợp đồng API để trả về {@link InvalidAmountException}
 *               có {@code rawInput()} và {@code getCause()}.
 *   Kiểm chứng: chạy {@code q04_parsePositiveAmountExposesCauseAndRawInput} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Vì sao {@code assertEquals(new BigDecimal("10.0"), new BigDecimal("10.00"))} thất bại và cách kiểm tra đúng cho tiền tệ là gì?
 *   Bắt đầu   : điền {@code Q5_BIG_DECIMAL_EQUALS_IGNORES_SCALE} ({@code true} nếu {@code BigDecimal.equals} bỏ qua scale,
 *               {@code false} nếu {@code equals} phân biệt scale khiến {@code "10.0".equals("10.00")} là false),
 *               và cài đặt {@code normalizeMoney(BigDecimal)} + {@code hasSameMonetaryValue(BigDecimal, BigDecimal)}.
 *   Kiểm chứng: chạy {@code q05_bigDecimalScaleTrapAndMonetaryComparison} và viết {@code ANSWER Q5}.
 */
public final class Ex01_LifecycleAndAssertions {

    private Ex01_LifecycleAndAssertions() {
    }

    // Q1 — Giá trị field counter ở @Test thứ hai dưới mặc định PER_METHOD.
    static final Integer Q1_SECOND_TEST_COUNTER = 1; // SOLUTION-VALUE

    // Q2 — @AfterEach có vẫn chạy khi @BeforeEach ném exception không?
    static final Boolean Q2_AFTER_EACH_RUNS_WHEN_BEFORE_EACH_FAILS = true; // SOLUTION-VALUE

    // Q5 — BigDecimal.equals có bỏ qua khác biệt scale ("10.0" vs "10.00") không?
    static final Boolean Q5_BIG_DECIMAL_EQUALS_IGNORES_SCALE = false; // SOLUTION-VALUE

    /** Cho sẵn để dự đoán Q1: mô phỏng PER_METHOD (mỗi @Test dùng một instance mới). */
    static final class PerMethodProbe {
        private int counter = 0;

        int runSingleTestAndIncrement() {
            counter++;
            return counter;
        }
    }

    static int simulateSecondTestCounterUnderPerMethod() {
        PerMethodProbe firstTestInstance = new PerMethodProbe();
        firstTestInstance.runSingleTestAndIncrement();
        PerMethodProbe secondTestInstance = new PerMethodProbe();
        return secondTestInstance.runSingleTestAndIncrement();
    }

    /** Cho sẵn để dự đoán Q2: mô phỏng JUnit lifecycle khi beforeEach ném exception. */
    static List<String> simulateLifecycleWhenBeforeEachFails() {
        List<String> events = new ArrayList<>();
        events.add("BeforeAll");
        try {
            events.add("BeforeEach");
            throw new IllegalStateException("setup failed");
        } catch (RuntimeException ignored) {
            // @Test bị bỏ qua vì @BeforeEach thất bại, nhưng JUnit vẫn chạy @AfterEach.
        } finally {
            events.add("AfterEach");
        }
        events.add("AfterAll");
        return List.copyOf(events);
    }

    public record OrderLine(String sku, int quantity, BigDecimal unitPrice) {
    }

    public static final class OrderValidationException extends RuntimeException {
        private final List<String> errors;

        public OrderValidationException(List<String> errors) {
            super(String.join("; ", errors));
            this.errors = List.copyOf(errors);
        }

        public List<String> errors() {
            return errors;
        }
    }

    public static final class InvalidAmountException extends RuntimeException {
        private final String rawInput;

        public InvalidAmountException(String message, String rawInput, Throwable cause) {
            super(message, cause);
            this.rawInput = rawInput;
        }

        public String rawInput() {
            return rawInput;
        }
    }

    public static OrderLine validateOrderLine(String sku, int quantity, BigDecimal unitPrice) {
        // SOLUTION-BEGIN throw Q3
        List<String> errors = new ArrayList<>();
        if (sku == null || sku.isBlank()) {
            errors.add("sku must not be blank");
        }
        if (quantity <= 0) {
            errors.add("quantity must be > 0");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            errors.add("unitPrice must be > 0");
        }
        if (!errors.isEmpty()) {
            throw new OrderValidationException(errors);
        }
        return new OrderLine(sku.trim(), quantity, normalizeMoney(unitPrice));
        // SOLUTION-END
    }

    public static BigDecimal parsePositiveAmount(String raw) {
        // SOLUTION-BEGIN throw Q4
        if (raw == null || raw.isBlank()) {
            throw new InvalidAmountException("Amount must not be blank", raw, null);
        }
        final BigDecimal parsed;
        try {
            parsed = new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new InvalidAmountException("Invalid decimal format: " + raw, raw, ex);
        }
        if (parsed.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Amount must be > 0", raw, null);
        }
        return parsed;
        // SOLUTION-END
    }

    public static BigDecimal normalizeMoney(BigDecimal amount) {
        // SOLUTION-BEGIN throw Q5
        if (amount == null) {
            throw new IllegalArgumentException("amount must not be null");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
        // SOLUTION-END
    }

    public static boolean hasSameMonetaryValue(BigDecimal a, BigDecimal b) {
        // SOLUTION-BEGIN throw Q5
        if (a == null || b == null) {
            throw new IllegalArgumentException("Monetary operands must not be null");
        }
        return a.compareTo(b) == 0;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Mặc định (Lifecycle.PER_METHOD), JUnit 5 khởi tạo một instance test class mới cho mỗi @Test method.
 * Nhờ vậy field của test class không rò rỉ state sang test khác; test thứ hai bắt đầu lại từ trạng thái sạch nên counter bằng 1.
 * Chỉ dùng Lifecycle.PER_CLASS khi có lý do chia sẻ setup đắt đỏ và không giữ mutable state giữa các test.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Thứ tự chuẩn là: @BeforeAll -> (@BeforeEach -> @Test -> @AfterEach) lặp cho từng @Test -> @AfterAll.
 * Nếu @BeforeEach ném exception, @Test tương ứng bị bỏ qua nhưng @AfterEach vẫn chạy trong khối cleanup để đóng tài nguyên đã mở trước khi lỗi.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Khi viết nhiều assertEquals liên tiếp, test dừng ngay ở assertion đầu tiên bị fail và che khuất các lỗi còn lại.
 * assertAll thực thi toàn bộ lambda assertion rồi gom mọi thất bại vào MultipleFailuresError, giúp thấy đầy đủ bức tranh lỗi trong một lần chạy.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * assertThrows(ExpectedType.class, () -> ...) trả về chính instance exception đã bị ném.
 * Ta hứng lại biến exception đó để kiểm tra getMessage(), các field nghiệp vụ như rawInput() và getCause() (ví dụ NumberFormatException).
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * BigDecimal.equals so sánh cả unscaled value lẫn scale, nên new BigDecimal("10.0").equals(new BigDecimal("10.00")) trả false.
 * Khi kiểm tra tiền tệ, phải dùng compareTo(...) == 0, AssertJ isEqualByComparingTo(...), hoặc chuẩn hóa scale đồng nhất trước khi so sánh.
 * SOLUTION-END
 */
