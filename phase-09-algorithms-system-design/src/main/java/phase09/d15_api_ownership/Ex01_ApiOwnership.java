package phase09.d15_api_ownership;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * API, data ownership và invariant.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 15 (API, data ownership và invariant), câu 1–5.
 * Cần làm trước: xác định use case, boundary API và dữ liệu cần bảo vệ.
 * Cách làm: trả lời Q1–Q5, điền các hằng số dự đoán Q1/Q4 và cài {@link OrderBoundarySimulator} cho B1;
 * chạy {@code Ex01_ApiOwnershipTest}.
 * <p>
 * Lưu ý: {@code OrderBoundarySimulator} mô phỏng tất định (in-memory) boundary API/ownership/idempotency,
 * không thay thế database transaction thật qua nhiều instance.
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Idempotency cần thiết ở endpoint nào và vì sao?
 *   Bắt đầu: xét retry gửi cùng {@code (principalId, idempotencyKey)} nhưng thay đổi payload (productId/quantity);
 *            điền HTTP status trả về vào {@code Q1_SAME_KEY_DIFFERENT_PAYLOAD_HTTP_STATUS} (thay {@code null}).
 *   Tra cứu: key, phạm vi lưu, thời hạn và response khi duplicate.
 *   Hoàn thành khi: test Q1 xanh và ANSWER Q1 nêu endpoint có side effect và giới hạn của idempotency.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Ai chịu trách nhiệm giữ invariant của order và inventory?
 *   Bắt đầu: ghi invariant cụ thể, không chỉ kiểm tra UI.
 *   Tra cứu: data owner, transaction boundary và concurrent requests.
 *   Hoàn thành khi: ANSWER Q2 chỉ ra nơi kiểm tra/ghi nguyên tử và cách bảo vệ giữa instance.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Khi nào API DTO nên độc lập persistence entity?
 *   Bắt đầu: so sánh client contract với schema lưu trữ.
 *   Tra cứu: validation, versioning và thay đổi schema.
 *   Hoàn thành khi: ANSWER Q3 nêu lợi ích và chi phí mapping khi hai mô hình tách nhau.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Authorization nên kiểm tra quyền truy cập record thế nào?
 *   Bắt đầu: khi user B gửi {@code orderId} của user A lên {@code getOrder}, hệ thống có cho phép không?
 *            Điền {@code Q4_NON_OWNER_ORDER_ACCESS_ALLOWED} (thay {@code null}).
 *   Tra cứu: ownership/tenant scope và truy vấn có giới hạn quyền.
 *   Hoàn thành khi: test Q4 xanh và ANSWER Q4 giải thích server kiểm tra quyền trên record, không tin ID/client UI.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Error response nào cần ổn định cho client?
 *   Bắt đầu: lập lỗi validation, auth, conflict và dependency.
 *   Tra cứu: status, machine-readable code và dữ liệu không được lộ.
 *   Hoàn thành khi: ANSWER Q5 nêu contract ổn định, không phụ thuộc exception nội bộ.
 * <p>
 * B1 [CODE]: cài {@link OrderBoundarySimulator}:
 *   <ul>
 *     <li>{@code seedProduct(long productId, long unitPriceCents, int stock)}: lưu sản phẩm ({@code unitPriceCents > 0}, {@code stock >= 0}).</li>
 *     <li>{@code createOrder(CreateOrderCommand)}: từ chối {@code null} ({@code NullPointerException});
 *         {@code principalId}/{@code idempotencyKey} blank hoặc {@code quantity <= 0} trả {@code 400 VALIDATION_ERROR}.</li>
 *     <li>Idempotency key gắn phạm vi {@code (principalId, idempotencyKey)}:
 *         trùng key + trùng {@code (productId, quantity)} trả lại response {@code 201} cũ và KHÔNG trừ stock lần hai;
 *         trùng key + khác payload trả {@code 409 IDEMPOTENCY_PAYLOAD_MISMATCH}.</li>
 *     <li>Chưa có key: sản phẩm không tồn tại trả {@code 404 PRODUCT_NOT_FOUND};
 *         {@code stock < quantity} trả {@code 409 INSUFFICIENT_STOCK};
 *         hợp lệ thì trừ stock, snapshot {@code unitPriceCents} của server (bỏ qua {@code clientSuppliedPriceCents}),
 *         lưu {@code OrderReceipt} thuộc {@code principalId}, cache response {@code 201} và trả {@code 201}.</li>
 *     <li>{@code getOrder(callerPrincipalId, orderId)}: từ chối blank ({@code 400 VALIDATION_ERROR});
 *         không tồn tại hoặc không thuộc {@code callerPrincipalId} trả {@code 404 ORDER_NOT_FOUND} (chống ID enumeration).</li>
 *   </ul>
 */
class Ex01_ApiOwnership {

    static final Integer Q1_SAME_KEY_DIFFERENT_PAYLOAD_HTTP_STATUS = null;
    static final Boolean Q4_NON_OWNER_ORDER_ACCESS_ALLOWED = null;

    record CreateOrderCommand(
            String principalId,
            String idempotencyKey,
            long productId,
            int quantity,
            long clientSuppliedPriceCents) {
    }

    record ApiResult<T>(int httpStatus, String errorCode, T body) {
    }

    record OrderReceipt(
            String orderId,
            String ownerPrincipalId,
            long productId,
            int quantity,
            long unitPriceCents,
            long totalCents) {
    }

    static final class OrderBoundarySimulator {

        private static final class ProductState {
            final long unitPriceCents;
            int stock;

            ProductState(long unitPriceCents, int stock) {
                this.unitPriceCents = unitPriceCents;
                this.stock = stock;
            }
        }

        private record IdempotencyScope(String principalId, String idempotencyKey) {
        }

        private record CachedIdempotency(long productId, int quantity, ApiResult<OrderReceipt> response) {
        }

        private final Map<Long, ProductState> catalog = new HashMap<>();
        private final Map<String, OrderReceipt> orders = new HashMap<>();
        private final Map<IdempotencyScope, CachedIdempotency> idempotencyStore = new HashMap<>();
        private long orderSeq = 0;

        void seedProduct(long productId, long unitPriceCents, int stock) {
            throw new UnsupportedOperationException("TODO B1");
        }

        int remainingStock(long productId) {
            throw new UnsupportedOperationException("TODO B1");
        }

        ApiResult<OrderReceipt> createOrder(CreateOrderCommand cmd) {
            throw new UnsupportedOperationException("TODO B1");
        }

        ApiResult<OrderReceipt> getOrder(String callerPrincipalId, String orderId) {
            throw new UnsupportedOperationException("TODO B1");
        }

        private static boolean isBlank(String value) {
            return value == null || value.isBlank();
        }
    }

    static String orderFlowTemplate() {
        return "Request and validation:\nAuthorization:\nData owner:\nDTO/entity boundary:\n"
                + "Transaction boundary:\nOrder/inventory invariant:\nIdempotency key and duplicate request:\n"
                + "Stable error contract:\n";
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
