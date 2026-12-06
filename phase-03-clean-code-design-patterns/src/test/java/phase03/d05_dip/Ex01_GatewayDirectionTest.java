package phase03.d05_dip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d05_dip.Ex01_GatewayDirection.CheckoutService;
import phase03.d05_dip.Ex01_GatewayDirection.PaymentChargeResult;
import phase03.d05_dip.Ex01_GatewayDirection.PaymentGateway;
import phase03.d05_dip.Ex01_GatewayDirection.Receipt;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_GatewayDirectionTest {

    private static final String HINT_Q1 =
            "DiWithoutDipService nhận StripeClient qua constructor (có DI) nhưng vẫn phụ thuộc thẳng class cụ thể (vi phạm DIP).";
    private static final String HINT_Q3 =
            "SimpleLineTotalHelper là logic thuần nội bộ không I/O và không có biến thể; tạo interface chỉ thêm indirection thừa.";

    @Test
    @DisplayName("Q1 dự đoán: dùng DI với concrete low-level StripeClient vẫn chưa thoả DIP")
    void q01_diVsDip_prediction() {
        assertPrediction("Q1_DI_WITH_CONCRETE_STRIPE_SATISFIES_DIP", false,
                Ex01_GatewayDirection.Q1_DI_WITH_CONCRETE_STRIPE_SATISFIES_DIP, HINT_Q1);
    }

    @Test
    @DisplayName("Q2: CheckoutService dịch kết quả PaymentGateway sang Receipt PAID/DECLINED và validate input")
    void q02_checkoutServiceSuccessAndDecline() {
        PaymentGateway approving = (orderId, cents) ->
                new PaymentChargeResult(true, "tx-" + orderId, null);
        CheckoutService paidService = new CheckoutService(approving);
        assertEquals(new Receipt("o-1", 5_000, "PAID", "tx-o-1"),
                paidService.checkout("o-1", 5_000));

        PaymentGateway declining = (orderId, cents) ->
                new PaymentChargeResult(false, null, "INSUFFICIENT_FUNDS");
        CheckoutService declinedService = new CheckoutService(declining);
        assertEquals(new Receipt("o-2", 5_000, "DECLINED", "INSUFFICIENT_FUNDS"),
                declinedService.checkout("o-2", 5_000));

        assertThrows(IllegalArgumentException.class, () -> new CheckoutService(null));
        assertThrows(IllegalArgumentException.class, () -> paidService.checkout(" ", 100));
        assertThrows(IllegalArgumentException.class, () -> paidService.checkout("o-3", 0));

        CheckoutService brokenNullService = new CheckoutService((orderId, cents) -> null);
        assertThrows(IllegalStateException.class, () -> brokenNullService.checkout("o-4", 100));
    }

    @Test
    @DisplayName("Q3 dự đoán: không cần tạo interface cho helper tính thuần nội bộ")
    void q03_noNeedInterfaceForEveryClass_prediction() {
        assertEquals(6_000L, new Ex01_GatewayDirection.SimpleLineTotalHelper().lineTotalCents(2_000, 3));
        assertPrediction("Q3_PURE_INTERNAL_MATH_NEEDS_INTERFACE", false,
                Ex01_GatewayDirection.Q3_PURE_INTERNAL_MATH_NEEDS_INTERFACE, HINT_Q3);
    }
}
