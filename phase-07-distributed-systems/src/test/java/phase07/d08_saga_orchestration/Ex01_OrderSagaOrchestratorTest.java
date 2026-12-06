package phase07.d08_saga_orchestration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase07.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.IdempotentInventoryAdapter;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.InventoryPort;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.OrchestrationBenefit;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.OrderSagaOrchestrator;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.OrderSagaRequest;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.SagaResult;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.SagaStatus;
import phase07.d08_saga_orchestration.Ex01_OrderSagaOrchestrator.SagaVs2PcReason;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_OrderSagaOrchestratorTest {

    @Test
    @DisplayName("Q1 dự đoán: lý do chọn Saga thay cho 2PC xuyên service")
    void q01_prediction() {
        assertPrediction(
                "Q1_WHY_SAGA_OVER_2PC",
                SagaVs2PcReason.NO_DISTRIBUTED_LOCKING_ACROSS_SERVICES,
                Ex01_OrderSagaOrchestrator.Q1_WHY_SAGA_OVER_2PC,
                "Saga tránh khóa tài nguyên phân tán xuyên qua nhiều service.");
    }

    @Test
    @DisplayName("Q2 dự đoán: lợi thế quan sát và điều phối của Orchestration")
    void q02_prediction() {
        assertPrediction(
                "Q2_ORCHESTRATION_BENEFIT",
                OrchestrationBenefit.CENTRAL_STATE_MACHINE_EASIER_VISIBILITY,
                Ex01_OrderSagaOrchestrator.Q2_ORCHESTRATION_BENEFIT,
                "Orchestration tập trung state machine ở một chỗ nên dễ theo dõi và bù trừ.");
    }

    @Test
    @DisplayName("Q3: Orchestrator xác nhận khi đủ bước và chạy compensation khi ChargePayment lỗi")
    void q03_orchestratorConfirmsOrCompensatesOnPaymentFailure() {
        List<String> trace = new ArrayList<>();
        InventoryPort inv = new InventoryPort() {
            @Override
            public void reserve(String sagaId, String orderId) {
                trace.add("reserve:" + orderId);
            }

            @Override
            public void releaseIdempotent(String sagaId, String orderId) {
                trace.add("release:" + orderId);
            }
        };

        OrderSagaOrchestrator happyOrchestrator = new OrderSagaOrchestrator(
                inv,
                (s, o, amt) -> trace.add("charge:" + o + ":" + amt),
                (s, o) -> trace.add("confirm:" + o),
                3);
        SagaResult ok = happyOrchestrator.execute(new OrderSagaRequest("saga-1", "ord-1", 10_000));
        assertEquals(SagaStatus.CONFIRMED, ok.status());
        assertEquals(List.of("reserve:ord-1", "charge:ord-1:10000", "confirm:ord-1"), trace);

        trace.clear();
        OrderSagaOrchestrator failingPayment = new OrderSagaOrchestrator(
                inv,
                (s, o, amt) -> {
                    trace.add("charge-fail:" + o);
                    throw new IllegalStateException("card-declined");
                },
                (s, o) -> trace.add("should-not-confirm"),
                3);
        SagaResult compensated = failingPayment.execute(new OrderSagaRequest("saga-2", "ord-2", 20_000));
        assertEquals(SagaStatus.CANCELLED, compensated.status());
        assertEquals(1, compensated.compensationAttempts());
        assertEquals(List.of("reserve:ord-2", "charge-fail:ord-2", "release:ord-2"), trace);
        assertEquals(
                List.of("RESERVING_INVENTORY", "CHARGING_PAYMENT", "COMPENSATING", "CANCELLED"),
                compensated.transitions());

        assertThrows(IllegalArgumentException.class, () -> failingPayment.execute(null));
    }

    @Test
    @DisplayName("Q4 dự đoán + code: retry bù trừ có giới hạn và chuyển sang MANUAL_REVIEW khi cạn lượt")
    void q04_predictionAndCompensationExhaustionMovesToManualReview() {
        AtomicInteger attempts = new AtomicInteger();
        InventoryPort flakyCompensation = new InventoryPort() {
            @Override
            public void reserve(String sagaId, String orderId) {
            }

            @Override
            public void releaseIdempotent(String sagaId, String orderId) {
                if (attempts.incrementAndGet() < 2) {
                    throw new IllegalStateException("transient-inventory-timeout");
                }
            }
        };
        OrderSagaOrchestrator recoversOnRetry = new OrderSagaOrchestrator(
                flakyCompensation,
                (s, o, amt) -> {
                    throw new IllegalStateException("payment-failed");
                },
                (s, o) -> {},
                3);
        SagaResult recovered = recoversOnRetry.execute(new OrderSagaRequest("saga-3", "ord-3", 5_000));
        assertEquals(SagaStatus.CANCELLED, recovered.status());
        assertEquals(2, recovered.compensationAttempts());

        InventoryPort alwaysFailingComp = new InventoryPort() {
            @Override
            public void reserve(String sagaId, String orderId) {
            }

            @Override
            public void releaseIdempotent(String sagaId, String orderId) {
                throw new IllegalStateException("inventory-down");
            }
        };
        OrderSagaOrchestrator exhausted = new OrderSagaOrchestrator(
                alwaysFailingComp,
                (s, o, amt) -> {
                    throw new IllegalStateException("payment-failed");
                },
                (s, o) -> {},
                3);
        SagaResult manual = exhausted.execute(new OrderSagaRequest("saga-4", "ord-4", 5_000));
        assertPrediction(
                "Q4_COMPENSATION_EXHAUSTED_STATUS",
                manual.status(),
                Ex01_OrderSagaOrchestrator.Q4_COMPENSATION_EXHAUSTED_STATUS,
                "Không thể bỏ qua lỗi bù trừ; phải chuyển sang trạng thái chờ vận hành đối soát.");
        assertEquals(3, manual.compensationAttempts());
    }

    @Test
    @DisplayName("Q5: IdempotentInventoryAdapter hoàn kho tối đa 1 lần dù bị retry nhiều lần cùng sagaId")
    void q05_compensatingActionIsIdempotentAcrossRetries() {
        IdempotentInventoryAdapter adapter = new IdempotentInventoryAdapter();
        adapter.reserve("saga-10", "ord-10");
        adapter.releaseIdempotent("saga-10", "ord-10");
        adapter.releaseIdempotent("saga-10", "ord-10");
        adapter.releaseIdempotent("saga-10", "ord-10");
        assertEquals(1, adapter.actualReleaseCount(), "Retry cùng sagaId chỉ hoàn kho đúng 1 lần.");

        adapter.reserve("saga-11", "ord-11");
        adapter.releaseIdempotent("saga-11", "ord-11");
        assertEquals(2, adapter.actualReleaseCount());

        assertThrows(IllegalArgumentException.class, () -> adapter.releaseIdempotent(" ", "ord-11"));
    }
}
