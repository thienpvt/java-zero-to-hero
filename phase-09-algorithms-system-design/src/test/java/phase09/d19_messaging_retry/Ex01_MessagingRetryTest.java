package phase09.d19_messaging_retry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d19_messaging_retry.Ex01_MessagingRetry.EventMessage;
import phase09.d19_messaging_retry.Ex01_MessagingRetry.OutboxAndConsumerSimulator;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_MessagingRetryTest {

    private static final String HINT_Q1 =
            "Relay crash sau khi publish nhưng trước khi đánh dấu sent=true khiến lần chạy lại publish bản thứ 2.";
    private static final String HINT_Q4 =
            "Consumer ghi processedEventIds trong cùng transaction nên duplicate không làm tăng business effect.";

    @Test
    @DisplayName("Q1 dự đoán: relay crash trước đánh dấu sent làm broker nhận 2 bản của cùng event")
    void q01_relayCrashDuplicatePublish_prediction() {
        OutboxAndConsumerSimulator sim = new OutboxAndConsumerSimulator();
        sim.commitOrderWithOutbox("ord-1", "evt-1");
        assertEquals(1, sim.relayPending(true));
        assertEquals(1, sim.pendingOutboxCount());
        assertEquals(1, sim.relayPending(false));
        assertEquals(0, sim.pendingOutboxCount());

        assertPrediction("Q1_PUBLISH_COUNT_AFTER_RELAY_CRASH_BEFORE_ACK",
                sim.brokerDeliveries().size(),
                Ex01_MessagingRetry.Q1_PUBLISH_COUNT_AFTER_RELAY_CRASH_BEFORE_ACK, HINT_Q1);
    }

    @Test
    @DisplayName("Q4 dự đoán: idempotent consumer giữ business effect đúng 1 lần khi nhận duplicate")
    void q04_idempotentConsumer_prediction() {
        OutboxAndConsumerSimulator sim = new OutboxAndConsumerSimulator();
        sim.commitOrderWithOutbox("ord-1", "evt-1");
        sim.relayPending(true);
        sim.relayPending(false);

        assertTrue(sim.consumeIdempotent(sim.brokerDeliveries().get(0)));
        assertFalse(sim.consumeIdempotent(sim.brokerDeliveries().get(1)));
        assertPrediction("Q4_BUSINESS_EFFECTS_WITH_IDEMPOTENT_CONSUMER",
                sim.businessEffectCount(),
                Ex01_MessagingRetry.Q4_BUSINESS_EFFECTS_WITH_IDEMPOTENT_CONSUMER, HINT_Q4);
    }

    @Test
    @DisplayName("B1 code: computeBackoffMillis chặn non-retryable và capped exponential không overflow")
    void b01_computeBackoffMillis_capAndOverflowSafe() {
        assertEquals(-1L, Ex01_MessagingRetry.computeBackoffMillis(1, 100L, 1_000L, false));
        assertEquals(-1L, Ex01_MessagingRetry.computeBackoffMillis(0, 100L, 1_000L, true));
        assertEquals(100L, Ex01_MessagingRetry.computeBackoffMillis(1, 100L, 1_000L, true));
        assertEquals(200L, Ex01_MessagingRetry.computeBackoffMillis(2, 100L, 1_000L, true));
        assertEquals(800L, Ex01_MessagingRetry.computeBackoffMillis(4, 100L, 1_000L, true));
        assertEquals(1_000L, Ex01_MessagingRetry.computeBackoffMillis(5, 100L, 1_000L, true));
        assertEquals(1_000L, Ex01_MessagingRetry.computeBackoffMillis(100, 100L, 1_000L, true));
        assertEquals(Long.MAX_VALUE,
                Ex01_MessagingRetry.computeBackoffMillis(40, Long.MAX_VALUE / 2, Long.MAX_VALUE, true));

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_MessagingRetry.computeBackoffMillis(1, 0L, 1_000L, true));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_MessagingRetry.computeBackoffMillis(1, 500L, 100L, true));
    }

    @Test
    @DisplayName("B1 code: outbox simulator từ chối duplicate transaction và input rỗng/null")
    void b01_outboxSimulator_validation() {
        OutboxAndConsumerSimulator sim = new OutboxAndConsumerSimulator();
        sim.commitOrderWithOutbox("ord-1", "evt-1");
        assertThrows(IllegalStateException.class, () -> sim.commitOrderWithOutbox("ord-1", "evt-2"));
        assertThrows(IllegalStateException.class, () -> sim.commitOrderWithOutbox("ord-2", "evt-1"));
        assertThrows(IllegalArgumentException.class, () -> sim.commitOrderWithOutbox(" ", "evt-3"));
        assertThrows(IllegalArgumentException.class, () -> new EventMessage("", "ord-1"));
        assertThrows(NullPointerException.class, () -> sim.consumeIdempotent(null));
    }
}
