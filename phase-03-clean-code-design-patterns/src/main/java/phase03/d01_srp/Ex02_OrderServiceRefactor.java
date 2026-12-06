package phase03.d01_srp;

import static java.util.Objects.requireNonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * SRP — Bài 2: Tách OrderService thành các collaborator gắn kết
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 1 (Single Responsibility Principle), câu 5–6.
 * Cần làm trước: Ex01_CohesionAndCoupling.
 * Cách làm: cài lần lượt các collaborator cho Q5 rồi làm Q6; chạy test trong
 * {@code Ex02_OrderServiceRefactorTest} bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q5 [CODE + TỰ TRẢ LỜI] Với {@code GodOrderService}, bạn sẽ tách trách nhiệm thế nào?
 *   Bắt đầu   : đọc {@code GodOrderService} bên dưới (cho sẵn, không sửa) rồi cài 4 class gắn kết:
 *               {@code OrderValidator}, {@code PriceCalculator}, {@code NotificationFormatter}, và
 *               {@code OrderWorkflow} (ghép 3 collaborator qua constructor, không tự tính lại).
 *   Code      :
 *               1) {@code OrderValidator.validate(OrderRequest)}: ném {@code IllegalArgumentException}
 *                  nếu {@code request} null, {@code customer} null/blank, {@code items} null/rỗng,
 *                  hoặc bất kỳ {@code LineItem} nào null, {@code sku} null/blank, {@code qty <= 0},
 *                  hoặc {@code unitCents < 0}.
 *               2) {@code PriceCalculator.totalCents(List<LineItem>)}: kiểm tra {@code items} khác
 *                  null/rỗng và từng item hợp lệ ({@code qty > 0}, {@code unitCents >= 0}); cộng dồn
 *                  bằng {@code Math.multiplyExact} và {@code Math.addExact} (tràn {@code long} ném
 *                  {@code ArithmeticException}).
 *               3) {@code NotificationFormatter.statusFor(OrderRequest)}: trả {@code "VIP"} nếu
 *                  {@code request.vip()} true, ngược lại {@code "STANDARD"} (ném
 *                  {@code IllegalArgumentException} nếu {@code request} null).
 *                  {@code NotificationFormatter.notificationsFor(OrderRequest)}: trả danh sách
 *                  {@code List<String>} theo đúng thứ tự {@code items}, mỗi phần tử có dạng
 *                  {@code "Đã đặt <sku>"} (ném {@code IllegalArgumentException} nếu {@code request}
 *                  hoặc {@code request.items()} null).
 *               4) {@code OrderWorkflow.placeOrder(OrderRequest)}: gọi {@code validator.validate},
 *                  {@code priceCalculator.totalCents}, {@code notificationFormatter.statusFor}, và
 *                  {@code notificationFormatter.notificationsFor}; trả về chuỗi đúng định dạng
 *                  {@code "<status>:<totalCents>|<msg1>,<msg2>,..."}.
 *   Kiểm chứng: chạy mọi test {@code q05_*}.
 *   Hoàn thành khi: mọi test q05 xanh + viết xong khối ANSWER Q5 nêu rõ 3 boundary đã tách và
 *               vì sao {@code OrderWorkflow} chỉ làm nhiệm vụ điều phối.
 * <p>
 * Q6 [DỰ ĐOÁN + TỰ TRẢ LỜI] Làm sao biết việc tách abstraction thực sự có ích?
 *   Bắt đầu   : giả sử yêu cầu nghiệp vụ thay đổi: cần đổi định dạng thông báo từ
 *               {@code "Đã đặt <sku>"} sang kênh khác bằng cách thay {@code NotificationFormatter}.
 *               Trong thiết kế {@code OrderWorkflow} ở Q5, có bao nhiêu collaborator trong 4 class
 *               ({@code OrderValidator}, {@code PriceCalculator}, {@code NotificationFormatter},
 *               {@code OrderWorkflow}) cần sửa code khi đổi cách format thông báo?
 *               Điền {@code Q6_COLLABORATORS_EDITED_ON_FORMAT_CHANGE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q06_formatChangeIsolation_prediction}.
 *   Hoàn thành khi: test q06 xanh + viết xong khối ANSWER Q6 giải thích việc tách chỉ có giá trị
 *               khi ứng với một thay đổi có thật và giúp cô lập phạm vi sửa + test.
 */
public class Ex02_OrderServiceRefactor {

    public record LineItem(String sku, long unitCents, int qty) {
    }

    public record OrderRequest(String customer, List<LineItem> items, boolean vip) {
    }

    /** Cho sẵn, không sửa: trộn validate, tính giá, phân loại VIP, format thông báo trong 1 chỗ. */
    static final class GodOrderService {

        String createOrder(OrderRequest request) {
            if (request == null || request.items() == null || request.items().isEmpty()) {
                throw new IllegalArgumentException("Đơn không có mặt hàng.");
            }
            long total = 0;
            for (LineItem item : request.items()) {
                total += item.unitCents() * item.qty();
            }
            String status = request.vip() ? "VIP" : "STANDARD";
            return status + ":" + total;
        }
    }

    /** Kiểm tra tính hợp lệ của dữ liệu đầu vào đơn hàng. */
    public static class OrderValidator {

        /**
         * @throws IllegalArgumentException nếu {@code request} null, {@code customer} null/blank,
         *                                  {@code items} null/rỗng, hoặc có item null / {@code sku}
         *                                  null/blank / {@code qty <= 0} / {@code unitCents < 0}
         */
        public void validate(OrderRequest request) {
            // SOLUTION-BEGIN throw Q5
            if (request == null) {
                throw new IllegalArgumentException("OrderRequest không được null.");
            }
            if (request.customer() == null || request.customer().isBlank()) {
                throw new IllegalArgumentException("Tên khách hàng không được rỗng.");
            }
            if (request.items() == null || request.items().isEmpty()) {
                throw new IllegalArgumentException("Đơn phải có ít nhất một mặt hàng.");
            }
            for (LineItem item : request.items()) {
                if (item == null || item.sku() == null || item.sku().isBlank()) {
                    throw new IllegalArgumentException("SKU mặt hàng không được rỗng.");
                }
                if (item.qty() <= 0) {
                    throw new IllegalArgumentException("Số lượng phải > 0: " + item.qty());
                }
                if (item.unitCents() < 0) {
                    throw new IllegalArgumentException("Đơn giá không được âm: " + item.unitCents());
                }
            }
            // SOLUTION-END
        }
    }

    /** Tính tổng tiền đơn hàng (an toàn tràn số {@code long}). */
    public static class PriceCalculator {

        /**
         * Tính tổng {@code unitCents * qty} cho tất cả mặt hàng.
         *
         * @throws IllegalArgumentException nếu {@code items} null/rỗng hoặc có item null /
         *                                  {@code qty <= 0} / {@code unitCents < 0}
         * @throws ArithmeticException      nếu phép nhân hoặc cộng vượt phạm vi {@code long}
         */
        public long totalCents(List<LineItem> items) {
            // SOLUTION-BEGIN throw Q5
            if (items == null || items.isEmpty()) {
                throw new IllegalArgumentException("Danh sách mặt hàng không được rỗng.");
            }
            long total = 0L;
            for (LineItem item : items) {
                if (item == null || item.qty() <= 0 || item.unitCents() < 0) {
                    throw new IllegalArgumentException("Mặt hàng không hợp lệ.");
                }
                long lineTotal = Math.multiplyExact(item.unitCents(), (long) item.qty());
                total = Math.addExact(total, lineTotal);
            }
            return total;
            // SOLUTION-END
        }
    }

    /** Định dạng trạng thái đơn và thông báo cho từng mặt hàng. */
    public static class NotificationFormatter {

        /** Trả {@code "VIP"} nếu {@code request.vip()} true, ngược lại {@code "STANDARD"}. */
        public String statusFor(OrderRequest request) {
            // SOLUTION-BEGIN throw Q5
            if (request == null) {
                throw new IllegalArgumentException("OrderRequest không được null.");
            }
            return request.vip() ? "VIP" : "STANDARD";
            // SOLUTION-END
        }

        /**
         * Sinh danh sách thông báo {@code "Đã đặt <sku>"} theo đúng thứ tự {@code request.items()}.
         *
         * @throws IllegalArgumentException nếu {@code request} hoặc {@code request.items()} null
         */
        public List<String> notificationsFor(OrderRequest request) {
            // SOLUTION-BEGIN throw Q5
            if (request == null || request.items() == null) {
                throw new IllegalArgumentException("OrderRequest và items không được null.");
            }
            List<String> messages = new ArrayList<>(request.items().size());
            for (LineItem item : request.items()) {
                messages.add("Đã đặt " + item.sku());
            }
            return List.copyOf(messages);
            // SOLUTION-END
        }
    }

    /** Điều phối luồng đặt hàng bằng cách ghép 3 collaborator chuyên biệt. */
    public static final class OrderWorkflow {

        private final OrderValidator validator;
        private final PriceCalculator priceCalculator;
        private final NotificationFormatter notificationFormatter;

        public OrderWorkflow() {
            this(new OrderValidator(), new PriceCalculator(), new NotificationFormatter());
        }

        public OrderWorkflow(
                OrderValidator validator,
                PriceCalculator priceCalculator,
                NotificationFormatter notificationFormatter) {
            this.validator = requireNonNull(validator, "validator");
            this.priceCalculator = requireNonNull(priceCalculator, "priceCalculator");
            this.notificationFormatter = requireNonNull(notificationFormatter, "notificationFormatter");
        }

        /**
         * Chạy tuần tự validate -> tính tổng tiền -> lấy trạng thái & thông báo.
         *
         * @return chuỗi {@code "<status>:<totalCents>|<msg1>,<msg2>,..."}
         */
        public String placeOrder(OrderRequest request) {
            // SOLUTION-BEGIN throw Q5
            validator.validate(request);
            long total = priceCalculator.totalCents(request.items());
            String status = notificationFormatter.statusFor(request);
            List<String> notifications = notificationFormatter.notificationsFor(request);
            return status + ":" + total + "|" + String.join(",", notifications);
            // SOLUTION-END
        }
    }

    // Q6 — Số collaborator trong {OrderValidator, PriceCalculator, NotificationFormatter, OrderWorkflow}
    // phải sửa khi đổi quy tắc định dạng thông báo.
    static final Integer Q6_COLLABORATORS_EDITED_ON_FORMAT_CHANGE = 1; // SOLUTION-VALUE
}

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Tách theo 3 lý do thay đổi khác nhau: OrderValidator giữ luật kiểm tra đầu vào, PriceCalculator giữ
 * công thức tính tiền, NotificationFormatter giữ định dạng trạng thái/thông báo. OrderWorkflow chỉ
 * đóng vai trò điều phối (orchestrator), không chứa lại logic chi tiết của 3 bước trên.
 * SOLUTION-END
 */

/* ANSWER Q6:
 * SOLUTION-BEGIN
 * Việc tách chỉ thực sự có ích khi tương ứng với một thay đổi đang tồn tại hoặc dễ xảy ra (ví dụ đổi
 * định dạng thông báo chỉ sửa đúng 1 class NotificationFormatter, 3 class còn lại và test của chúng
 * đứng yên). Nếu tách theo giả định mơ hồ "sau này có thể cần", ta chỉ thêm code mà không giảm blast radius.
 * SOLUTION-END
 */
