package phase03.d14_decorator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d14_decorator.Ex01_LoggingAndMetrics.PaymentService;
import phase03.d14_decorator.Ex02_ChainOrder.RecordedCorePayment;
import phase03.d14_decorator.Ex02_ChainOrder.TracingDecorator;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_ChainOrderTest {

    private static final String HINT_Q5 =
            "Decorator ngoài cùng chạy :before trước rồi mới gọi vào trong; khi quay ra chạy :after ngược lại.";

    @Test
    @DisplayName("Q3: TracingDecorator ghi before trước và luôn ghi after trong finally")
    void q03_tracingDecoratorRecordsBeforeAndAfterIncludingException() {
        List<String> trace = new ArrayList<>();
        PaymentService decorated = new TracingDecorator("auth", new RecordedCorePayment(trace), trace);

        assertEquals("paid:500", decorated.pay(500));
        assertThrows(IllegalArgumentException.class, () -> decorated.pay(0));

        assertEquals(
                List.of("auth:before", "core:500", "auth:after", "auth:before", "auth:after"),
                trace);
    }

    @Test
    @DisplayName("Q3: composeOuterToInner ghép đúng thứ tự ngoài -> trong và nhạy cảm khi đảo thứ tự")
    void q03_composeOuterToInnerPreservesExactOrder() {
        List<String> authFirstTrace = new ArrayList<>();
        PaymentService authOuter = Ex02_ChainOrder.composeOuterToInner(
                List.of("auth", "metrics"), new RecordedCorePayment(authFirstTrace), authFirstTrace);
        assertEquals("paid:1000", authOuter.pay(1_000));
        assertEquals(
                List.of("auth:before", "metrics:before", "core:1000", "metrics:after", "auth:after"),
                authFirstTrace);

        List<String> metricsFirstTrace = new ArrayList<>();
        PaymentService metricsOuter = Ex02_ChainOrder.composeOuterToInner(
                List.of("metrics", "auth"), new RecordedCorePayment(metricsFirstTrace), metricsFirstTrace);
        assertEquals("paid:1000", metricsOuter.pay(1_000));
        assertEquals(
                List.of("metrics:before", "auth:before", "core:1000", "auth:after", "metrics:after"),
                metricsFirstTrace);
    }

    @Test
    @DisplayName("Q5 dự đoán: chuỗi trace khi auth bọc ngoài metrics bọc ngoài core")
    void q05_prediction() {
        List<String> actualTrace = new ArrayList<>();
        PaymentService chain = Ex02_ChainOrder.composeOuterToInner(
                List.of("auth", "metrics"), new RecordedCorePayment(actualTrace), actualTrace);
        chain.pay(1_000);
        assertPrediction("Q5_EXPECTED_TRACE", actualTrace, Ex02_ChainOrder.Q5_EXPECTED_TRACE, HINT_Q5);
    }
}
