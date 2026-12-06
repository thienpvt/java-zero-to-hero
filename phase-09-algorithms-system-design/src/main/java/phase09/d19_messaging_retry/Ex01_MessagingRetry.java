package phase09.d19_messaging_retry;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Messaging, retry và failure handling.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 19, câu 1–5 và Bài thực hành.
 * Cần làm trước: transaction/invariant order/inventory, idempotency và nhiều instance.
 * Cách làm: điền ANSWER Q1–Q5, điền dự đoán Q1/Q4 và cài {@link OutboxAndConsumerSimulator}
 * cùng {@link #computeBackoffMillis(int, long, long, boolean)} cho B1; chạy {@code Ex01_MessagingRetryTest}.
 * <p>
 * Lưu ý: {@link OutboxAndConsumerSimulator} là mô hình in-memory tất định minh họa crash giữa
 * publish và đánh dấu outbox, duplicate delivery và idempotent consumer; đây không phải benchmark
 * broker hay payment provider thật.
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao consumer phải chấp nhận duplicate message?
 *   Bắt đầu: commit 1 order cùng outbox, cho relay chạy lần 1 với {@code crashBeforeMarkingSent = true}
 *            rồi relay chạy lại với {@code crashBeforeMarkingSent = false}. Tổng số message đẩy lên broker
 *            cho event đó là bao nhiêu? Điền {@code Q1_PUBLISH_COUNT_AFTER_RELAY_CRASH_BEFORE_ACK} (thay {@code null}).
 *   Tra cứu: at-least-once, redelivery và idempotent consumer.
 *   Hoàn thành khi: test Q1 xanh và ANSWER Q1 xác định duplicate và atomic business-effect boundary.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Outbox giải quyết dual-write nào và không giải quyết điều gì?
 *   Bắt đầu: cho DB commit thành công nhưng broker publish thất bại.
 *   Tra cứu: outbox transaction, relay và delivery semantics.
 *   Hoàn thành khi: ANSWER Q2 tách commit DB/outbox khỏi publish và duplicate consumer.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Retry vô hạn có thể gây hậu quả gì?
 *   Bắt đầu: dependency vẫn lỗi trong khi request mới tiếp tục đến.
 *   Tra cứu: retry budget, backoff/jitter, dead-letter và backpressure.
 *   Hoàn thành khi: ANSWER Q3 có giới hạn attempt/deadline và lỗi không retryable.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Exactly-once delivery có đồng nghĩa exactly-once business effect không?
 *   Bắt đầu: khi broker giao 2 bản sao cùng {@code eventId} tới {@code consumeIdempotent},
 *            bộ đếm hiệu ứng nghiệp vụ tăng mấy lần? Điền {@code Q4_BUSINESS_EFFECTS_WITH_IDEMPOTENT_CONSUMER} (thay {@code null}).
 *   Tra cứu: transaction scope, deduplication và idempotency retention.
 *   Hoàn thành khi: test Q4 xanh và ANSWER Q4 nêu boundary mà broker guarantee không bao phủ.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao local Java lock không bảo vệ inventory giữa nhiều instance?
 *   Bắt đầu: hai JVM giữ hai lock riêng và cùng đọc stock.
 *   Tra cứu: conditional DB update, row lock và optimistic version.
 *   Hoàn thành khi: ANSWER Q5 đặt invariant tại shared data owner/transaction.
 * <p>
 * B1 [CODE]: cài {@link OutboxAndConsumerSimulator} và {@link #computeBackoffMillis(int, long, long, boolean)}:
 *   <ul>
 *     <li>{@code commitOrderWithOutbox(orderId, eventId)}: từ chối blank hoặc trùng {@code orderId}/{@code eventId};
 *         ghi nguyên tử order và một bản ghi outbox {@code sent = false}.</li>
 *     <li>{@code relayPending(crashBeforeMarkingSent)}: với mỗi outbox chưa gửi, thêm {@link EventMessage}
 *         vào {@code brokerDeliveries}; nếu {@code crashBeforeMarkingSent == false} thì đánh dấu {@code sent = true},
 *         nếu {@code true} giữ nguyên {@code sent = false} để mô phỏng crash trước ACK/commit cờ. Trả về số bản ghi vừa publish.</li>
 *     <li>{@code consumeIdempotent(EventMessage)}: dùng {@code processedEventIds} chống trùng;
 *         chỉ tăng {@code businessEffectCount} và trả {@code true} ở lần đầu thấy {@code eventId}.</li>
 *     <li>{@code computeBackoffMillis(attempt, baseMs, capMs, retryableError)}:
 *         validate {@code baseMs > 0}, {@code capMs >= baseMs} ({@code IllegalArgumentException});
 *         nếu {@code !retryableError || attempt < 1} trả {@code -1L};
 *         ngược lại trả {@code min(capMs, baseMs * 2^(attempt - 1))} không bị overflow {@code long}.</li>
 *   </ul>
 */
class Ex01_MessagingRetry {

    static final Integer Q1_PUBLISH_COUNT_AFTER_RELAY_CRASH_BEFORE_ACK = null;
    static final Integer Q4_BUSINESS_EFFECTS_WITH_IDEMPOTENT_CONSUMER = null;

    record EventMessage(String eventId, String orderId) {
        EventMessage {
            throw new UnsupportedOperationException("TODO B1");
        }
    }

    static final class OutboxAndConsumerSimulator {

        private static final class OutboxEntry {
            final EventMessage message;
            boolean sent;

            OutboxEntry(EventMessage message) {
                this.message = message;
                this.sent = false;
            }
        }

        private final Set<String> committedOrders = new HashSet<>();
        private final Set<String> outboxEventIds = new HashSet<>();
        private final List<OutboxEntry> outbox = new ArrayList<>();
        private final List<EventMessage> brokerDeliveries = new ArrayList<>();
        private final Set<String> processedEventIds = new HashSet<>();
        private int businessEffectCount = 0;

        void commitOrderWithOutbox(String orderId, String eventId) {
            throw new UnsupportedOperationException("TODO B1");
        }

        int relayPending(boolean crashBeforeMarkingSent) {
            throw new UnsupportedOperationException("TODO B1");
        }

        boolean consumeIdempotent(EventMessage msg) {
            throw new UnsupportedOperationException("TODO B1");
        }

        List<EventMessage> brokerDeliveries() {
            throw new UnsupportedOperationException("TODO B1");
        }

        int businessEffectCount() {
            throw new UnsupportedOperationException("TODO B1");
        }

        int pendingOutboxCount() {
            throw new UnsupportedOperationException("TODO B1");
        }
    }

    static long computeBackoffMillis(int attempt, long baseMs, long capMs, boolean retryableError) {
        throw new UnsupportedOperationException("TODO B1");
    }

    static String eventFlowTemplate() {
        return "Order request and data owner:\nInventory invariant and transaction:\n"
                + "DB/outbox commit point:\nRelay publish and ACK/crash timeline:\n"
                + "Consumer duplicate and idempotency boundary/key/retention:\n"
                + "Timeout and retryable errors:\nRetry attempts/deadline/backoff/jitter:\n"
                + "Queue bounds/backpressure/backlog age/DLQ/replay:\n"
                + "Multiple-instance concurrency control:\nAssumptions and evidence still needed:\n";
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
/* MODEL B1:
 *
 */
