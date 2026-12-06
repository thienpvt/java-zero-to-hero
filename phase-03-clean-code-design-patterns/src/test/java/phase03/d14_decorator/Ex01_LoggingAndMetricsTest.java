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
import phase03.d14_decorator.Ex01_LoggingAndMetrics.Difference;
import phase03.d14_decorator.Ex01_LoggingAndMetrics.IoIdea;
import phase03.d14_decorator.Ex01_LoggingAndMetrics.LoggingPaymentService;
import phase03.d14_decorator.Ex01_LoggingAndMetrics.MetricsPaymentService;
import phase03.d14_decorator.Ex01_LoggingAndMetrics.PaymentService;
import phase03.d14_decorator.Ex01_LoggingAndMetrics.PlainPayment;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_LoggingAndMetricsTest {

    private static final String HINT_Q1 =
            "Mỗi core (2) kết hợp 4 tổ hợp {gốc, +Log, +Metrics, +Log+Metrics} tạo 2 x 4 = 8 subclass.";
    private static final String HINT_Q2 =
            "Decorator thêm hành vi quanh lời gọi; Proxy kiểm soát truy cập tới đối tượng đích.";
    private static final String HINT_Q4 =
            "BufferedInputStream nhận InputStream và chính nó cũng là InputStream.";

    @Test
    @DisplayName("Q1 dự đoán: số lượng subclass bùng nổ khi dùng kế thừa")
    void q01_prediction() {
        assertPrediction("Q1_SUBCLASS_COUNT_FOR_2_CORES_4_COMBOS", 8,
                Ex01_LoggingAndMetrics.Q1_SUBCLASS_COUNT_FOR_2_CORES_4_COMBOS, HINT_Q1);
    }

    @Test
    @DisplayName("Q1: Logging và Metrics ghi nhận đầy đủ cả trường hợp thành công")
    void q01_loggingAndMetricsRecordSuccessfulCalls() {
        List<String> logs = new ArrayList<>();
        MetricsPaymentService metrics = new MetricsPaymentService(new PlainPayment());
        PaymentService decorated = new LoggingPaymentService(metrics, logs);

        assertEquals("paid:4000", decorated.pay(4_000));
        assertEquals("paid:1500", decorated.pay(1_500));

        assertEquals(List.of("before:4000", "after:4000", "before:1500", "after:1500"), logs);
        assertEquals(2, metrics.totalCalls());
        assertEquals(2, metrics.successes());
        assertEquals(0, metrics.failures());
        assertEquals(5_500L, metrics.totalSuccessAmountCents());
    }

    @Test
    @DisplayName("Q1: khi delegate ném RuntimeException, Logging ghi error và Metrics đếm failure")
    void q01_loggingAndMetricsRecordFailureAndRethrow() {
        List<String> logs = new ArrayList<>();
        MetricsPaymentService metrics = new MetricsPaymentService(new PlainPayment());
        PaymentService decorated = new LoggingPaymentService(metrics, logs);

        assertEquals("paid:1000", decorated.pay(1_000));
        assertThrows(IllegalArgumentException.class, () -> decorated.pay(-50));

        assertEquals(List.of("before:1000", "after:1000", "before:-50", "error:-50"), logs);
        assertEquals(2, metrics.totalCalls());
        assertEquals(1, metrics.successes());
        assertEquals(1, metrics.failures());
        assertEquals(1_000L, metrics.totalSuccessAmountCents());
    }

    @Test
    @DisplayName("Q2 dự đoán: Decorator khác Proxy ở mục đích")
    void q02_prediction() {
        assertPrediction("Q2_DECORATOR_VS_PROXY",
                Difference.ADDS_BEHAVIOR_VS_CONTROLS_ACCESS,
                Ex01_LoggingAndMetrics.Q2_DECORATOR_VS_PROXY, HINT_Q2);
    }

    @Test
    @DisplayName("Q4 dự đoán: Java I/O dùng ý tưởng Decorator")
    void q04_prediction() {
        assertPrediction("Q4_JAVA_IO",
                IoIdea.WRAP_A_STREAM_WITH_ANOTHER_OF_THE_SAME_INTERFACE,
                Ex01_LoggingAndMetrics.Q4_JAVA_IO, HINT_Q4);
    }
}
