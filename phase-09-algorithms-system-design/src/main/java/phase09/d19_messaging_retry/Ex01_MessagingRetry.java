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

    static final Integer Q1_PUBLISH_COUNT_AFTER_RELAY_CRASH_BEFORE_ACK = 2; // SOLUTION-VALUE
    static final Integer Q4_BUSINESS_EFFECTS_WITH_IDEMPOTENT_CONSUMER = 1; // SOLUTION-VALUE

    record EventMessage(String eventId, String orderId) {
        EventMessage {
            // SOLUTION-BEGIN throw B1
            if (eventId == null || eventId.isBlank() || orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("eventId and orderId must be non-blank");
            }
            // SOLUTION-END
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
            // SOLUTION-BEGIN throw B1
            if (orderId == null || orderId.isBlank() || eventId == null || eventId.isBlank()) {
                throw new IllegalArgumentException("orderId and eventId must be non-blank");
            }
            if (committedOrders.contains(orderId) || outboxEventIds.contains(eventId)) {
                throw new IllegalStateException("Duplicate orderId or eventId in transaction");
            }
            committedOrders.add(orderId);
            outboxEventIds.add(eventId);
            outbox.add(new OutboxEntry(new EventMessage(eventId, orderId)));
            // SOLUTION-END
        }

        int relayPending(boolean crashBeforeMarkingSent) {
            // SOLUTION-BEGIN throw B1
            int published = 0;
            for (OutboxEntry entry : outbox) {
                if (!entry.sent) {
                    brokerDeliveries.add(entry.message);
                    published++;
                    if (!crashBeforeMarkingSent) {
                        entry.sent = true;
                    }
                }
            }
            return published;
            // SOLUTION-END
        }

        boolean consumeIdempotent(EventMessage msg) {
            // SOLUTION-BEGIN throw B1
            Objects.requireNonNull(msg, "msg");
            if (processedEventIds.add(msg.eventId())) {
                businessEffectCount++;
                return true;
            }
            return false;
            // SOLUTION-END
        }

        List<EventMessage> brokerDeliveries() {
            // SOLUTION-BEGIN throw B1
            return List.copyOf(brokerDeliveries);
            // SOLUTION-END
        }

        int businessEffectCount() {
            // SOLUTION-BEGIN throw B1
            return businessEffectCount;
            // SOLUTION-END
        }

        int pendingOutboxCount() {
            // SOLUTION-BEGIN throw B1
            int count = 0;
            for (OutboxEntry entry : outbox) {
                if (!entry.sent) {
                    count++;
                }
            }
            return count;
            // SOLUTION-END
        }
    }

    static long computeBackoffMillis(int attempt, long baseMs, long capMs, boolean retryableError) {
        // SOLUTION-BEGIN throw B1
        if (baseMs <= 0 || capMs < baseMs) {
            throw new IllegalArgumentException("Require 0 < baseMs <= capMs");
        }
        if (!retryableError || attempt < 1) {
            return -1L;
        }
        int shift = attempt - 1;
        if (shift >= 62) {
            return capMs;
        }
        long factor = 1L << shift;
        if (baseMs > capMs / factor) {
            return capMs;
        }
        return baseMs * factor;
        // SOLUTION-END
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
 * SOLUTION-BEGIN
 * Consumer có thể commit effect rồi mất ACK; broker redeliver vì không biết lần trước đã hoàn tất.
 * Relay cũng có thể publish thành công rồi crash trước ghi sent. Dùng event ID/idempotency key;
 * ghi dedup và business effect cùng transaction, retention phù hợp replay, không ACK trước commit.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Outbox ghi state nghiệp vụ và event trong cùng DB transaction, tránh DB commit nhưng publish bị mất
 * hoặc publish dù DB rollback. Relay gửi sau commit; vẫn có lag, duplicate và cần xử lý backlog.
 * Không tự làm consumer/payment idempotent, không tạo ACID transaction xuyên DB/broker/provider.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Retry vô hạn giữ tài nguyên, phình backlog, khuếch đại overload và nhân side effect nếu thiếu idempotency.
 * Chỉ retry lỗi tạm thời, giới hạn attempt/deadline theo budget, exponential backoff có cap/jitter;
 * lỗi validation/auth không retry. DLQ có owner, alert, sửa nguyên nhân và replay kiểm soát.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Không. Delivery guarantee có scope broker/transaction cụ thể, không bảo đảm effect ngoài scope chỉ xảy ra một lần.
 * External payment có thể thành công trước timeout; gọi lại cần provider idempotency key và reconciliation.
 * DB consumer cần unique dedup key cùng transaction; retention và compensation phải theo nghiệp vụ.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * synchronized/ReentrantLock chỉ chia sẻ state trong một JVM; instance khác giữ lock khác nên vẫn tranh chấp stock.
 * Data owner dùng conditional update stock >= quantity, version check hoặc row lock trong DB transaction;
 * unique order/idempotency constraint chặn duplicate. Không dựa vào local lock để giữ invariant phân tán.
 * SOLUTION-END
 */
/* MODEL B1:
 * SOLUTION-BEGIN
 * Ví dụ giả định: API authorize/validate, unique order key; transaction conditional reserve inventory + order + outbox.
 * Commit là điểm xác nhận durable order; relay publish event ID, crash trước sent flag có thể publish lại.
 * Consumer transaction insert unique event ID + effect rồi ACK; duplicate đọc trạng thái đã xử lý, không nhân effect.
 * Payment dùng key ổn định và pending state/reconcile, không hứa rollback payment bằng DB rollback.
 * Policy minh họa cần xác minh SLO: tối đa 3 attempt trong deadline 5s, backoff cap 1s có jitter;
 * không retry validation/auth, queue bounded, đo oldest message age và depth, alert theo budget.
 * DLQ do operator sở hữu; replay cùng ID sau sửa nguyên nhân. Shared DB constraint/transaction giữ stock giữa JVM.
 * Đây là design model, chưa có broker/app thật để đo backlog hoặc failure; người đọc review các crash timeline.
 * SOLUTION-END
 */
