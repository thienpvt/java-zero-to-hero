package phase07.d04_messaging_delivery_dlq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase07.support.Predictions.assertPrediction;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.BrokerMessage;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.DeliveryPattern;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.FailureCategory;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.NonRetryableMessageException;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.PoisonPillImpact;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.RetryAndDlqRouter;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.RouteOutcome;
import phase07.d04_messaging_delivery_dlq.Ex01_RetryTopicAndDlqRouter.TransientProcessingException;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_RetryTopicAndDlqRouterTest {

    @Test
    @DisplayName("Q1 dự đoán: thực tế thay cho ảo tưởng end-to-end exactly-once")
    void q01_prediction() {
        assertPrediction(
                "Q1_PRACTICAL_DELIVERY_PATTERN",
                DeliveryPattern.AT_LEAST_ONCE_PLUS_IDEMPOTENT_CONSUMER,
                Ex01_RetryTopicAndDlqRouter.Q1_PRACTICAL_DELIVERY_PATTERN,
                "Kết hợp at-least-once từ broker với idempotent consumer tại DB/dịch vụ đích.");
    }

    @Test
    @DisplayName("Q2 dự đoán: tác động của poison-pill message khi retry trên main topic")
    void q02_prediction() {
        assertPrediction(
                "Q2_POISON_PILL_IMPACT",
                PoisonPillImpact.BLOCKS_PARTITION_AND_WASTES_RETRIES,
                Ex01_RetryTopicAndDlqRouter.Q2_POISON_PILL_IMPACT,
                "Poison-pill làm tắc head-of-line cả partition nếu không tách sang DLQ.");
    }

    @Test
    @DisplayName("Q3: classifyFailure phân biệt poison-pill (NON_RETRYABLE) với lỗi tạm thời (RETRYABLE)")
    void q03_classifyFailureSeparatesPoisonPillFromTransient() {
        assertEquals(FailureCategory.NON_RETRYABLE,
                Ex01_RetryTopicAndDlqRouter.classifyFailure(new NonRetryableMessageException("bad json")));
        assertEquals(FailureCategory.NON_RETRYABLE,
                Ex01_RetryTopicAndDlqRouter.classifyFailure(new IllegalArgumentException("missing orderId")));
        assertEquals(FailureCategory.RETRYABLE,
                Ex01_RetryTopicAndDlqRouter.classifyFailure(new TransientProcessingException("db busy")));

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_RetryTopicAndDlqRouter.classifyFailure(null));
    }

    @Test
    @DisplayName("Q4: router đẩy lỗi tạm thời sang retry tới maxAttempts rồi vào DLQ kèm headers chẩn đoán")
    void q04_routerSendsTransientToRetryAndExhaustedOrPoisonToDlq() {
        RetryAndDlqRouter router = new RetryAndDlqRouter("orders.events", "orders.retry", "orders.dlq", 3);

        BrokerMessage ok = new BrokerMessage("m-0", "orders.events", "o-0", "{\"ok\":true}", Map.of());
        assertEquals(RouteOutcome.PROCESSED, router.process(ok, m -> {}));
        assertEquals(1, router.processed().size());

        // Lỗi tạm thời: attempt 1 -> retry (2) -> retry (3) -> DLQ
        BrokerMessage transientMsg = new BrokerMessage("m-1", "orders.events", "o-1", "{\"id\":1}", Map.of());
        assertEquals(RouteOutcome.SENT_TO_RETRY, router.process(transientMsg, m -> {
            throw new TransientProcessingException("timeout-1");
        }));
        BrokerMessage retry2 = router.retryMessages().get(0);
        assertEquals("orders.retry", retry2.topic());
        assertEquals("2", retry2.headers().get(Ex01_RetryTopicAndDlqRouter.HEADER_ATTEMPT_COUNT));

        assertEquals(RouteOutcome.SENT_TO_RETRY, router.process(retry2, m -> {
            throw new TransientProcessingException("timeout-2");
        }));
        BrokerMessage retry3 = router.retryMessages().get(1);
        assertEquals("3", retry3.headers().get(Ex01_RetryTopicAndDlqRouter.HEADER_ATTEMPT_COUNT));

        assertEquals(RouteOutcome.SENT_TO_DLQ, router.process(retry3, m -> {
            throw new TransientProcessingException("timeout-3");
        }));
        BrokerMessage dlqMsg = router.dlqMessages().get(0);
        assertEquals("orders.dlq", dlqMsg.topic());
        assertEquals("orders.events", dlqMsg.headers().get(Ex01_RetryTopicAndDlqRouter.HEADER_ORIGINAL_TOPIC));
        assertEquals("TransientProcessingException",
                dlqMsg.headers().get(Ex01_RetryTopicAndDlqRouter.HEADER_EXCEPTION_TYPE));
        assertEquals("3", dlqMsg.headers().get(Ex01_RetryTopicAndDlqRouter.HEADER_ATTEMPT_COUNT));
        assertEquals("timeout-3", dlqMsg.headers().get(Ex01_RetryTopicAndDlqRouter.HEADER_ERROR_MESSAGE));

        assertThrows(IllegalArgumentException.class, () -> router.process(null, m -> {}));
    }

    @Test
    @DisplayName("Q5 dự đoán + code: poison-pill vào DLQ ngay ở lần đầu và replay xóa sạch headers lỗi")
    void q05_predictionAndDlqReplayResetsDiagnosticHeaders() {
        RetryAndDlqRouter router = new RetryAndDlqRouter("orders.events", "orders.retry", "orders.dlq", 3);
        AtomicInteger poisonAttempts = new AtomicInteger();
        BrokerMessage poison = new BrokerMessage("m-poison", "orders.events", "o-9", "{bad-json", Map.of());

        assertEquals(RouteOutcome.SENT_TO_DLQ, router.process(poison, m -> {
            poisonAttempts.incrementAndGet();
            throw new NonRetryableMessageException("malformed json");
        }));
        assertPrediction(
                "Q5_POISON_PILL_ATTEMPTS_BEFORE_DLQ",
                poisonAttempts.get(),
                Ex01_RetryTopicAndDlqRouter.Q5_POISON_PILL_ATTEMPTS_BEFORE_DLQ,
                "Lỗi non-retryable không đi qua retry topic mà vào thẳng DLQ ngay lần đầu.");
        assertEquals(0, router.retryMessages().size());
        assertEquals(1, router.dlqMessages().size());

        BrokerMessage replayed = router.replayFromDlq(router.dlqMessages().get(0), "orders.events");
        assertEquals("orders.events", replayed.topic());
        assertEquals("true", replayed.headers().get(Ex01_RetryTopicAndDlqRouter.HEADER_REPLAYED_FROM_DLQ));
        assertFalse(replayed.headers().containsKey(Ex01_RetryTopicAndDlqRouter.HEADER_ATTEMPT_COUNT));
        assertFalse(replayed.headers().containsKey(Ex01_RetryTopicAndDlqRouter.HEADER_EXCEPTION_TYPE));
        assertFalse(replayed.headers().containsKey(Ex01_RetryTopicAndDlqRouter.HEADER_ERROR_MESSAGE));

        assertThrows(IllegalArgumentException.class, () -> router.replayFromDlq(replayed, " "));
    }
}
