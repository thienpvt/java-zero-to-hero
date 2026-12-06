package phase03.d21_capstone;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Capstone kiến trúc — refactor đơn hàng bằng các boundary rõ ràng và idempotency guard
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục Architecture Exercise.
 * Cần làm trước: đọc {@code CoupledOrderService} và chạy {@code CoupledOrderServiceTest}.
 * Cách làm: làm lần lượt B2 đến B6; chạy {@code CheckoutTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * B1 [THÍ NGHIỆM] Ghi lại hành vi bản coupled trước khi refactor.
 *   Bắt đầu   : chạy {@code CoupledOrderServiceTest} và đối chiếu số tiền, đơn lưu, charge và event.
 *   Kiểm chứng: các test {@code b01_*} xanh trước khi sửa service mới.
 *   Hoàn thành khi: nắm được mọi hành vi cần giữ nguyên, gồm cả giảm giá VIP 10% và ngưỡng tự từ chối > 100_000.
 * <p>
 * B2 [CODE] Tách pricing, payment, repository và publisher thành boundary rõ ràng.
 *   Bắt đầu   : cài {@code checkout(OrderRequest)}:
 *               - Ném {@code IllegalArgumentException} ngay nếu {@code request == null} trước khi chạm bất kỳ port nào.
 *               - Gán mã đơn theo thứ tự {@code "o-" + nextOrderNumber++} bắt đầu từ {@code "o-1"}.
 *               - Tính {@code total = pricing.totalCents(request)}.
 *               - Nếu {@code total > 100_000}: trả {@code new CheckoutResult(id, OrderStatus.PAYMENT_DECLINED, "", total)}
 *                 và KHÔNG gọi {@code PaymentGateway}, {@code OrderRepository}, {@code EventPublisher}.
 *   Kiểm chứng: chạy {@code b02_*}.
 *   Hoàn thành khi: các test {@code b02_*} xanh, đầu vào sai bị chặn trước mọi side effect.
 * <p>
 * B3 [CODE] Thanh toán bị từ chối không lưu đơn, không phát event.
 *   Bắt đầu   : gọi {@code payment.charge(total)}; nếu {@code !charged.approved()}, trả
 *               {@code new CheckoutResult(id, OrderStatus.PAYMENT_DECLINED, charged.reference(), total)}
 *               và KHÔNG gọi {@code orders.save} hay {@code events.publish}.
 *   Kiểm chứng: chạy {@code b03_declinedPaymentDoesNotPersistOrPublish}.
 *   Hoàn thành khi: test xanh, trạng thái đúng và repository/event đều rỗng.
 * <p>
 * B4 [CODE] Charge thành công nhưng lưu đơn lỗi hoặc mất response: không giả định rollback charge.
 *   Bắt đầu   : bọc {@code orders.save(order)} trong {@code try-catch (RuntimeException)}: nếu ném lỗi,
 *               trả {@code new CheckoutResult(id, OrderStatus.SAVE_OUTCOME_UNKNOWN, charged.reference(), total)}
 *               và KHÔNG gọi {@code events.publish}.
 *   Kiểm chứng: chạy {@code b04_chargeThenSaveFailureKeepsExternalChargeVisible} và
 *               {@code b04_saveResponseLostDoesNotClaimOrderAbsent}.
 *   Hoàn thành khi: cả hai test {@code b04_*} xanh và giữ nguyên {@code paymentReference}.
 * <p>
 * B5 [CODE] Publish event lỗi hoặc mất response sau khi đã lưu đơn: giữ nguyên đơn đã commit.
 *   Bắt đầu   : bọc {@code events.publish(order)} trong {@code try-catch (RuntimeException)}: nếu ném lỗi,
 *               trả {@code new CheckoutResult(id, OrderStatus.PUBLISH_OUTCOME_UNKNOWN, charged.reference(), total)}
 *               và KHÔNG xóa đơn đã lưu.
 *   Kiểm chứng: chạy {@code b05_publishFailureKeepsCommittedOrder} và
 *               {@code b05_publishResponseLostDoesNotClaimEventAbsent}.
 *   Hoàn thành khi: cả hai test {@code b05_*} xanh.
 * <p>
 * B6 [CODE + TỰ TRẢ LỜI] Idempotency guard cho retry sau {@code CONFIRMED} và phân tích điểm commit / outbox.
 *   Bắt đầu   : điền {@code B6_CONFIRMED_RETRY_SKIPS_SECOND_CHARGE}; rồi cài {@code findConfirmedResult}
 *               và {@code recordConfirmedResult} dùng {@code completedByKey}:
 *               - Khi {@code checkout} nhận cùng {@code idempotencyKey} đã có kết quả {@code CONFIRMED},
 *                 trả lại ngay {@code CheckoutResult} đã lưu mà KHÔNG charge lại {@code PaymentGateway},
 *                 không lưu lại và không tăng {@code nextOrderNumber}.
 *               - Khi đơn đạt {@code CONFIRMED}, lưu kết quả vào {@code completedByKey} trước khi trả về.
 *   Kiểm chứng: chạy {@code b06_prediction} và {@code b06_idempotentRetryReturnsCachedConfirmedWithoutSecondCharge}.
 *   Hoàn thành khi: các test {@code b06_*} xanh và {@code ANSWER B6} giải thích rõ điểm commit,
 *               tại sao charge ngoài không rollback theo local TX, retry idempotent và transactional outbox.
 */
public final class OrderApplicationService {

    /**
     * Một dòng hàng trong đơn.
     *
     * @param sku       mã hàng (không null, không blank)
     * @param unitCents đơn giá tính bằng cent (>= 0)
     * @param qty       số lượng (> 0)
     */
    public record LineItem(String sku, long unitCents, int qty) {
        public LineItem {
            if (sku == null || sku.isBlank() || unitCents < 0 || qty <= 0) {
                throw new IllegalArgumentException("Mặt hàng không hợp lệ.");
            }
        }

        public long totalCents() {
            return Math.multiplyExact(unitCents, qty);
        }
    }

    /**
     * Yêu cầu checkout từ lớp controller/API.
     *
     * @param customer       tên/mã khách hàng (không null, không blank)
     * @param items          danh sách mặt hàng (không null, không rỗng)
     * @param vip            khách VIP được giảm 10% (theo {@link PricingPolicy})
     * @param idempotencyKey khóa chống charge trùng khi client retry (không null, không blank)
     */
    public record OrderRequest(String customer, List<LineItem> items, boolean vip, String idempotencyKey) {
        public OrderRequest {
            if (customer == null || customer.isBlank()
                    || items == null || items.isEmpty()
                    || idempotencyKey == null || idempotencyKey.isBlank()) {
                throw new IllegalArgumentException("Thiếu khách hàng, mặt hàng hoặc idempotencyKey.");
            }
            items = List.copyOf(items);
        }
    }

    /** Trạng thái kết thúc rõ ràng của một lần checkout, phản ánh ranh giới giữa các hệ ngoài. */
    public enum OrderStatus {
        CONFIRMED,
        PAYMENT_DECLINED,
        SAVE_OUTCOME_UNKNOWN,
        PUBLISH_OUTCOME_UNKNOWN
    }

    public record Order(String id, String customer, long totalCents) {
    }

    public record PaymentResult(boolean approved, String reference) {
    }

    public record CheckoutResult(String orderId, OrderStatus status, String paymentReference, long totalCents) {
    }

    public interface PricingPolicy {
        long totalCents(OrderRequest request);
    }

    public interface PaymentGateway {
        PaymentResult charge(long totalCents);
    }

    public interface OrderRepository {
        void save(Order order);
    }

    public interface EventPublisher {
        void publish(Order order);
    }

    // B6 — Retry với cùng idempotencyKey sau khi đã CONFIRMED phải trả kết quả cũ và không charge lần hai.
    static final Boolean B6_CONFIRMED_RETRY_SKIPS_SECOND_CHARGE = true; // SOLUTION-VALUE

    private final PricingPolicy pricing;
    private final PaymentGateway payment;
    private final OrderRepository orders;
    private final EventPublisher events;
    private final Map<String, CheckoutResult> completedByKey = new HashMap<>();
    private int nextOrderNumber = 1;

    public OrderApplicationService(PricingPolicy pricing, PaymentGateway payment,
            OrderRepository orders, EventPublisher events) {
        this.pricing = Objects.requireNonNull(pricing);
        this.payment = Objects.requireNonNull(payment);
        this.orders = Objects.requireNonNull(orders);
        this.events = Objects.requireNonNull(events);
    }

    /**
     * Thực hiện luồng checkout qua 4 port tách biệt với xử lý lỗi theo đúng ranh giới ngoài.
     *
     * @param request yêu cầu đặt hàng (ném {@link IllegalArgumentException} nếu null)
     * @return kết quả {@link CheckoutResult} kèm {@code orderId}, {@code status}, {@code paymentReference}, {@code totalCents}
     */
    public CheckoutResult checkout(OrderRequest request) {
        // SOLUTION-BEGIN throw B2
        if (request == null) {
            throw new IllegalArgumentException("OrderRequest must not be null");
        }
        CheckoutResult existing = findConfirmedResult(request.idempotencyKey());
        if (existing != null) {
            return existing;
        }
        long total = pricing.totalCents(request);
        String id = "o-" + nextOrderNumber++;
        if (total > 100_000) {
            return new CheckoutResult(id, OrderStatus.PAYMENT_DECLINED, "", total);
        }
        PaymentResult charged = payment.charge(total);
        if (!charged.approved()) {
            return new CheckoutResult(id, OrderStatus.PAYMENT_DECLINED, charged.reference(), total);
        }
        Order order = new Order(id, request.customer(), total);
        try {
            orders.save(order);
        } catch (RuntimeException failure) {
            return new CheckoutResult(id, OrderStatus.SAVE_OUTCOME_UNKNOWN, charged.reference(), total);
        }
        try {
            events.publish(order);
        } catch (RuntimeException failure) {
            return new CheckoutResult(id, OrderStatus.PUBLISH_OUTCOME_UNKNOWN, charged.reference(), total);
        }
        CheckoutResult confirmed = new CheckoutResult(id, OrderStatus.CONFIRMED, charged.reference(), total);
        recordConfirmedResult(request.idempotencyKey(), confirmed);
        return confirmed;
        // SOLUTION-END
    }

    private CheckoutResult findConfirmedResult(String idempotencyKey) {
        // SOLUTION-BEGIN throw B6
        return completedByKey.get(idempotencyKey);
        // SOLUTION-END
    }

    private void recordConfirmedResult(String idempotencyKey, CheckoutResult result) {
        // SOLUTION-BEGIN throw B6
        if (result.status() == OrderStatus.CONFIRMED) {
            completedByKey.put(idempotencyKey, result);
        }
        // SOLUTION-END
    }
}

/* ANSWER B6:
 * SOLUTION-BEGIN
 * 1) Điểm commit cục bộ là thao tác save() thành công trong OrderRepository. Nếu save() ném lỗi
 *    (có thể do DB rớt kết nối sau khi đã commit), caller nhận SAVE_OUTCOME_UNKNOWN và phải kiểm tra
 *    trạng thái DB trước khi quyết định bước tiếp theo.
 * 2) PaymentGateway và Kafka là các hệ thống ngoài: @Transactional cục bộ của Spring/DB KHÔNG rollback
 *    được tiền đã trừ trên Stripe/ngân hàng. Vì vậy khi save lỗi sau charge, cần đối soát hoặc hoàn tiền
 *    tường minh (compensating action), tuyệt đối không nuốt lỗi hay retry mù gây trừ tiền hai lần.
 * 3) Retry an toàn dựa vào idempotencyKey ở cả cổng thanh toán lẫn application service (lưu kết quả
 *    CONFIRMED theo idempotencyKey để lần gọi trùng trả về kết quả cũ mà không gọi PaymentGateway lại).
 * 4) Để tránh PUBLISH_OUTCOME_UNKNOWN làm lệch giữa DB và Kafka, ghi Order và OutboxEvent trong cùng
 *    một transaction DB cục bộ (Transactional Outbox), rồi worker nền đọc outbox gửi sang broker theo
 *    cơ chế at-least-once kèm deduplication phía consumer.
 * SOLUTION-END
 */
