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
    static final SagaVs2PcReason Q1_WHY_SAGA_OVER_2PC = SagaVs2PcReason.NO_DISTRIBUTED_LOCKING_ACROSS_SERVICES; // SOLUTION-VALUE

    // Q2 — Điểm mạnh của Saga Orchestration so với Choreography.
    static final OrchestrationBenefit Q2_ORCHESTRATION_BENEFIT = OrchestrationBenefit.CENTRAL_STATE_MACHINE_EASIER_VISIBILITY; // SOLUTION-VALUE

    // Q4 — Trạng thái khi compensating action thất bại hết maxCompensationAttempts lần.
    static final SagaStatus Q4_COMPENSATION_EXHAUSTED_STATUS = SagaStatus.COMPENSATION_FAILED_MANUAL_REVIEW; // SOLUTION-VALUE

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
            // SOLUTION-BEGIN throw Q3
            if (request == null) {
                throw new IllegalArgumentException("request must not be null");
            }
            List<String> transitions = new ArrayList<>();
            transitions.add("RESERVING_INVENTORY");
            try {
                inventory.reserve(request.sagaId(), request.orderId());
            } catch (RuntimeException ex) {
                transitions.add("CANCELLED");
                return new SagaResult(SagaStatus.CANCELLED, transitions, 0);
            }

            transitions.add("CHARGING_PAYMENT");
            try {
                payment.charge(request.sagaId(), request.orderId(), request.amountCents());
                transitions.add("CONFIRMING_ORDER");
                confirmation.confirm(request.sagaId(), request.orderId());
                transitions.add("CONFIRMED");
                return new SagaResult(SagaStatus.CONFIRMED, transitions, 0);
            } catch (RuntimeException paymentFailure) {
                transitions.add("COMPENSATING");
                int attempts = 0;
                while (attempts < maxCompensationAttempts) {
                    attempts++;
                    try {
                        inventory.releaseIdempotent(request.sagaId(), request.orderId());
                        transitions.add("CANCELLED");
                        return new SagaResult(SagaStatus.CANCELLED, transitions, attempts);
                    } catch (RuntimeException ignored) {
                    }
                }
                transitions.add("COMPENSATION_FAILED_MANUAL_REVIEW");
                return new SagaResult(SagaStatus.COMPENSATION_FAILED_MANUAL_REVIEW, transitions, attempts);
            }
            // SOLUTION-END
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
            // SOLUTION-BEGIN throw Q5
            if (sagaId == null || sagaId.isBlank() || orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("sagaId and orderId must not be blank");
            }
            if (releasedSagas.add(sagaId)) {
                actualReleaseCount++;
            }
            // SOLUTION-END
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
 * SOLUTION-BEGIN
 * 2PC giữ khóa (distributed locks) xuyên qua nhiều database trong khi chờ coordinator quyết định commit,
 * làm giảm thông lượng và khiến toàn hệ thống treo nếu coordinator sập. Saga chia thành các local transaction
 * độc lập nên giữ được tính sẵn sàng cao, đánh đổi bằng việc không có isolation tuyệt đối giữa các bước
 * (phải chấp nhận hoặc xử lý trạng thái trung gian qua semantic lock).
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Orchestration dùng một bộ điều phối trung tâm giữ state machine tường minh nên dễ theo dõi tiến trình,
 * xử lý timeout và kiểm soát thứ tự bù trừ; đổi lại có thêm một thành phần trung tâm cần vận hành.
 * Choreography phân tán logic qua các event nhưng khi luồng có nhiều bước rất khó quan sát toàn cục.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Vì ReserveInventory đã commit cục bộ nên không thể rollback vật lý. Orchestrator chuyển sang trạng thái
 * COMPENSATING, gọi ReleaseInventory để hoàn kho theo ngữ nghĩa và chuyển trạng thái cuối về CANCELLED.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Khi bù trừ thất bại vượt quá ngưỡng retry cho phép, Saga không được âm thầm đánh dấu CANCELLED vì tồn kho
 * hoặc tiền vẫn đang bị treo kẹt. Hệ thống phải chuyển sang COMPENSATION_FAILED_MANUAL_REVIEW (kèm alert/DLQ)
 * để đội vận hành kiểm tra và đối soát thủ công.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Do lỗi mạng hoặc timeout khi nhận response, orchestrator có thể retry lệnh ReleaseInventory nhiều lần
 * cho cùng một sagaId. Nếu không idempotent, hai lần retry sẽ hoàn kho hai lần làm sai lệch tồn kho thực tế.
 * SOLUTION-END
 */
