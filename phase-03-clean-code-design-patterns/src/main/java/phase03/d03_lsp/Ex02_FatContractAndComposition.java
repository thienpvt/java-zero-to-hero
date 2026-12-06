package phase03.d03_lsp;

import java.util.ArrayList;
import java.util.List;

/**
 * LSP — Bài 2: Composition thay Inheritance và tách Fat Contract
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 3 (Liskov Substitution Principle), câu 4–5.
 * Cần làm trước: Ex01_RectangleSquare.
 * Cách làm: cài Q4 và Q5; chạy test trong {@code Ex02_FatContractAndCompositionTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q4 [CODE + TỰ TRẢ LỜI] Khi nào composition tốt hơn inheritance?
 *   Bắt đầu   : đọc interface {@code PaymentProcessor} và các implementation mẫu
 *               ({@code StripeProcessor}, {@code WalletProcessor}). Thay vì tạo subclass
 *               {@code AuditedStripeProcessor extends StripeProcessor} (khoá cứng vào Stripe),
 *               hãy cài {@code AuditedPaymentProcessor implements PaymentProcessor} dùng composition
 *               (giữ field {@code PaymentProcessor delegate} và danh sách {@code auditLog}).
 *   Code      :
 *               - Constructor {@code AuditedPaymentProcessor(PaymentProcessor delegate)}: ném
 *                 {@code IllegalArgumentException} nếu {@code delegate == null}.
 *               - {@code charge(String orderId, long amountCents)}: ném
 *                 {@code IllegalArgumentException} nếu {@code orderId == null || orderId.isBlank()}
 *                 hoặc {@code amountCents <= 0}; gọi {@code delegate.charge(orderId, amountCents)}
 *                 lấy chuỗi {@code result}; ghi dòng {@code "CHARGE:" + orderId + ":" + amountCents + "->" + result}
 *                 vào audit log; trả về {@code result}.
 *               - {@code auditLog()}: trả về bản sao bất biến {@code List<String>} theo thứ tự ghi.
 *   Kiểm chứng: chạy {@code q04_auditedProcessorWrapsAnyDelegate}.
 *   Hoàn thành khi: test q04 xanh + viết xong khối ANSWER Q4 giải thích lợi thế thay đổi delegate
 *               lúc runtime và tránh coupling với lớp cha cụ thể.
 * <p>
 * Q5 [CODE + TỰ TRẢ LỜI] Interface quá lớn có thể khiến implementation vi phạm contract như thế nào?
 *   Bắt đầu   : đọc {@code BrokenFatShape} bên dưới — vì {@code FatShape} ép cả {@code areaMm2()}
 *               lẫn {@code rotate90()}, {@code BrokenFatSquare} buộc phải ném
 *               {@code UnsupportedOperationException} ở {@code rotate90()}.
 *               Hãy tách thành 2 interface hẹp: {@code Shape} (chỉ có {@code areaMm2()}) và
 *               {@code Rotatable} (chỉ có {@code rotate90()}), rồi cài {@code Rectangle} (cài cả
 *               {@code Shape, Rotatable}) và {@code Square} (chỉ cài {@code Shape}).
 *   Code      :
 *               - {@code Rectangle(int widthMm, int heightMm)}: ném {@code IllegalArgumentException}
 *                 nếu {@code widthMm <= 0 || heightMm <= 0}; {@code areaMm2()} trả
 *                 {@code (long) widthMm * heightMm}; {@code rotate90()} trả về
 *                 {@code new Rectangle(heightMm, widthMm)}.
 *               - {@code Square(int sideMm)}: ném {@code IllegalArgumentException} nếu
 *                 {@code sideMm <= 0}; {@code areaMm2()} trả {@code (long) sideMm * sideMm};
 *                 KHÔNG implements {@code Rotatable}.
 *   Kiểm chứng: chạy {@code q05_segregatedRotatableContract}.
 *   Hoàn thành khi: test q05 xanh + viết xong khối ANSWER Q5 nêu rõ tách capability khỏi
 *               fat interface giúp loại bỏ nhu cầu giả lập/ném exception.
 */
public class Ex02_FatContractAndComposition {

    /** Contract xử lý thanh toán. */
    public interface PaymentProcessor {
        String charge(String orderId, long amountCents);
    }

    public static final class StripeProcessor implements PaymentProcessor {
        @Override
        public String charge(String orderId, long amountCents) {
            return "stripe:" + orderId + ":" + amountCents;
        }
    }

    public static final class WalletProcessor implements PaymentProcessor {
        @Override
        public String charge(String orderId, long amountCents) {
            return "wallet:" + orderId + ":" + amountCents;
        }
    }

    /**
     * Bọc mọi {@code PaymentProcessor} bằng composition để ghi nhận audit log mà không phụ thuộc
     * kế thừa vào {@code StripeProcessor} hay một implementation cụ thể nào.
     */
    public static final class AuditedPaymentProcessor implements PaymentProcessor {

        private final PaymentProcessor delegate;
        private final List<String> entries = new ArrayList<>();

        public AuditedPaymentProcessor(PaymentProcessor delegate) {
            // SOLUTION-BEGIN throw Q4
            if (delegate == null) {
                throw new IllegalArgumentException("delegate không được null.");
            }
            this.delegate = delegate;
            // SOLUTION-END
        }

        @Override
        public String charge(String orderId, long amountCents) {
            // SOLUTION-BEGIN throw Q4
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("orderId không được rỗng.");
            }
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            String result = delegate.charge(orderId, amountCents);
            entries.add("CHARGE:" + orderId + ":" + amountCents + "->" + result);
            return result;
            // SOLUTION-END
        }

        public List<String> auditLog() {
            // SOLUTION-BEGIN throw Q4
            return List.copyOf(entries);
            // SOLUTION-END
        }
    }

    /** Cho sẵn, không sửa: ví dụ xấu khi nhồi rotate90() vào mọi hình học. */
    interface FatShape {
        long areaMm2();

        FatShape rotate90();
    }

    static final class BrokenFatSquare implements FatShape {
        private final int sideMm;

        BrokenFatSquare(int sideMm) {
            this.sideMm = sideMm;
        }

        @Override
        public long areaMm2() {
            return (long) sideMm * sideMm;
        }

        @Override
        public FatShape rotate90() {
            throw new UnsupportedOperationException("Hình vuông không cần xoay 90 độ.");
        }
    }

    /** Hợp đồng chung tối thiểu: mọi hình đều có diện tích. */
    public interface Shape {
        long areaMm2();
    }

    /** Khả năng xoay 90 độ: chỉ những hình có hướng (width/height khác biệt) mới cài đặt. */
    public interface Rotatable {
        Rotatable rotate90();
    }

    /** Hình chữ nhật: cài cả {@code Shape} và {@code Rotatable}. */
    public static final class Rectangle implements Shape, Rotatable {

        private final int widthMm;
        private final int heightMm;

        public Rectangle(int widthMm, int heightMm) {
            // SOLUTION-BEGIN throw Q5
            if (widthMm <= 0 || heightMm <= 0) {
                throw new IllegalArgumentException("Chiều rộng và chiều cao phải > 0.");
            }
            this.widthMm = widthMm;
            this.heightMm = heightMm;
            // SOLUTION-END
        }

        public int widthMm() {
            return widthMm;
        }

        public int heightMm() {
            return heightMm;
        }

        @Override
        public long areaMm2() {
            // SOLUTION-BEGIN throw Q5
            return (long) widthMm * heightMm;
            // SOLUTION-END
        }

        @Override
        public Rectangle rotate90() {
            // SOLUTION-BEGIN throw Q5
            return new Rectangle(heightMm, widthMm);
            // SOLUTION-END
        }
    }

    /** Hình vuông: chỉ cài {@code Shape}, không phải giả lập {@code rotate90()}. */
    public static final class Square implements Shape {

        private final int sideMm;

        public Square(int sideMm) {
            // SOLUTION-BEGIN throw Q5
            if (sideMm <= 0) {
                throw new IllegalArgumentException("Cạnh hình vuông phải > 0.");
            }
            this.sideMm = sideMm;
            // SOLUTION-END
        }

        @Override
        public long areaMm2() {
            // SOLUTION-BEGIN throw Q5
            return (long) sideMm * sideMm;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Composition tốt hơn inheritance khi mục tiêu là tái sử dụng hoặc bổ sung hành vi (has-a / wraps-a)
 * chứ không phải quan hệ subtype thực sự. AuditedPaymentProcessor giữ một PaymentProcessor delegate nên
 * có thể bọc StripeProcessor, WalletProcessor, hoặc fake trong test mà không bị khoá cứng vào một
 * lớp cha cụ thể hay lệ thuộc chi tiết nội bộ của lớp cha (fragile base class).
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Interface quá lớn ép mọi lớp triển khai phải cài cả những method không phù hợp với bản chất của
 * chúng, dẫn tới giả lập sai hoặc ném UnsupportedOperationException (như BrokenFatSquare.rotate90()).
 * Khi tách Rotatable ra khỏi Shape, mỗi implementation chỉ hứa những gì nó thực sự đảm bảo được.
 * SOLUTION-END
 */
