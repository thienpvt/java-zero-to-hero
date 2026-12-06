package phase07.d08_saga_orchestration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Saga Pattern — Bài 8: Saga Orchestration, Compensating Transactions và Idempotent Compensation.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 8, câu 1–5. Thuần JVM deterministic (&lt; 10ms).
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@link SagaStatus}: {@code CONFIRMED}, {@code CANCELLED}, {@code COMPENSATION_FAILED_MANUAL_REVIEW}.</li>
 *   <li>{@link OrderSagaRequest}: {@code sagaId} non-blank, {@code orderId} non-blank, {@code amountCents > 0}.</li>
 *   <li>{@link InventoryPort} có {@code reserve(String sagaId, String orderId)} và {@code releaseIdempotent(String sagaId, String orderId)};
 *       {@link PaymentPort} có {@code charge(String sagaId, String orderId, long amountCents)};
 *       {@link OrderConfirmationPort} có {@code confirm(String sagaId, String orderId)}.</li>
 *   <li>{@link OrderSagaOrchestrator#execute(OrderSagaRequest)}:
 *     <ul>
 *       <li>{@code maxCompensationAttempts >= 1}. Validate {@code request != null}.</li>
 *       <li>Bước 1: gọi {@code inventory.reserve(sagaId, orderId)} (nếu lỗi -> không cần bù trừ kho, trả trạng thái {@link SagaStatus#CANCELLED}
 *           kèm lịch sử trạng thái {@code ["RESERVING_INVENTORY", "CANCELLED"]}).</li>
 *       <li>Bước 2: gọi {@code payment.charge(sagaId, orderId, amountCents)}. Nếu thành công -> gọi {@code confirmation.confirm(sagaId, orderId)}
 *           và trả {@link SagaStatus#CONFIRMED} (nếu confirm thất bại -> cũng phải bù trừ cả payment nếu cần hoặc ở phạm vi lab confirm không lỗi).
 *           Nếu {@code charge} ném exception -> chuyển trạng thái sang {@code COMPENSATING} và retry gọi {@code inventory.releaseIdempotent(sagaId, orderId)}
 *           tối đa {@code maxCompensationAttempts} lần.</li>
 *       <li>Nếu bù trừ thành công trong giới hạn thử -> kết thúc {@link SagaStatus#CANCELLED}.
 *           Nếu bù trừ thất bại hết {@code maxCompensationAttempts} lần -> kết thúc {@link SagaStatus#COMPENSATION_FAILED_MANUAL_REVIEW}.</li>
 *     </ul>
 *   </li>
 *   <li>{@link IdempotentInventoryAdapter}: cài đặt {@code releaseIdempotent(String sagaId, String orderId)} ghi nhận các {@code sagaId} đã hoàn kho
 *       vào tập đã bù trừ để dù bị gọi lặp nhiều lần vẫn chỉ thực thi hoàn kho tối đa 1 lần cho mỗi {@code sagaId}.</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao hệ thống microservices thường chọn Saga thay cho Two-Phase Commit (2PC) xuyên service?
 *   Bắt đầu   : điền {@code Q1_WHY_SAGA_OVER_2PC} bằng {@link SagaVs2PcReason}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và giải thích rõ ràng đánh đổi isolation vs availability.
 * <p>
 * Q2 [DỰ ĐOÁN] Saga Orchestration khác Saga Choreography ở cách điều phối và khả năng quan sát luồng thế nào?
 *   Bắt đầu   : điền {@code Q2_ORCHESTRATION_BENEFIT} bằng {@link OrchestrationBenefit}.
 *   Kiểm chứng: chạy {@code q02_prediction} và viết {@code ANSWER Q2}.
 *   Hoàn thành khi: test xanh và nêu rõ điểm đánh đổi của cả hai mô hình.
 * <p>
 * Q3 [CODE] Khi bước {@code ChargePayment} thất bại sau khi {@code ReserveInventory} đã commit, Orchestrator phải làm gì?
 *   Bắt đầu   : cài {@link OrderSagaOrchestrator#execute(OrderSagaRequest)} cho luồng thành công và luồng bù trừ khi thanh toán lỗi.
 *   Kiểm chứng: chạy {@code q03_orchestratorConfirmsOrCompensatesOnPaymentFailure} và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: thanh toán thành công trả {@code CONFIRMED}; thanh toán lỗi gọi bù trừ kho và trả {@code CANCELLED}.
 * <p>
 * Q4 [DỰ ĐOÁN + CODE] Khi compensating action thất bại liên tiếp vượt ngưỡng retry cho phép, hệ thống nên chuyển Saga sang trạng thái nào?
 *   Bắt đầu   : điền {@code Q4_COMPENSATION_EXHAUSTED_STATUS} bằng {@link SagaStatus} và hoàn thiện vòng retry bù trừ trong {@code execute}.
 *   Kiểm chứng: chạy {@code q04_predictionAndCompensationExhaustionMovesToManualReview} và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: lỗi tạm thời ở lần đầu bù trừ được retry thành công về {@code CANCELLED}; vượt giới hạn chuyển sang {@code COMPENSATION_FAILED_MANUAL_REVIEW}.
 * <p>
 * Q5 [CODE] Vì sao mọi compensating action (như {@code ReleaseInventory}) bắt buộc phải thiết kế idempotent?
 *   Bắt đầu   : cài {@link IdempotentInventoryAdapter#releaseIdempotent(String, String)}.
 *   Kiểm chứng: chạy {@code q05_compensatingActionIsIdempotentAcrossRetries} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: gọi lặp {@code releaseIdempotent} với cùng {@code sagaId} chỉ tăng {@code actualReleaseCount()} đúng 1 lần.
 */
public final class Ex01_OrderSagaOrchestrator {

    public enum SagaVs2PcReason {
        NO_DISTRIBUTED_LOCKING_ACROSS_SERVICES,
        SAGA_PROVIDES_STRICT_SERIALIZABLE_ISOLATION,
        TWO_PC_DOES_NOT_EXIST_FOR_SQL
    }

    public enum OrchestrationBenefit {
        ZERO_NETWORK_CALLS_BETWEEN_SERVICES,
        CENTRAL_STATE_MACHINE_EASIER_VISIBILITY,
        AUTOMATICALLY_ROLLS_BACK_LOCAL_COMMITS_WITHOUT_COMPENSATION
    }

    public enum SagaStatus {
        CONFIRMED,
        CANCELLED,
        COMPENSATION_FAILED_MANUAL_REVIEW
    }

    public record OrderSagaRequest(String sagaId, String orderId, long amountCents) {
        public OrderSagaRequest {
            if (sagaId == null || sagaId.isBlank() || orderId == null || orderId.isBlank() || amountCents <= 0) {
                throw new IllegalArgumentException("sagaId, orderId, amountCents must be valid");
            }
        }
    }

    public record SagaResult(SagaStatus status, List<String> transitions, int compensationAttempts) {
        public SagaResult {
            transitions = List.copyOf(transitions);
        }
    }

    public interface InventoryPort {
        void reserve(String sagaId, String orderId);

        void releaseIdempotent(String sagaId, String orderId);
    }

    public interface PaymentPort {
        void charge(String sagaId, String orderId, long amountCents);
    }

    public interface OrderConfirmationPort {
        void confirm(String sagaId, String orderId);
    }

    // Q1 — Lý do chọn Saga thay cho 2PC xuyên microservices.
    static final SagaVs2PcReason Q1_WHY_SAGA_OVER_2PC = null;

    // Q2 — Điểm mạnh của Saga Orchestration so với Choreography.
    static final OrchestrationBenefit Q2_ORCHESTRATION_BENEFIT = null;

    // Q4 — Trạng thái khi compensating action thất bại hết maxCompensationAttempts lần.
    static final SagaStatus Q4_COMPENSATION_EXHAUSTED_STATUS = null;

    private Ex01_OrderSagaOrchestrator() {
    }

    public static final class OrderSagaOrchestrator {

        private final InventoryPort inventory;
        private final PaymentPort payment;
        private final OrderConfirmationPort confirmation;
        private final int maxCompensationAttempts;

        public OrderSagaOrchestrator(
                InventoryPort inventory,
                PaymentPort payment,
                OrderConfirmationPort confirmation,
                int maxCompensationAttempts) {
            if (inventory == null || payment == null || confirmation == null || maxCompensationAttempts < 1) {
                throw new IllegalArgumentException("ports must not be null and maxCompensationAttempts >= 1");
            }
            this.inventory = inventory;
            this.payment = payment;
            this.confirmation = confirmation;
            this.maxCompensationAttempts = maxCompensationAttempts;
        }

        public SagaResult execute(OrderSagaRequest request) {
            throw new UnsupportedOperationException("TODO Q3");
        }
    }

    public static final class IdempotentInventoryAdapter implements InventoryPort {

        private final Set<String> reservedSagas = new HashSet<>();
        private final Set<String> releasedSagas = new HashSet<>();
        private int actualReleaseCount = 0;

        @Override
        public void reserve(String sagaId, String orderId) {
            reservedSagas.add(sagaId);
        }

        @Override
        public void releaseIdempotent(String sagaId, String orderId) {
            throw new UnsupportedOperationException("TODO Q5");
        }

        public int actualReleaseCount() {
            return actualReleaseCount;
        }

        public boolean isReserved(String sagaId) {
            return reservedSagas.contains(sagaId);
        }
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
