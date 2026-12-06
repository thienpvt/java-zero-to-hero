package phase03.d15_observer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d15_observer.Ex01_OrderEvents.NaivePublisher;
import phase03.d15_observer.Ex01_OrderEvents.OrderListener;
import phase03.d15_observer.Ex01_OrderEvents.OrderPlacedEvent;
import phase03.d15_observer.Ex01_OrderEvents.SafeOrderPublisher;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_OrderEventsTest {

    private static final String HINT_Q1 =
            "Publisher chỉ biết interface OrderListener, không phụ thuộc các lớp subscriber cụ thể.";
    private static final String HINT_Q2 =
            "Observer chạy trong RAM cùng process; broker như Kafka lưu bền ngoài process.";
    private static final String HINT_Q3_ERR =
            "Vòng lặp không có try-catch bị dừng ngay tại listener đầu tiên ném lỗi.";
    private static final String HINT_Q3_CME =
            "Sửa ArrayList ngay trong khi for-each đang duyệt bằng iterator sẽ ném exception gì?";
    private static final String HINT_Q4 =
            "Caller chạy tuần tự từng listener trên cùng thread: cộng cả 3 khoảng thời gian.";
    private static final String HINT_Q5 =
            "Chạy tuần tự trên ArrayList giữ nguyên cả thứ tự publish lẫn thứ tự đăng ký.";

    @Test
    @DisplayName("Q1 dự đoán: Observer giải quyết vấn đề gì")
    void q01_prediction() {
        assertPrediction("Q1_OBSERVER_PROBLEM",
                Ex01_OrderEvents.Problem.PUBLISHER_DECOUPLED_FROM_CONCRETE_SUBSCRIBERS,
                Ex01_OrderEvents.Q1_OBSERVER_PROBLEM, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: Observer khác Kafka thế nào")
    void q02_prediction() {
        assertPrediction("Q2_OBSERVER_VS_KAFKA",
                Ex01_OrderEvents.Difference.IN_PROCESS_EPHEMERAL_VS_PERSISTENT_BROKER,
                Ex01_OrderEvents.Q2_OBSERVER_VS_KAFKA, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: hành vi lỗi và tự unsubscribe ở NaivePublisher")
    void q03_naiveVsSafePrediction() {
        NaivePublisher naiveOnError = new NaivePublisher();
        List<String> afterError = new ArrayList<>();
        naiveOnError.subscribe(e -> {
            throw new IllegalStateException("boom");
        });
        naiveOnError.subscribe(e -> afterError.add("l2:" + e.orderId()));
        naiveOnError.subscribe(e -> afterError.add("l3:" + e.orderId()));
        assertThrows(IllegalStateException.class,
                () -> naiveOnError.publish(new OrderPlacedEvent("o-1", 1_000)));
        assertPrediction("Q3_NAIVE_REMAINING_LISTENERS_ON_ERROR", afterError.size(),
                Ex01_OrderEvents.Q3_NAIVE_REMAINING_LISTENERS_ON_ERROR, HINT_Q3_ERR);

        NaivePublisher naiveSelfUnsub = new NaivePublisher();
        AtomicReference<OrderListener> oneShotRef = new AtomicReference<>();
        OrderListener oneShot = e -> naiveSelfUnsub.unsubscribe(oneShotRef.get());
        oneShotRef.set(oneShot);
        naiveSelfUnsub.subscribe(oneShot);
        naiveSelfUnsub.subscribe(e -> {
        });
        naiveSelfUnsub.subscribe(e -> {
        });
        ConcurrentModificationException cme = assertThrows(ConcurrentModificationException.class,
                () -> naiveSelfUnsub.publish(new OrderPlacedEvent("o-2", 2_000)));
        assertPrediction("Q3_NAIVE_SELF_UNSUBSCRIBE_EXCEPTION", cme.getClass().getSimpleName(),
                Ex01_OrderEvents.Q3_NAIVE_SELF_UNSUBSCRIBE_EXCEPTION, HINT_Q3_CME);
    }

    @Test
    @DisplayName("Q3: SafeOrderPublisher cô lập lỗi và gắn suppressed cho lỗi sau")
    void q03_safePublisherIsolatesFailuresAndAttachesSuppressed() {
        SafeOrderPublisher publisher = new SafeOrderPublisher();
        List<String> seen = new ArrayList<>();
        publisher.subscribe(e -> {
            throw new IllegalStateException("fail-1");
        });
        publisher.subscribe(e -> seen.add(e.orderId()));
        publisher.subscribe(e -> {
            throw new IllegalArgumentException("fail-3");
        });

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> publisher.publish(new OrderPlacedEvent("o-10", 5_000)));
        assertEquals("fail-1", thrown.getMessage());
        assertEquals(1, thrown.getSuppressed().length, "Lỗi thứ hai phải được gắn vào suppressed.");
        assertEquals(IllegalArgumentException.class, thrown.getSuppressed()[0].getClass());
        assertEquals(List.of("o-10"), seen, "Listener không lỗi vẫn phải nhận sự kiện.");
    }

    @Test
    @DisplayName("Q3: SafeOrderPublisher cho phép one-shot listener tự unsubscribe an toàn")
    void q03_safePublisherAllowsSelfUnsubscribe() {
        SafeOrderPublisher publisher = new SafeOrderPublisher();
        List<String> log = new ArrayList<>();
        AtomicReference<OrderListener> oneShotRef = new AtomicReference<>();
        OrderListener oneShot = event -> {
            log.add("oneshot:" + event.orderId());
            publisher.unsubscribe(oneShotRef.get());
        };
        oneShotRef.set(oneShot);

        publisher.subscribe(oneShot);
        publisher.subscribe(event -> log.add("audit:" + event.orderId()));
        publisher.subscribe(event -> log.add("metrics:" + event.orderId()));

        publisher.publish(new OrderPlacedEvent("o-1", 1_000));
        assertEquals(2, publisher.subscriberCount());
        publisher.publish(new OrderPlacedEvent("o-2", 2_000));

        assertEquals(List.of("oneshot:o-1", "audit:o-1", "metrics:o-1", "audit:o-2", "metrics:o-2"), log);
    }

    @Test
    @DisplayName("Q4 dự đoán: tổng độ trễ synchronous là tổng thời gian mọi listener")
    void q04_prediction() {
        assertPrediction("Q4_SYNC_TOTAL_LATENCY_MS", 450L,
                Ex01_OrderEvents.Q4_SYNC_TOTAL_LATENCY_MS, HINT_Q4);
    }

    @Test
    @DisplayName("Q4: synchronous observer chạy tuần tự trên chính caller thread")
    void q04_syncDeliveryRunsSequentiallyOnCallerThread() {
        SafeOrderPublisher publisher = new SafeOrderPublisher();
        Thread caller = Thread.currentThread();
        List<String> steps = new ArrayList<>();
        publisher.subscribe(e -> {
            assertSame(caller, Thread.currentThread());
            steps.add("120ms");
        });
        publisher.subscribe(e -> {
            assertSame(caller, Thread.currentThread());
            steps.add("250ms");
        });
        publisher.subscribe(e -> {
            assertSame(caller, Thread.currentThread());
            steps.add("80ms");
        });

        publisher.publish(new OrderPlacedEvent("o-4", 4_000));
        assertEquals(List.of("120ms", "250ms", "80ms"), steps);
    }

    @Test
    @DisplayName("Q5 dự đoán: thứ tự đăng ký và thứ tự event được giữ nguyên")
    void q05_prediction() {
        assertPrediction("Q5_DELIVERY_ORDER_PRESERVED", true,
                Ex01_OrderEvents.Q5_DELIVERY_ORDER_PRESERVED, HINT_Q5);
    }

    @Test
    @DisplayName("Q5: hai listener nhận đúng thứ tự đăng ký và đúng thứ tự publish")
    void q05_safePublisherPreservesRegistrationAndEventOrder() {
        SafeOrderPublisher publisher = new SafeOrderPublisher();
        List<String> trace = new ArrayList<>();
        publisher.subscribe(e -> trace.add("A:" + e.orderId()));
        publisher.subscribe(e -> trace.add("B:" + e.orderId()));

        publisher.publish(new OrderPlacedEvent("e1", 100));
        publisher.publish(new OrderPlacedEvent("e2", 200));

        assertEquals(List.of("A:e1", "B:e1", "A:e2", "B:e2"), trace);
    }

    @Test
    @DisplayName("Q6: unsubscribe gỡ listener khỏi danh sách và dừng nhận sự kiện")
    void q06_unsubscribeRemovesReferenceAndStopsNotifications() {
        SafeOrderPublisher publisher = new SafeOrderPublisher();
        List<String> seen = new ArrayList<>();
        OrderListener listener = e -> seen.add(e.orderId());

        publisher.subscribe(listener);
        assertEquals(1, publisher.subscriberCount());
        publisher.publish(new OrderPlacedEvent("o-1", 1_000));

        assertTrue(publisher.unsubscribe(listener));
        assertFalse(publisher.unsubscribe(listener), "Hủy lần hai phải trả false.");
        assertFalse(publisher.unsubscribe(null), "Hủy null phải trả false.");
        assertEquals(0, publisher.subscriberCount());

        publisher.publish(new OrderPlacedEvent("o-2", 2_000));
        assertEquals(List.of("o-1"), seen);
    }
}
