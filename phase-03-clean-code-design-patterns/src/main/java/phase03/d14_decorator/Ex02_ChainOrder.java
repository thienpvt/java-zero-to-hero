package phase03.d14_decorator;

import java.util.List;
import java.util.Objects;
import phase03.d14_decorator.Ex01_LoggingAndMetrics.PaymentService;

/**
 * Decorator — Bài 2: chuỗi nhiều decorator, thứ tự chạy và call stack.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 14 (Decorator Pattern), câu 3, 5.
 * Cần làm trước: {@code Ex01_LoggingAndMetrics}.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex02_ChainOrderTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q3 [CODE] Có thể chain nhiều decorator không?
 *   Bắt đầu   : đọc {@code RecordedCorePayment} bên dưới (thêm {@code "core:" + amountCents} vào
 *               {@code trace} rồi trả {@code "paid:" + amountCents}).
 *   Code      : cài đặt {@code TracingDecorator} và {@code composeOuterToInner}:
 *               <ul>
 *                 <li>{@code TracingDecorator(String name, PaymentService delegate, List<String> trace)}:
 *                     constructor kiểm tra {@code name != null && !name.isBlank()} (ném
 *                     {@code IllegalArgumentException}), {@code delegate != null} và
 *                     {@code trace != null} (ném {@code NullPointerException}).</li>
 *                 <li>{@code TracingDecorator.pay(long amountCents)}: thêm {@code name + ":before"}
 *                     vào {@code trace}, gọi {@code delegate.pay(amountCents)} trong {@code try},
 *                     và luôn thêm {@code name + ":after"} trong {@code finally} (kể cả khi
 *                     {@code delegate.pay} ném exception).</li>
 *                 <li>{@code composeOuterToInner(List<String> namesOuterToInner, PaymentService core, List<String> trace)}:
 *                     kiểm tra tham số không null; bọc {@code core} bằng {@code TracingDecorator}
 *                     sao cho phần tử chỉ số {@code 0} của {@code namesOuterToInner} là lớp
 *                     ngoài cùng và phần tử cuối bọc trực tiếp {@code core} (duyệt ngược từ cuối
 *                     về đầu).</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q03_*}.
 *   Hoàn thành khi: mọi test {@code q03_*} xanh (đổi thứ tự danh sách tên phải tạo ra chuỗi
 *               {@code trace} khác nhau tương ứng) và viết xong {@code ANSWER Q3}.
 *
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Decorator có thể làm call stack khó hiểu như thế nào?
 *   Bắt đầu   : theo dõi luồng chạy của
 *               {@code composeOuterToInner(List.of("auth", "metrics"), new RecordedCorePayment(trace), trace).pay(1_000)};
 *               điền {@code Q5_EXPECTED_TRACE} bằng {@code List.of(...)} chứa chính xác chuỗi
 *               sự kiện được ghi vào {@code trace}.
 *   Kiểm chứng: chạy {@code q05_prediction}; đặt breakpoint tại {@code RecordedCorePayment.pay} và
 *               nhìn cửa sổ Frames (Call Stack) để thấy nhiều khung {@code pay()} lồng nhau.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q5} phân tích tác động lên stack trace và debug.
 */
public class Ex02_ChainOrder {

    /** Cho sẵn, không sửa: service lõi ghi dấu vào {@code trace} khi được gọi tới. */
    public static final class RecordedCorePayment implements PaymentService {

        private final List<String> trace;

        public RecordedCorePayment(List<String> trace) {
            this.trace = Objects.requireNonNull(trace, "trace");
        }

        @Override
        public String pay(long amountCents) {
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            trace.add("core:" + amountCents);
            return "paid:" + amountCents;
        }
    }

    /** Decorator ghi vết {@code <name>:before} và {@code <name>:after} vào cùng một {@code trace}. */
    public static final class TracingDecorator implements PaymentService {

        private final String name;
        private final PaymentService delegate;
        private final List<String> trace;

        public TracingDecorator(String name, PaymentService delegate, List<String> trace) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("name không được trống.");
            }
            this.name = name;
            this.delegate = Objects.requireNonNull(delegate, "delegate");
            this.trace = Objects.requireNonNull(trace, "trace");
        }

        @Override
        public String pay(long amountCents) {
            // SOLUTION-BEGIN throw Q3
            trace.add(name + ":before");
            try {
                return delegate.pay(amountCents);
            } finally {
                trace.add(name + ":after");
            }
            // SOLUTION-END
        }
    }

    /** Ghép chuỗi {@code TracingDecorator} từ ngoài vào trong quanh {@code core}. */
    public static PaymentService composeOuterToInner(
            List<String> namesOuterToInner, PaymentService core, List<String> trace) {
        // SOLUTION-BEGIN throw Q3
        Objects.requireNonNull(namesOuterToInner, "namesOuterToInner");
        Objects.requireNonNull(core, "core");
        Objects.requireNonNull(trace, "trace");
        PaymentService current = core;
        for (int i = namesOuterToInner.size() - 1; i >= 0; i--) {
            current = new TracingDecorator(namesOuterToInner.get(i), current, trace);
        }
        return current;
        // SOLUTION-END
    }

    // Q5 — trace chính xác khi gọi composeOuterToInner(List.of("auth", "metrics"), core, trace).pay(1_000).
    static final List<String> Q5_EXPECTED_TRACE = List.of("auth:before", "metrics:before", "core:1000", "metrics:after", "auth:after"); // SOLUTION-VALUE
}

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Có thể chain tùy ý nhiều decorator vì mọi lớp đều implement cùng PaymentService.
 * Thứ tự ghép quyết định hành vi vào/ra kiểu ngăn xếp (LIFO): lớp ngoài cùng chạy phần before
 * trước tiên và chạy phần after sau cùng. Chỉ cần đảo ["auth", "metrics"] thành ["metrics", "auth"]
 * là thứ tự thực thi quan sát được thay đổi hoàn toàn.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Mỗi decorator thêm một frame PaymentService.pay() vào call stack, nên chuỗi N decorator tạo
 * stack sâu thêm N tầng cùng tên hàm khi xảy ra lỗi ở lõi. Ngoài ra, thứ tự bọc thực tế thường
 * nằm ở file wiring/DI thay vì chỗ gọi, nên đọc code tại caller không thấy được lớp nào chạy trước
 * hay decorator nào đang nuốt/biến đổi ngoại lệ.
 * SOLUTION-END
 */
