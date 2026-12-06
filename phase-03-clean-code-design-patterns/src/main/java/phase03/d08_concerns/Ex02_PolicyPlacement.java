package phase03.d08_concerns;

import java.util.List;

/**
 * Separation of Concerns — Bài 2: đặt business policy đúng chỗ và tránh over-layering
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 8 (Separation of Concerns), câu 2, 4, 6.
 * Cần làm trước: Ex01_ControllerResponsibility.
 * Cách làm: chạy test trong Ex02_PolicyPlacementTest bằng nút ▶ cạnh tên test (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Validation business rule nên nằm ở đâu?
 *   Bắt đầu   : điền hằng số {@code Q2_VALIDATION_LOCATION} bằng một giá trị của {@code Location}
 *               (thay {@code null}). Sau đó cài đặt {@code OrderDomainPolicy.validateOrder}
 *               kiểm tra bất biến domain độc lập hoàn toàn với HTTP và DB.
 *   Kiểm chứng: chạy các test {@code q02_*}.
 *   Code      : {@code OrderDomainPolicy.validateOrder(List<LineItem> items, long discountCents)}
 *               tính và trả về {@code subtotal - discountCents} (đơn vị cent). Ném
 *               {@code IllegalArgumentException} nếu bất kỳ bất biến nào vi phạm:
 *               <ul>
 *                 <li>{@code items == null || items.isEmpty()}</li>
 *                 <li>có phần tử {@code item == null}, hoặc {@code item.sku() == null || item.sku().isBlank()}</li>
 *                 <li>{@code item.qty() <= 0} hoặc {@code item.unitCents() < 0}</li>
 *                 <li>{@code discountCents < 0} hoặc {@code discountCents > subtotal}</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q02_*} xanh và viết xong khối {@code ANSWER Q2}.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Entity có nên phụ thuộc HTTP request không?
 *   Bắt đầu   : điền hằng số {@code Q4_ENTITY_DEPENDS_ON_REQUEST} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test {@code q04_prediction} xanh và viết xong khối {@code ANSWER Q4}.
 * <p>
 * Q6 [DỰ ĐOÁN + TỰ TRẢ LỜI] Có thể phân layer quá mức không?
 *   Bắt đầu   : điền hằng số {@code Q6_OVER_LAYERING_POSSIBLE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q06_prediction}.
 *   Hoàn thành khi: test {@code q06_prediction} xanh và {@code ANSWER Q6} nêu rõ dấu hiệu
 *               layer thừa (chỉ pass-through không thêm giá trị).
 */
public class Ex02_PolicyPlacement {

    /** Nơi đặt validation business rule. */
    public enum Location {
        CONTROLLER,
        DOMAIN,
        DATABASE
    }

    /** Một dòng hàng trong đơn. */
    public record LineItem(String sku, int qty, long unitCents) {
    }

    /**
     * Chính sách nghiệp vụ thuần cho đơn hàng, không phụ thuộc HTTP hay database.
     *
     * <p>Hợp đồng {@code validateOrder(items, discountCents)}:
     * <ul>
     *   <li>Trả về tổng tiền phải trả ({@code subtotal - discountCents}) khi hợp lệ.</li>
     *   <li>Ném {@code IllegalArgumentException} nếu {@code items == null || items.isEmpty()},
     *       có dòng {@code null} hoặc {@code sku} rỗng, {@code qty <= 0}, {@code unitCents < 0},
     *       {@code discountCents < 0}, hoặc {@code discountCents > subtotal}.</li>
     * </ul>
     */
    public static final class OrderDomainPolicy {

        private OrderDomainPolicy() {
        }

        public static long validateOrder(List<LineItem> items, long discountCents) {
            // SOLUTION-BEGIN throw Q2
            if (items == null || items.isEmpty()) {
                throw new IllegalArgumentException("Đơn hàng phải có ít nhất một mặt hàng.");
            }
            long subtotal = 0;
            for (LineItem item : items) {
                if (item == null || item.sku() == null || item.sku().isBlank()) {
                    throw new IllegalArgumentException("Mặt hàng và SKU không được rỗng.");
                }
                if (item.qty() <= 0) {
                    throw new IllegalArgumentException("Số lượng phải dương: " + item.sku());
                }
                if (item.unitCents() < 0) {
                    throw new IllegalArgumentException("Đơn giá không được âm: " + item.sku());
                }
                subtotal += item.unitCents() * item.qty();
            }
            if (discountCents < 0 || discountCents > subtotal) {
                throw new IllegalArgumentException("Giảm giá phải nằm trong [0, subtotal].");
            }
            return subtotal - discountCents;
            // SOLUTION-END
        }
    }

    // Q2 — validation business rule nên đặt ở đâu.
    static final Location Q2_VALIDATION_LOCATION = Location.DOMAIN; // SOLUTION-VALUE

    // Q4 — entity có nên phụ thuộc HTTP request.
    static final Boolean Q4_ENTITY_DEPENDS_ON_REQUEST = false; // SOLUTION-VALUE

    // Q6 — có thể phân layer quá mức không.
    static final Boolean Q6_OVER_LAYERING_POSSIBLE = true; // SOLUTION-VALUE
}

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Business rule validation phải nằm ở domain/application (như OrderDomainPolicy), không phụ thuộc
 * HTTP hay database. Nhờ vậy quy tắc được tái sử dụng nhất quán dù đầu vào đến từ REST API,
 * message queue hay batch job, và test được trực tiếp không cần dựng web container.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Không. Nếu entity phụ thuộc HTTP request (ví dụ HttpServletRequest hay controller DTO),
 * domain model sẽ bị trói vào web framework: mọi batch job, consumer hoặc unit test đều
 * phải giả lập ngữ cảnh HTTP chỉ để tạo entity.
 * SOLUTION-END
 */

/* ANSWER Q6:
 * SOLUTION-BEGIN
 * Có. Phân layer quá mức xảy ra khi tạo thêm tầng trung gian chỉ chuyển tiếp lời gọi 1-1
 * (pass-through) và copy lại cùng dữ liệu mà không dịch mô hình, không kiểm soát invariant
 * hay cô lập hệ thống ngoài nào. Lớp thừa làm tăng boilerplate và độ khó lần vết code.
 * SOLUTION-END
 */
