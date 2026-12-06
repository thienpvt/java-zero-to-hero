package phase03.d01_srp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d01_srp.Ex02_OrderServiceRefactor.LineItem;
import phase03.d01_srp.Ex02_OrderServiceRefactor.NotificationFormatter;
import phase03.d01_srp.Ex02_OrderServiceRefactor.OrderRequest;
import phase03.d01_srp.Ex02_OrderServiceRefactor.OrderValidator;
import phase03.d01_srp.Ex02_OrderServiceRefactor.OrderWorkflow;
import phase03.d01_srp.Ex02_OrderServiceRefactor.PriceCalculator;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_OrderServiceRefactorTest {

    private static final String HINT_Q6 =
            "Khi NotificationFormatter đã tách riêng, đổi format thông báo chỉ cần sửa đúng một collaborator.";

    private static final OrderRequest VIP_ORDER = new OrderRequest(
            "alice",
            List.of(new LineItem("book", 1_000, 3), new LineItem("pen", 500, 2)),
            true);

    @Test
    @DisplayName("Q5: OrderValidator chấp nhận đơn hợp lệ và chặn customer/qty/unitCents sai")
    void q05_orderValidator() {
        OrderValidator validator = new OrderValidator();
        validator.validate(VIP_ORDER);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(null));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new OrderRequest(" ", VIP_ORDER.items(), false)));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new OrderRequest("bob", List.of(), false)));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new OrderRequest("bob",
                        List.of(new LineItem("book", 100, 0)), false)));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(new OrderRequest("bob",
                        List.of(new LineItem("book", -1, 1)), false)));
    }

    @Test
    @DisplayName("Q5: PriceCalculator tính đúng tổng tiền và phát hiện tràn long")
    void q05_priceCalculator() {
        PriceCalculator calculator = new PriceCalculator();
        assertEquals(4_000L, calculator.totalCents(VIP_ORDER.items()));
        assertThrows(ArithmeticException.class,
                () -> calculator.totalCents(List.of(new LineItem("lux", Long.MAX_VALUE, 2))));
        assertThrows(IllegalArgumentException.class, () -> calculator.totalCents(List.of()));
    }

    @Test
    @DisplayName("Q5: NotificationFormatter định dạng trạng thái và thông báo theo thứ tự")
    void q05_notificationFormatter() {
        NotificationFormatter formatter = new NotificationFormatter();
        assertEquals("VIP", formatter.statusFor(VIP_ORDER));
        assertEquals("STANDARD", formatter.statusFor(new OrderRequest("bob", VIP_ORDER.items(), false)));
        assertEquals(List.of("Đã đặt book", "Đã đặt pen"), formatter.notificationsFor(VIP_ORDER));
    }

    @Test
    @DisplayName("Q5: OrderWorkflow ghép các collaborator cho đầu ra đúng định dạng")
    void q05_orderWorkflow() {
        OrderWorkflow workflow = new OrderWorkflow(
                new OrderValidator(), new PriceCalculator(), new NotificationFormatter());
        assertEquals("VIP:4000|Đã đặt book,Đã đặt pen", workflow.placeOrder(VIP_ORDER));
        assertThrows(IllegalArgumentException.class,
                () -> workflow.placeOrder(new OrderRequest("bob", List.of(), false)));
    }

    @Test
    @DisplayName("Q6 dự đoán: đổi format thông báo chỉ ảnh hưởng 1 collaborator")
    void q06_formatChangeIsolation_prediction() {
        NotificationFormatter customFormatter = new NotificationFormatter() {
            @Override
            public List<String> notificationsFor(OrderRequest request) {
                return request.items().stream().map(i -> "SMS:" + i.sku()).toList();
            }
        };
        OrderWorkflow workflow = new OrderWorkflow(
                new OrderValidator(), new PriceCalculator(), customFormatter);
        assertEquals("VIP:4000|SMS:book,SMS:pen", workflow.placeOrder(VIP_ORDER));
        assertPrediction("Q6_COLLABORATORS_EDITED_ON_FORMAT_CHANGE", 1,
                Ex02_OrderServiceRefactor.Q6_COLLABORATORS_EDITED_ON_FORMAT_CHANGE, HINT_Q6);
    }
}
