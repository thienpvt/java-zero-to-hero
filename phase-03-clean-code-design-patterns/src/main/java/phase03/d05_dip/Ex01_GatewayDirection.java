package phase03.d05_dip;

/**
 * DIP — Bài 1: Đảo hướng phụ thuộc qua Gateway Port
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 5 (Dependency Inversion Principle), câu 1–3.
 * Cần làm trước: d04_isp.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_GatewayDirectionTest} bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Dependency Inversion và Dependency Injection khác nhau thế nào?
 *   Bắt đầu   : đọc {@code DiWithoutDipService} (nhận {@code StripeClient} qua constructor — tức
 *               có dùng DI) và so với {@code CheckoutService} (nhận interface {@code PaymentGateway}).
 *               {@code DiWithoutDipService} đã thoả mãn DIP chưa?
 *               Điền {@code Q1_DI_WITH_CONCRETE_STRIPE_SATISFIES_DIP} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_diVsDip_prediction}.
 *   Hoàn thành khi: test q01 xanh + viết xong khối ANSWER Q1 tách rõ DI (cơ chế truyền dependency
 *               lúc runtime) khỏi DIP (hướng phụ thuộc lúc compile phải trỏ vào abstraction).
 * <p>
 * Q2 [CODE + TỰ TRẢ LỜI] DIP giải quyết coupling như thế nào?
 *   Bắt đầu   : đọc {@code DirectStripeOrderService} (tự {@code new StripeClient()} bên trong) rồi
 *               cài {@code CheckoutService} chỉ phụ thuộc {@code PaymentGateway}.
 *   Code      :
 *               - Constructor {@code CheckoutService(PaymentGateway gateway)}: ném
 *                 {@code IllegalArgumentException} nếu {@code gateway == null}.
 *               - {@code checkout(String orderId, long amountCents)}:
 *                 1) Ném {@code IllegalArgumentException} nếu {@code orderId == null || orderId.isBlank()}
 *                    hoặc {@code amountCents <= 0}.
 *                 2) Gọi {@code PaymentChargeResult result = gateway.charge(orderId, amountCents)}.
 *                    Nếu {@code result == null}, ném {@code IllegalStateException}.
 *                 3) Nếu {@code result.approved()} true, trả về
 *                    {@code new Receipt(orderId, amountCents, "PAID", result.transactionId())}.
 *                 4) Nếu {@code result.approved()} false, trả về
 *                    {@code new Receipt(orderId, amountCents, "DECLINED", result.reason())}.
 *   Kiểm chứng: chạy {@code q02_checkoutServiceSuccessAndDecline}.
 *   Hoàn thành khi: test q02 xanh + viết xong khối ANSWER Q2 nêu rõ high-level policy không còn
 *               import hay biết lớp low-level {@code StripeClient}.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Có cần tạo interface cho mọi class không?
 *   Bắt đầu   : đọc {@code SimpleLineTotalHelper} bên dưới (hàm tính thuần nội bộ, không I/O, chỉ
 *               có 1 cách tính). Có cần tạo thêm interface {@code LineTotalCalculator} cho
 *               {@code SimpleLineTotalHelper} không?
 *               Điền {@code Q3_PURE_INTERNAL_MATH_NEEDS_INTERFACE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_noNeedInterfaceForEveryClass_prediction}.
 *   Hoàn thành khi: test q03 xanh + viết xong khối ANSWER Q3 nêu rõ chỉ tạo abstraction ở
 *               boundary có hệ ngoài (I/O, network, DB) hoặc có biến thể thật.
 */
public class Ex01_GatewayDirection {

    /** Kết quả từ low-level gateway trả về. */
    public record PaymentChargeResult(boolean approved, String transactionId, String reason) {
    }

    /** Biên lai domain do {@code CheckoutService} tạo ra. */
    public record Receipt(String orderId, long amountCents, String status, String reference) {
    }

    /** High-level port thuộc policy đặt hàng. */
    public interface PaymentGateway {
        PaymentChargeResult charge(String orderId, long amountCents);
    }

    /** Low-level SDK cụ thể (giả lập Stripe client). */
    static final class StripeClient {
        String submitStripeCharge(long cents, String token) {
            return "stripe_tx_" + token + "_" + cents;
        }
    }

    /** Cho sẵn, không sửa: vừa vi phạm DIP vừa tự khởi tạo concrete class (không DI). */
    static final class DirectStripeOrderService {
        Receipt checkout(String orderId, long amountCents) {
            StripeClient client = new StripeClient();
            String txId = client.submitStripeCharge(amountCents, "tok_live");
            return new Receipt(orderId, amountCents, "PAID", txId);
        }
    }

    /**
     * Cho sẵn, không sửa: có dùng DI (constructor injection) nhưng vẫn vi phạm DIP vì field và
     * constructor trỏ thẳng vào concrete low-level {@code StripeClient}.
     */
    static final class DiWithoutDipService {
        private final StripeClient stripeClient;

        DiWithoutDipService(StripeClient stripeClient) {
            this.stripeClient = stripeClient;
        }

        Receipt checkout(String orderId, long amountCents) {
            String txId = stripeClient.submitStripeCharge(amountCents, "tok_live");
            return new Receipt(orderId, amountCents, "PAID", txId);
        }
    }

    /** Hàm tính toán nội bộ thuần tuý, không I/O, không phụ thuộc hệ ngoài. */
    static final class SimpleLineTotalHelper {
        long lineTotalCents(long unitCents, int qty) {
            return Math.multiplyExact(unitCents, (long) qty);
        }
    }

    /** Bản đúng DIP: policy phụ thuộc port {@code PaymentGateway}, không phụ thuộc {@code StripeClient}. */
    public static final class CheckoutService {

        private final PaymentGateway gateway;

        public CheckoutService(PaymentGateway gateway) {
            // SOLUTION-BEGIN throw Q2
            if (gateway == null) {
                throw new IllegalArgumentException("PaymentGateway không được null.");
            }
            this.gateway = gateway;
            // SOLUTION-END
        }

        public Receipt checkout(String orderId, long amountCents) {
            // SOLUTION-BEGIN throw Q2
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("orderId không được rỗng.");
            }
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            PaymentChargeResult result = gateway.charge(orderId, amountCents);
            if (result == null) {
                throw new IllegalStateException("Gateway trả về kết quả null.");
            }
            if (result.approved()) {
                return new Receipt(orderId, amountCents, "PAID", result.transactionId());
            }
            return new Receipt(orderId, amountCents, "DECLINED", result.reason());
            // SOLUTION-END
        }
    }

    // Q1 — DiWithoutDipService nhận StripeClient qua constructor (có DI) nhưng có đạt DIP không?
    static final Boolean Q1_DI_WITH_CONCRETE_STRIPE_SATISFIES_DIP = false; // SOLUTION-VALUE

    // Q3 — SimpleLineTotalHelper (tính thuần nội bộ, 1 impl) có cần tạo interface riêng không?
    static final Boolean Q3_PURE_INTERNAL_MATH_NEEDS_INTERFACE = false; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * DI (Dependency Injection) là cơ chế truyền dependency từ ngoài vào (constructor/setter) thay vì tự
 * new bên trong. DIP (Dependency Inversion Principle) là nguyên lý kiến trúc về hướng phụ thuộc:
 * module cấp cao phải phụ thuộc abstraction chứ không phụ thuộc implementation cấp thấp.
 * DiWithoutDipService dùng DI qua constructor nhưng vẫn trỏ thẳng vào concrete StripeClient nên
 * chưa đạt DIP.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * CheckoutService chỉ phụ thuộc port PaymentGateway do chính lớp nghiệp vụ định nghĩa. Mọi adapter
 * như Stripe hay MoMo đều phải implement PaymentGateway (hướng phụ thuộc đảo ngược về phía policy).
 * Nhờ vậy đổi cổng thanh toán hay kiểm thử bằng fake không phải chạm một dòng code nào của
 * CheckoutService.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không. Interface là một lớp gián tiếp có chi phí đọc và điều hướng. Với hàm nội bộ thuần tuý
 * không I/O và chỉ có một cách làm như SimpleLineTotalHelper, gọi thẳng class cụ thể đơn giản và
 * rõ ràng hơn. Chỉ nên đặt interface ở boundary giao tiếp hệ ngoài hoặc nơi có biến thể thật.
 * SOLUTION-END
 */
