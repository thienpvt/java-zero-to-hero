package phase03.d14_decorator;

import java.util.List;
import java.util.Objects;

/**
 * Decorator — Bài 1: thêm logging và metrics mà giữ nguyên interface {@code PaymentService}.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 14 (Decorator Pattern), câu 1, 2, 4.
 * Cần làm trước: {@code d13_adapter}.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_LoggingAndMetricsTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q1 [DỰ ĐOÁN + CODE] Decorator khác inheritance thế nào?
 *   Bắt đầu   : giả sử hệ thống có 2 service gốc ({@code StripePayment}, {@code MomoPayment}) và
 *               2 tính năng bổ sung độc lập ({@code Logging}, {@code Metrics}, tạo 4 tổ hợp:
 *               gốc, +Log, +Metrics, +Log+Metrics). Nếu dùng kế thừa cứng cho mọi tổ hợp thì cần
 *               bao nhiêu class tất cả (so với {@code 2 + 2 = 4} class khi dùng Decorator)?
 *               Điền {@code Q1_SUBCLASS_COUNT_FOR_2_CORES_4_COMBOS} (thay {@code null}).
 *   Code      : cài đặt {@code LoggingPaymentService} và {@code MetricsPaymentService} cùng
 *               implement {@code PaymentService}:
 *               <ul>
 *                 <li>{@code LoggingPaymentService(PaymentService delegate, List<String> logs)}:
 *                     trong {@code pay(long amountCents)}, thêm {@code "before:" + amountCents}
 *                     vào {@code logs} trước khi gọi {@code delegate.pay(amountCents)}. Nếu
 *                     {@code delegate.pay} thành công, thêm {@code "after:" + amountCents} vào
 *                     {@code logs} rồi trả nguyên kết quả. Nếu {@code delegate.pay} ném
 *                     {@code RuntimeException}, thêm {@code "error:" + amountCents} vào
 *                     {@code logs} trong khối {@code catch} rồi ném tiếp exception đó.</li>
 *                 <li>{@code MetricsPaymentService(PaymentService delegate)}:
 *                     trong {@code pay(long amountCents)}, tăng {@code totalCalls} lên 1 trước
 *                     khi gọi {@code delegate.pay(amountCents)}. Nếu thành công, tăng
 *                     {@code successes} lên 1, cộng {@code amountCents} vào
 *                     {@code totalSuccessAmountCents} rồi trả nguyên kết quả. Nếu
 *                     {@code delegate.pay} ném {@code RuntimeException}, tăng {@code failures}
 *                     lên 1 rồi ném tiếp exception đó.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q01_*}.
 *   Hoàn thành khi: mọi test {@code q01_*} xanh và {@code ANSWER Q1} nêu rõ composition lúc
 *               runtime tránh bùng nổ tổ hợp subclass.
 *
 * <p>
 * Q2 [DỰ ĐOÁN] Decorator khác Proxy ở mục đích gì?
 *   Bắt đầu   : so sánh hai wrapper cùng giữ nguyên interface {@code PaymentService}:
 *               {@code LoggingPaymentService} (luôn chuyển tiếp và ghi thêm log) với
 *               {@code AuthProxy} (kiểm tra quyền, có thể từ chối không gọi xuống target);
 *               điền {@code Q2_DECORATOR_VS_PROXY} bằng một giá trị của {@code Difference}.
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} phân biệt bổ sung hành vi vs kiểm soát truy cập.
 *
 * <p>
 * Q4 [DỰ ĐOÁN] Java I/O sử dụng ý tưởng decorator như thế nào?
 *   Bắt đầu   : mở {@code java.io.BufferedInputStream} (Ctrl+N → {@code BufferedInputStream}) xem
 *               constructor nhận {@code InputStream} và lớp cha {@code FilterInputStream} cũng
 *               kế thừa {@code InputStream} — giống {@code new BufferedInputStream(new FileInputStream(...))};
 *               điền {@code Q4_JAVA_IO} bằng một giá trị của {@code IoIdea}.
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q4} mô tả bọc stream bằng stream khác cùng kiểu.
 */
public class Ex01_LoggingAndMetrics {

    /** Decorator khác Proxy ở mục đích. */
    public enum Difference {
        SAME_THING,
        ADDS_BEHAVIOR_VS_CONTROLS_ACCESS,
        PROXY_IS_FASTER
    }

    /** Cách Java I/O áp dụng Decorator. */
    public enum IoIdea {
        ONE_MONOLITHIC_STREAM_CLASS,
        WRAP_A_STREAM_WITH_ANOTHER_OF_THE_SAME_INTERFACE,
        STREAMS_CANNOT_BE_COMPOSED
    }

    /** Contract chung mà cả core service và mọi decorator đều tuân theo. */
    public interface PaymentService {

        String pay(long amountCents);
    }

    /** Cho sẵn, không sửa: service gốc chỉ lo thanh toán, không biết logging hay metrics. */
    public static final class PlainPayment implements PaymentService {

        @Override
        public String pay(long amountCents) {
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            return "paid:" + amountCents;
        }
    }

    // Q1 — 2 core service x 4 tổ hợp tính năng (gốc, +Log, +Metrics, +Log+Metrics) cần bao nhiêu class nếu dùng kế thừa.
    static final Integer Q1_SUBCLASS_COUNT_FOR_2_CORES_4_COMBOS = 8; // SOLUTION-VALUE

    // Q2 — Decorator khác Proxy ở mục đích gì.
    static final Difference Q2_DECORATOR_VS_PROXY = Difference.ADDS_BEHAVIOR_VS_CONTROLS_ACCESS; // SOLUTION-VALUE

    // Q4 — Java I/O áp dụng Decorator như thế nào.
    static final IoIdea Q4_JAVA_IO = IoIdea.WRAP_A_STREAM_WITH_ANOTHER_OF_THE_SAME_INTERFACE; // SOLUTION-VALUE

    /** Decorator ghi log trước, sau và khi lỗi mà không đổi contract {@code PaymentService}. */
    public static final class LoggingPaymentService implements PaymentService {

        private final PaymentService delegate;
        private final List<String> logs;

        public LoggingPaymentService(PaymentService delegate, List<String> logs) {
            this.delegate = Objects.requireNonNull(delegate, "delegate");
            this.logs = Objects.requireNonNull(logs, "logs");
        }

        @Override
        public String pay(long amountCents) {
            // SOLUTION-BEGIN throw Q1
            logs.add("before:" + amountCents);
            try {
                String result = delegate.pay(amountCents);
                logs.add("after:" + amountCents);
                return result;
            } catch (RuntimeException ex) {
                logs.add("error:" + amountCents);
                throw ex;
            }
            // SOLUTION-END
        }
    }

    /** Decorator đếm số lần gọi thành công/thất bại và tổng tiền thành công. */
    public static final class MetricsPaymentService implements PaymentService {

        private final PaymentService delegate;
        private int totalCalls;
        private int successes;
        private int failures;
        private long totalSuccessAmountCents;

        public MetricsPaymentService(PaymentService delegate) {
            this.delegate = Objects.requireNonNull(delegate, "delegate");
        }

        @Override
        public String pay(long amountCents) {
            // SOLUTION-BEGIN throw Q1
            totalCalls++;
            try {
                String result = delegate.pay(amountCents);
                successes++;
                totalSuccessAmountCents += amountCents;
                return result;
            } catch (RuntimeException ex) {
                failures++;
                throw ex;
            }
            // SOLUTION-END
        }

        public int totalCalls() {
            return totalCalls;
        }

        public int successes() {
            return successes;
        }

        public int failures() {
            return failures;
        }

        public long totalSuccessAmountCents() {
            return totalSuccessAmountCents;
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Kế thừa đòi hỏi tạo một subclass cho từng tổ hợp (M core x 2^K tính năng = 2 x 4 = 8 class),
 * nhanh chóng bùng nổ khi thêm retry hoặc tracing. Decorator dùng composition lúc runtime: mỗi
 * tính năng là 1 class bọc cùng interface PaymentService (chỉ cần M + K = 2 + 2 = 4 class),
 * ghép theo tổ hợp bất kỳ mà không sửa class cũ.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Về cấu trúc cả hai đều bọc đối tượng cùng interface, nhưng khác nhau ở ý định: Decorator bổ sung
 * hành vi (log, metric, nén) xung quanh lời gọi và luôn ủy quyền xuống delegate; Proxy kiểm soát
 * quyền truy cập hoặc vòng đời target (lazy-load, security check, transaction boundary) và có thể
 * chặn không cho lời gọi tới target.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Java I/O thiết kế InputStream/OutputStream/Reader/Writer làm component chung, rồi cho các lớp
 * như BufferedInputStream, DataInputStream, GZIPInputStream bọc một InputStream khác qua
 * constructor. Nhờ cùng kiểu InputStream, ta có thể lồng BufferedInputStream(new FileInputStream(...))
 * để thêm buffer mà không phải tạo BufferedFileInputStream riêng.
 * SOLUTION-END
 */
