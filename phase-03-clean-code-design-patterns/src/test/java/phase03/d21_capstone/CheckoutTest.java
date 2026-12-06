package phase03.d21_capstone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d21_capstone.OrderApplicationService.CheckoutResult;
import phase03.d21_capstone.OrderApplicationService.LineItem;
import phase03.d21_capstone.OrderApplicationService.Order;
import phase03.d21_capstone.OrderApplicationService.OrderRequest;
import phase03.d21_capstone.OrderApplicationService.OrderStatus;
import phase03.d21_capstone.OrderApplicationService.PaymentResult;

@TestMethodOrder(MethodOrderer.MethodName.class)
class CheckoutTest {

    private static final String HINT_B6 =
            "Khi idempotencyKey đã CONFIRMED, retry trả lại CheckoutResult cũ mà không gọi PaymentGateway lần hai.";

    private static final OrderRequest REQUEST = new OrderRequest(
            "alice",
            List.of(new LineItem("book", 1_000, 3), new LineItem("pen", 500, 2)),
            false,
            "idem-1");

    private static final class FakeSystems {
        final Map<String, Order> saved = new HashMap<>();
        final List<Long> charges = new ArrayList<>();
        final List<String> events = new ArrayList<>();
        boolean decline;
        boolean failSave;
        boolean failSaveAfterCommit;
        boolean failPublish;
        boolean failPublishAfterDelivery;

        OrderApplicationService service() {
            return new OrderApplicationService(
                    request -> request.items().stream().mapToLong(LineItem::totalCents).sum()
                            * (request.vip() ? 9 : 10) / 10,
                    cents -> {
                        charges.add(cents);
                        return new PaymentResult(!decline, "ref-" + cents);
                    },
                    order -> {
                        if (failSave) {
                            throw new IllegalStateException("save failed");
                        }
                        saved.put(order.id(), order);
                        if (failSaveAfterCommit) {
                            throw new IllegalStateException("save response lost");
                        }
                    },
                    order -> {
                        if (failPublish) {
                            throw new IllegalStateException("publish failed");
                        }
                        events.add(order.id());
                        if (failPublishAfterDelivery) {
                            throw new IllegalStateException("publish response lost");
                        }
                    });
        }
    }

    @Test
    @DisplayName("B2: đơn chuẩn giữ nguyên tổng tiền, gán o-1 và gọi đúng các boundary")
    void b02_standardOrderPreservesTotalAndEffects() {
        FakeSystems fake = new FakeSystems();
        CheckoutResult result = fake.service().checkout(REQUEST);
        assertEquals("o-1", result.orderId());
        assertEquals(OrderStatus.CONFIRMED, result.status());
        assertEquals("ref-4000", result.paymentReference());
        assertEquals(4_000, result.totalCents());
        assertEquals(List.of(4_000L), fake.charges);
        assertEquals(4_000, fake.saved.get("o-1").totalCents());
        assertEquals(List.of("o-1"), fake.events);
    }

    @Test
    @DisplayName("B2: đơn VIP giữ đúng mức giảm 10%")
    void b02_vipOrderPreservesDiscount() {
        FakeSystems fake = new FakeSystems();
        CheckoutResult result = fake.service().checkout(
                new OrderRequest("alice", REQUEST.items(), true, "idem-vip"));
        assertEquals(OrderStatus.CONFIRMED, result.status());
        assertEquals(3_600, result.totalCents());
    }

    @Test
    @DisplayName("B2: đơn > 100_000 cent bị từ chối tự động trước khi gọi PaymentGateway")
    void b02_largeOrderPreservesAutomaticDecline() {
        FakeSystems fake = new FakeSystems();
        CheckoutResult result = fake.service().checkout(
                new OrderRequest("bob", List.of(new LineItem("tv", 100_000, 2)), false, "idem-big"));
        assertEquals("o-1", result.orderId());
        assertEquals(OrderStatus.PAYMENT_DECLINED, result.status());
        assertEquals("", result.paymentReference());
        assertEquals(200_000, result.totalCents());
        assertTrue(fake.charges.isEmpty());
        assertTrue(fake.saved.isEmpty());
        assertTrue(fake.events.isEmpty());
    }

    @Test
    @DisplayName("B2: đầu vào không hợp lệ bị chặn trước mọi side effect ngoài")
    void b02_invalidInputRejectedBeforeExternalEffects() {
        FakeSystems fake = new FakeSystems();
        OrderApplicationService service = fake.service();
        assertThrows(IllegalArgumentException.class, () -> service.checkout(null));
        assertThrows(IllegalArgumentException.class, () -> new OrderRequest(" ", REQUEST.items(), false, "idem-x"));
        assertThrows(IllegalArgumentException.class, () -> new OrderRequest("alice", List.of(), false, "idem-x"));
        assertThrows(IllegalArgumentException.class, () -> new OrderRequest("alice", REQUEST.items(), false, " "));
        assertThrows(IllegalArgumentException.class, () -> new LineItem("book", -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new LineItem("book", 100, 0));
        assertTrue(fake.charges.isEmpty());
        assertTrue(fake.saved.isEmpty());
        assertTrue(fake.events.isEmpty());
    }

    @Test
    @DisplayName("B3: PaymentGateway từ chối -> PAYMENT_DECLINED, không lưu đơn và không phát event")
    void b03_declinedPaymentDoesNotPersistOrPublish() {
        FakeSystems fake = new FakeSystems();
        fake.decline = true;
        CheckoutResult result = fake.service().checkout(REQUEST);
        assertEquals(OrderStatus.PAYMENT_DECLINED, result.status());
        assertEquals("ref-4000", result.paymentReference());
        assertTrue(fake.saved.isEmpty());
        assertTrue(fake.events.isEmpty());
    }

    @Test
    @DisplayName("B4: charge thành công nhưng save lỗi -> SAVE_OUTCOME_UNKNOWN, giữ nguyên paymentReference")
    void b04_chargeThenSaveFailureKeepsExternalChargeVisible() {
        FakeSystems fake = new FakeSystems();
        fake.failSave = true;
        CheckoutResult result = fake.service().checkout(REQUEST);
        assertEquals(OrderStatus.SAVE_OUTCOME_UNKNOWN, result.status());
        assertEquals("ref-4000", result.paymentReference());
        assertEquals(List.of(4_000L), fake.charges);
        assertTrue(fake.saved.isEmpty());
        assertTrue(fake.events.isEmpty());
    }

    @Test
    @DisplayName("B4: save đã commit nhưng mất response -> SAVE_OUTCOME_UNKNOWN, không khẳng định đơn chưa tồn tại")
    void b04_saveResponseLostDoesNotClaimOrderAbsent() {
        FakeSystems fake = new FakeSystems();
        fake.failSaveAfterCommit = true;
        CheckoutResult result = fake.service().checkout(REQUEST);
        assertEquals(OrderStatus.SAVE_OUTCOME_UNKNOWN, result.status());
        assertEquals("ref-4000", result.paymentReference());
        assertEquals(4_000, fake.saved.get("o-1").totalCents());
        assertEquals(List.of(4_000L), fake.charges);
    }

    @Test
    @DisplayName("B5: publish lỗi sau khi lưu -> PUBLISH_OUTCOME_UNKNOWN, giữ nguyên đơn đã lưu")
    void b05_publishFailureKeepsCommittedOrder() {
        FakeSystems fake = new FakeSystems();
        fake.failPublish = true;
        CheckoutResult result = fake.service().checkout(REQUEST);
        assertEquals(OrderStatus.PUBLISH_OUTCOME_UNKNOWN, result.status());
        assertEquals(4_000, fake.saved.get("o-1").totalCents());
        assertTrue(fake.events.isEmpty());
    }

    @Test
    @DisplayName("B5: publish đã gửi nhưng mất response -> PUBLISH_OUTCOME_UNKNOWN, giữ đơn và event")
    void b05_publishResponseLostDoesNotClaimEventAbsent() {
        FakeSystems fake = new FakeSystems();
        fake.failPublishAfterDelivery = true;
        CheckoutResult result = fake.service().checkout(REQUEST);
        assertEquals(OrderStatus.PUBLISH_OUTCOME_UNKNOWN, result.status());
        assertEquals(List.of("o-1"), fake.events);
        assertEquals(4_000, fake.saved.get("o-1").totalCents());
    }

    @Test
    @DisplayName("B6 dự đoán: retry với cùng idempotencyKey sau CONFIRMED không charge lần hai")
    void b06_prediction() {
        assertPrediction("B6_CONFIRMED_RETRY_SKIPS_SECOND_CHARGE", true,
                OrderApplicationService.B6_CONFIRMED_RETRY_SKIPS_SECOND_CHARGE, HINT_B6);
    }

    @Test
    @DisplayName("B6: gọi lại checkout với cùng idempotencyKey trả kết quả CONFIRMED cũ, không charge lại")
    void b06_idempotentRetryReturnsCachedConfirmedWithoutSecondCharge() {
        FakeSystems fake = new FakeSystems();
        OrderApplicationService service = fake.service();

        CheckoutResult first = service.checkout(REQUEST);
        CheckoutResult retry = service.checkout(REQUEST);

        assertEquals(OrderStatus.CONFIRMED, first.status());
        assertEquals(first, retry);
        assertEquals(1, fake.charges.size(), "Retry trùng idempotencyKey không được charge PaymentGateway lần hai.");
        assertEquals(1, fake.saved.size());
        assertEquals(1, fake.events.size());
    }
}
