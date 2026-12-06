package phase09.d15_api_ownership;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d15_api_ownership.Ex01_ApiOwnership.ApiResult;
import phase09.d15_api_ownership.Ex01_ApiOwnership.CreateOrderCommand;
import phase09.d15_api_ownership.Ex01_ApiOwnership.OrderBoundarySimulator;
import phase09.d15_api_ownership.Ex01_ApiOwnership.OrderReceipt;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ApiOwnershipTest {

    private static final String HINT_Q1 =
            "Dùng lại idempotency key với payload khác là xung đột hợp đồng (HTTP Conflict), không phải 200 OK.";
    private static final String HINT_Q4 =
            "Server phải khóa quyền đọc record theo principal sở hữu, bất kể client gửi đúng orderId.";

    @Test
    @DisplayName("Q1 dự đoán: trùng idempotency key nhưng khác payload trả 409 Conflict")
    void q01_sameKeyDifferentPayload_prediction() {
        OrderBoundarySimulator sim = new OrderBoundarySimulator();
        sim.seedProduct(1L, 50_000L, 10);
        sim.createOrder(new CreateOrderCommand("alice", "k-1", 1L, 2, 1L));
        ApiResult<OrderReceipt> mismatch =
                sim.createOrder(new CreateOrderCommand("alice", "k-1", 1L, 3, 1L));
        assertEquals("IDEMPOTENCY_PAYLOAD_MISMATCH", mismatch.errorCode());
        assertPrediction("Q1_SAME_KEY_DIFFERENT_PAYLOAD_HTTP_STATUS", mismatch.httpStatus(),
                Ex01_ApiOwnership.Q1_SAME_KEY_DIFFERENT_PAYLOAD_HTTP_STATUS, HINT_Q1);
    }

    @Test
    @DisplayName("Q4 dự đoán: non-owner đọc order của người khác bị từ chối với 404")
    void q04_nonOwnerOrderAccess_prediction() {
        OrderBoundarySimulator sim = new OrderBoundarySimulator();
        sim.seedProduct(1L, 50_000L, 10);
        ApiResult<OrderReceipt> created =
                sim.createOrder(new CreateOrderCommand("alice", "k-1", 1L, 1, 50_000L));
        assertNotNull(created.body());
        ApiResult<OrderReceipt> bobRead = sim.getOrder("bob", created.body().orderId());
        assertEquals(404, bobRead.httpStatus());
        assertEquals("ORDER_NOT_FOUND", bobRead.errorCode());
        assertPrediction("Q4_NON_OWNER_ORDER_ACCESS_ALLOWED", bobRead.httpStatus() == 200,
                Ex01_ApiOwnership.Q4_NON_OWNER_ORDER_ACCESS_ALLOWED, HINT_Q4);
    }

    @Test
    @DisplayName("B1 code: replay đúng idempotency key trả 201 cũ không trừ stock lần hai và scope theo principal")
    void b01_idempotentReplayAndPrincipalScoping() {
        OrderBoundarySimulator sim = new OrderBoundarySimulator();
        sim.seedProduct(1L, 25_000L, 5);

        ApiResult<OrderReceipt> first =
                sim.createOrder(new CreateOrderCommand("alice", "idem-1", 1L, 2, 1L));
        ApiResult<OrderReceipt> replay =
                sim.createOrder(new CreateOrderCommand("alice", "idem-1", 1L, 2, 999L));
        assertEquals(201, first.httpStatus());
        assertEquals(201, replay.httpStatus());
        assertEquals(first.body().orderId(), replay.body().orderId());
        // Giá lấy từ catalog server (25_000), bỏ qua giá client gửi lên.
        assertEquals(25_000L, first.body().unitPriceCents());
        assertEquals(50_000L, first.body().totalCents());
        assertEquals(3, sim.remainingStock(1L));

        // Principal khác dùng cùng idempotencyKey không đụng scope của alice.
        ApiResult<OrderReceipt> bobOrder =
                sim.createOrder(new CreateOrderCommand("bob", "idem-1", 1L, 2, 25_000L));
        assertEquals(201, bobOrder.httpStatus());
        assertEquals(1, sim.remainingStock(1L));

        assertEquals(200, sim.getOrder("alice", first.body().orderId()).httpStatus());
    }

    @Test
    @DisplayName("B1 code: từ chối hết tồn kho, validation lỗi và input null")
    void b01_stockAndValidationBoundaries() {
        OrderBoundarySimulator sim = new OrderBoundarySimulator();
        sim.seedProduct(1L, 10_000L, 1);

        ApiResult<OrderReceipt> overStock =
                sim.createOrder(new CreateOrderCommand("alice", "k-over", 1L, 2, 10_000L));
        assertEquals(409, overStock.httpStatus());
        assertEquals("INSUFFICIENT_STOCK", overStock.errorCode());
        assertEquals(1, sim.remainingStock(1L));

        ApiResult<OrderReceipt> missingProduct =
                sim.createOrder(new CreateOrderCommand("alice", "k-miss", 99L, 1, 10_000L));
        assertEquals(404, missingProduct.httpStatus());
        assertEquals("PRODUCT_NOT_FOUND", missingProduct.errorCode());

        ApiResult<OrderReceipt> invalid =
                sim.createOrder(new CreateOrderCommand("alice", " ", 1L, 0, 10_000L));
        assertEquals(400, invalid.httpStatus());
        assertEquals("VALIDATION_ERROR", invalid.errorCode());
        assertNull(invalid.body());

        assertThrows(NullPointerException.class, () -> sim.createOrder(null));
        assertThrows(IllegalArgumentException.class, () -> sim.seedProduct(0L, 100L, 1));
    }
}
