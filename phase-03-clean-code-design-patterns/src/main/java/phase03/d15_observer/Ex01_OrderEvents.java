package phase03.d15_observer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Observer — Bài 1: sự kiện đơn hàng, cô lập lỗi và unsubscribe an toàn
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 15 (Observer Pattern), câu 1–6.
 * Cần làm trước: d14_decorator.
 * Cách làm: làm lần lượt từng câu Q1–Q6; chạy test trong {@code Ex01_OrderEventsTest}
 * bằng nút ▶ (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 * <p>
 * Q1 [DỰ ĐOÁN] Observer giải quyết vấn đề gì?
 *   Bắt đầu   : điền {@code Q1_OBSERVER_PROBLEM} bằng một giá trị của {@code Problem}.
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q1} nêu publisher không phụ thuộc lớp cụ thể của subscriber.
 * <p>
 * Q2 [DỰ ĐOÁN] Observer khác message broker như Kafka thế nào?
 *   Bắt đầu   : điền {@code Q2_OBSERVER_VS_KAFKA} bằng một giá trị của {@code Difference}.
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} nêu Observer chạy trong process và mất khi process chết.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Nếu một listener fail hoặc tự unsubscribe khi đang publish thì chuyện gì xảy ra?
 *   Bắt đầu   : đọc {@code NaivePublisher} bên dưới (duyệt trực tiếp {@code ArrayList}, không snapshot,
 *               không {@code try-catch}). Điền hai dự đoán:
 *               {@code Q3_NAIVE_REMAINING_LISTENERS_ON_ERROR} (khi 3 listener đã đăng ký và listener 1
 *               ném {@code RuntimeException}, còn bao nhiêu listener phía sau nhận được event?) và
 *               {@code Q3_NAIVE_SELF_UNSUBSCRIBE_EXCEPTION} (tên lớp đơn giản của exception khi một
 *               one-shot listener gọi {@code naive.unsubscribe(this)} trong {@code onEvent}).
 *   Code      : cài {@code SafeOrderPublisher.publish(OrderPlacedEvent)}:
 *               1) Kiểm tra {@code event != null} (ném {@code NullPointerException} nếu null).
 *               2) Duyệt trên snapshot {@code List.copyOf(listeners)} theo đúng thứ tự đăng ký để listener
 *                  tự unsubscribe bên trong {@code onEvent} không gây {@code ConcurrentModificationException}.
 *               3) Bọc mỗi lời gọi {@code listener.onEvent(event)} trong {@code try-catch (RuntimeException)}:
 *                  mọi listener còn lại vẫn phải được gọi; giữ lỗi đầu tiên {@code first} và gắn các lỗi
 *                  tiếp theo qua {@code first.addSuppressed(ex)}.
 *               4) Sau khi gọi hết snapshot, nếu {@code first != null} thì {@code throw first}.
 *   Kiểm chứng: chạy {@code q03_naiveVsSafePrediction}, {@code q03_safePublisherIsolatesFailuresAndAttachesSuppressed}
 *               và {@code q03_safePublisherAllowsSelfUnsubscribe}.
 *   Hoàn thành khi: mọi test {@code q03_*} xanh và {@code ANSWER Q3} nêu rõ lý do dùng snapshot và cô lập lỗi.
 * <p>
 * Q4 [DỰ ĐOÁN] Observer synchronous ảnh hưởng latency như thế nào?
 *   Bắt đầu   : giả sử caller gọi {@code publish} trên cùng thread với 3 listener synchronous mất lần lượt
 *               120 ms, 250 ms và 80 ms. Điền {@code Q4_SYNC_TOTAL_LATENCY_MS} (tổng độ trễ tối thiểu
 *               tính bằng ms mà caller phải chờ trước khi {@code publish} trả về).
 *   Kiểm chứng: chạy {@code q04_prediction} và {@code q04_syncDeliveryRunsSequentiallyOnCallerThread}.
 *   Hoàn thành khi: các test {@code q04_*} xanh và {@code ANSWER Q4} nêu caller gánh tổng thời gian mọi listener.
 * <p>
 * Q5 [DỰ ĐOÁN] Event ordering có quan trọng không?
 *   Bắt đầu   : hai listener {@code A}, {@code B} đăng ký theo thứ tự đó; caller gọi {@code publish(e1)}
 *               rồi {@code publish(e2)} trên cùng thread. Điền {@code Q5_DELIVERY_ORDER_PRESERVED}
 *               (true nếu mỗi listener chắc chắn thấy {@code e1} trước {@code e2} và thứ tự gọi là {@code A} rồi {@code B}).
 *   Kiểm chứng: chạy {@code q05_prediction} và {@code q05_safePublisherPreservesRegistrationAndEventOrder}.
 *   Hoàn thành khi: các test {@code q05_*} xanh và {@code ANSWER Q5} nêu rõ ý nghĩa thứ tự khi chuyển sang async.
 * <p>
 * Q6 [CODE] Listener không được unregister gây vấn đề gì?
 *   Bắt đầu   : cài {@code SafeOrderPublisher.subscribe}, {@code unsubscribe} và {@code subscriberCount}:
 *               - {@code subscribe(OrderListener)}: ném {@code NullPointerException} nếu null; thêm vào cuối
 *                 danh sách để giữ thứ tự đăng ký.
 *               - {@code unsubscribe(OrderListener)}: trả {@code true} nếu tìm thấy và xóa khỏi danh sách,
 *                 {@code false} nếu listener null hoặc chưa đăng ký.
 *               - {@code subscriberCount()}: trả số listener đang đăng ký hiện tại.
 *   Kiểm chứng: chạy {@code q06_unsubscribeRemovesReferenceAndStopsNotifications}.
 *   Hoàn thành khi: test {@code q06_*} xanh và {@code ANSWER Q6} nêu publisher giữ tham chiếu gây memory leak.
 */
public class Ex01_OrderEvents {

    /** Vấn đề Observer giải quyết. */
    public enum Problem {
        FASTER_PUBLISH,
        PUBLISHER_DECOUPLED_FROM_CONCRETE_SUBSCRIBERS,
        PERSISTENT_DELIVERY
    }

    /** Khác biệt cốt lõi giữa Observer trong process và message broker như Kafka. */
    public enum Difference {
        SAME_GUARANTEES,
        IN_PROCESS_EPHEMERAL_VS_PERSISTENT_BROKER,
        KAFKA_IS_SYNCHRONOUS_ONLY
    }

    /**
     * Sự kiện đơn hàng đã đặt.
     *
     * @param orderId    mã đơn hàng (không null, không blank)
     * @param totalCents tổng tiền tính bằng cent (>= 0)
     */
    public record OrderPlacedEvent(String orderId, long totalCents) {
        public OrderPlacedEvent {
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("orderId must not be null or blank");
            }
            if (totalCents < 0) {
                throw new IllegalArgumentException("totalCents must be >= 0");
            }
        }
    }

    /** Hợp đồng listener nhận sự kiện {@link OrderPlacedEvent}. */
    public interface OrderListener {

        void onEvent(OrderPlacedEvent event);
    }

    // Q1 — Observer giải quyết vấn đề gì.
    static final Problem Q1_OBSERVER_PROBLEM = null;
    // Q2 — Observer khác message broker ở điểm nào.
    static final Difference Q2_OBSERVER_VS_KAFKA = null;
    // Q3a — 3 listener đăng ký vào NaivePublisher, listener 1 ném RuntimeException: bao nhiêu listener sau nhận được event?
    static final Integer Q3_NAIVE_REMAINING_LISTENERS_ON_ERROR = null;
    // Q3b — Tên lớp đơn giản (getSimpleName) của exception khi listener đầu gọi naive.unsubscribe(this) trong onEvent (với >= 3 listener).
    static final String Q3_NAIVE_SELF_UNSUBSCRIBE_EXCEPTION = null;
    // Q4 — Tổng độ trễ tối thiểu (ms) khi 3 listener synchronous tốn 120ms, 250ms, 80ms tuần tự.
    static final Long Q4_SYNC_TOTAL_LATENCY_MS = null;
    // Q5 — Listener thấy đúng thứ tự e1 rồi e2 và được gọi theo đúng thứ tự đăng ký A rồi B.
    static final Boolean Q5_DELIVERY_ORDER_PRESERVED = null;

    /**
     * Cho sẵn: bản ngây thơ để thí nghiệm cho Q3.
     * Duyệt trực tiếp {@code ArrayList}, không chụp snapshot và không bắt lỗi từng listener.
     */
    public static final class NaivePublisher {

        private final List<OrderListener> listeners = new ArrayList<>();

        public void subscribe(OrderListener listener) {
            listeners.add(Objects.requireNonNull(listener, "listener must not be null"));
        }

        public boolean unsubscribe(OrderListener listener) {
            return listeners.remove(listener);
        }

        public void publish(OrderPlacedEvent event) {
            Objects.requireNonNull(event, "event must not be null");
            for (OrderListener listener : listeners) {
                listener.onEvent(event);
            }
        }
    }

    /**
     * Publisher an toàn cho domain event trong process:
     * giữ nguyên thứ tự đăng ký, chụp snapshot trước khi duyệt để cho phép tự unsubscribe,
     * cô lập lỗi từng listener và gắn các lỗi sau vào lỗi đầu tiên qua {@code addSuppressed}.
     */
    public static final class SafeOrderPublisher {

        private final List<OrderListener> listeners = new ArrayList<>();

        /**
         * Đăng ký listener vào cuối danh sách.
         *
         * @param listener listener cần nhận sự kiện (không null)
         * @throws NullPointerException nếu {@code listener} là null
         */
        public void subscribe(OrderListener listener) {
            throw new UnsupportedOperationException("TODO Q6");
        }

        /**
         * Hủy đăng ký listener khỏi publisher để ngừng nhận sự kiện và tránh giữ tham chiếu thừa.
         *
         * @param listener listener cần hủy (nếu null hoặc không tồn tại thì trả {@code false})
         * @return {@code true} nếu đã xóa một đăng ký khỏi danh sách
         */
        public boolean unsubscribe(OrderListener listener) {
            throw new UnsupportedOperationException("TODO Q6");
        }

        /**
         * Trả về số lượng listener hiện đang đăng ký.
         *
         * @return số listener hiện tại
         */
        public int subscriberCount() {
            throw new UnsupportedOperationException("TODO Q6");
        }

        /**
         * Phát sự kiện tới toàn bộ listener theo thứ tự đăng ký tại thời điểm gọi {@code publish}.
         *
         * <p>Dùng snapshot {@code List.copyOf(listeners)} nên listener gọi {@code unsubscribe(this)}
         * ngay trong {@code onEvent} không gây {@code ConcurrentModificationException}. Mọi listener
         * trong snapshot đều được gọi dù có listener ném {@code RuntimeException}; lỗi đầu tiên được
         * giữ lại, các lỗi sau được gắn qua {@code first.addSuppressed(ex)} và ném sau cùng.
         *
         * @param event sự kiện đơn hàng (không null)
         * @throws NullPointerException nếu {@code event} là null
         * @throws RuntimeException     lỗi đầu tiên từ listener (kèm các lỗi sau dạng suppressed)
         */
        public void publish(OrderPlacedEvent event) {
            throw new UnsupportedOperationException("TODO Q3");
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

/* ANSWER Q6:
 *
 */
