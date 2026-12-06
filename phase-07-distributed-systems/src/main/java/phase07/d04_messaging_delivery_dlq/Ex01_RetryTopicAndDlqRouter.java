package phase07.d04_messaging_delivery_dlq;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Delivery Semantics, Retry Topic & Dead-Letter Queue — Bài 4: Phân loại lỗi và định tuyến DLQ.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 4, câu 1–5. Thuần JVM deterministic (&lt; 10ms).
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@link BrokerMessage}: bản ghi bất biến gồm {@code id}, {@code topic}, {@code key}, {@code payload},
 *       {@code headers} (bản sao bất biến {@code Map.copyOf}). Validate {@code id}, {@code topic}, {@code payload}
 *       không null/blank (riêng {@code payload} không null).</li>
 *   <li>{@code classifyFailure(Throwable failure)}:
 *     <ul>
 *       <li>Validate {@code failure != null}.</li>
 *       <li>{@link NonRetryableMessageException}, {@link IllegalArgumentException}, {@link IllegalStateException}
 *           trả về {@link FailureCategory#NON_RETRYABLE}.</li>
 *       <li>{@link TransientProcessingException} trả về {@link FailureCategory#RETRYABLE}.</li>
 *       <li>Mọi lỗi chưa phân loại mặc định là {@link FailureCategory#RETRYABLE} để có giới hạn retry an toàn trước DLQ.</li>
 *     </ul>
 *   </li>
 *   <li>{@link RetryAndDlqRouter#process(BrokerMessage, MessageHandler)}:
 *     <ul>
 *       <li>{@code maxAttempts >= 1}, {@code mainTopic}, {@code retryTopic}, {@code dlqTopic} non-blank.</li>
 *       <li>Đọc số lần thử hiện tại từ header {@code "x-attempt-count"} (mặc định {@code 1} nếu thiếu/không hợp lệ &lt; 1).</li>
 *       <li>Nếu {@code handler.handle(msg)} thành công -> ghi {@code msg} vào {@code processed()} và trả {@link RouteOutcome#PROCESSED}.</li>
 *       <li>Nếu ném lỗi {@link FailureCategory#NON_RETRYABLE} -> đưa thẳng vào {@code dlqMessages()} với headers
 *           {@code x-original-topic}, {@code x-exception-type} ({@code ex.getClass().getSimpleName()}),
 *           {@code x-attempt-count} (chuỗi số nguyên lần thử hiện tại), {@code x-error-message}; trả {@link RouteOutcome#SENT_TO_DLQ}.</li>
 *       <li>Nếu ném lỗi {@link FailureCategory#RETRYABLE}:
 *         <ul>
 *           <li>Nếu {@code attempt < maxAttempts}: đẩy sang {@code retryMessages()} ở topic {@code retryTopic},
 *               cập nhật {@code x-attempt-count = String.valueOf(attempt + 1)} và giữ {@code x-original-topic};
 *               trả {@link RouteOutcome#SENT_TO_RETRY}.</li>
 *           <li>Nếu {@code attempt >= maxAttempts}: đẩy sang {@code dlqMessages()} ở topic {@code dlqTopic} với đủ 4 header chẩn đoán;
 *               trả {@link RouteOutcome#SENT_TO_DLQ}.</li>
 *         </ul>
 *       </li>
 *     </ul>
 *   </li>
 *   <li>{@link RetryAndDlqRouter#replayFromDlq(BrokerMessage, String)}:
 *       tạo bản tin mới đưa về {@code targetTopic} (nếu header {@code x-original-topic} có thì có thể dùng hoặc dùng {@code targetTopic}),
 *       xóa các header retry/lỗi cũ ({@code x-attempt-count}, {@code x-exception-type}, {@code x-error-message}, {@code x-original-topic})
 *       và đặt {@code x-replayed-from-dlq = "true"}.</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao nói end-to-end exactly-once qua HTTP/DB + Broker thực chất được thiết kế bằng at-least-once cộng idempotent consumer?
 *   Bắt đầu   : điền {@code Q1_PRACTICAL_DELIVERY_PATTERN} bằng {@link DeliveryPattern}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và giải thích giới hạn Kafka Transactions khi ra ngoài biên Kafka.
 * <p>
 * Q2 [DỰ ĐOÁN] Nếu một poison-pill message liên tục ném exception và không commit offset trên main topic thì hậu quả là gì?
 *   Bắt đầu   : điền {@code Q2_POISON_PILL_IMPACT} bằng {@link PoisonPillImpact}.
 *   Kiểm chứng: chạy {@code q02_prediction} và viết {@code ANSWER Q2}.
 *   Hoàn thành khi: test xanh và nêu rõ head-of-line blocking trên partition.
 * <p>
 * Q3 [CODE] Những loại lỗi nào nên đi thẳng vào DLQ mà không qua retry topic?
 *   Bắt đầu   : cài {@code classifyFailure(Throwable)}.
 *   Kiểm chứng: chạy {@code q03_classifyFailureSeparatesPoisonPillFromTransient} và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: lỗi schema/validation trả {@code NON_RETRYABLE}, lỗi tạm thời trả {@code RETRYABLE}.
 * <p>
 * Q4 [CODE] Những header chẩn đoán tối thiểu nào cần gắn kèm khi route một message vào DLQ?
 *   Bắt đầu   : cài {@link RetryAndDlqRouter#process(BrokerMessage, MessageHandler)}.
 *   Kiểm chứng: chạy {@code q04_routerSendsTransientToRetryAndExhaustedOrPoisonToDlq} và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: poison-pill đi thẳng DLQ ngay lần đầu, lỗi tạm thời đi retry tới {@code maxAttempts} rồi mới sang DLQ kèm đủ 4 header.
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Trước khi replay message từ DLQ về main topic, điều kiện tiên quyết nào phải được kiểm tra?
 *   Bắt đầu   : với {@code maxAttempts = 3}, một poison-pill ở {@code attempt = 1} chạy qua {@code process} sẽ thử tối đa bao nhiêu lần trước khi vào DLQ?
 *               Điền {@code Q5_POISON_PILL_ATTEMPTS_BEFORE_DLQ} và cài {@link RetryAndDlqRouter#replayFromDlq(BrokerMessage, String)}.
 *   Kiểm chứng: chạy {@code q05_predictionAndDlqReplayResetsDiagnosticHeaders} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: dự đoán đúng {@code 1}, bản tin replay reset sạch header chẩn đoán và gắn {@code x-replayed-from-dlq=true}.
 */
public final class Ex01_RetryTopicAndDlqRouter {

    public static final String HEADER_ORIGINAL_TOPIC = "x-original-topic";
    public static final String HEADER_EXCEPTION_TYPE = "x-exception-type";
    public static final String HEADER_ATTEMPT_COUNT = "x-attempt-count";
    public static final String HEADER_ERROR_MESSAGE = "x-error-message";
    public static final String HEADER_REPLAYED_FROM_DLQ = "x-replayed-from-dlq";

    public enum DeliveryPattern {
        AT_MOST_ONCE_DROP_ON_ERROR,
        AT_LEAST_ONCE_PLUS_IDEMPOTENT_CONSUMER,
        AUTO_COMMIT_EVERY_100MS
    }

    public enum PoisonPillImpact {
        AUTO_SKIPPED_BY_KAFKA,
        BLOCKS_PARTITION_AND_WASTES_RETRIES,
        AUTOMATICALLY_REPAIRED_BY_BROKER
    }

    public enum FailureCategory {
        RETRYABLE,
        NON_RETRYABLE
    }

    public enum RouteOutcome {
        PROCESSED,
        SENT_TO_RETRY,
        SENT_TO_DLQ
    }

    public static final class NonRetryableMessageException extends RuntimeException {
        public NonRetryableMessageException(String message) {
            super(message);
        }
    }

    public static final class TransientProcessingException extends RuntimeException {
        public TransientProcessingException(String message) {
            super(message);
        }
    }

    public record BrokerMessage(
            String id,
            String topic,
            String key,
            String payload,
            Map<String, String> headers) {

        public BrokerMessage {
            if (id == null || id.isBlank() || topic == null || topic.isBlank() || payload == null) {
                throw new IllegalArgumentException("id, topic, payload must be valid");
            }
            headers = headers == null ? Map.of() : Map.copyOf(headers);
        }
    }

    @FunctionalInterface
    public interface MessageHandler {
        void handle(BrokerMessage message);
    }

    // Q1 — Mẫu thiết kế thực tế thay cho ảo tưởng end-to-end exactly-once qua HTTP/DB + Broker.
    static final DeliveryPattern Q1_PRACTICAL_DELIVERY_PATTERN = DeliveryPattern.AT_LEAST_ONCE_PLUS_IDEMPOTENT_CONSUMER; // SOLUTION-VALUE

    // Q2 — Hậu quả khi retry vô tận poison-pill ngay trên main topic.
    static final PoisonPillImpact Q2_POISON_PILL_IMPACT = PoisonPillImpact.BLOCKS_PARTITION_AND_WASTES_RETRIES; // SOLUTION-VALUE

    // Q5 — Số lần chạy handler cho một poison-pill (non-retryable) khi maxAttempts = 3.
    static final Integer Q5_POISON_PILL_ATTEMPTS_BEFORE_DLQ = 1; // SOLUTION-VALUE

    private Ex01_RetryTopicAndDlqRouter() {
    }

    public static FailureCategory classifyFailure(Throwable failure) {
        // SOLUTION-BEGIN throw Q3
        if (failure == null) {
            throw new IllegalArgumentException("failure must not be null");
        }
        if (failure instanceof NonRetryableMessageException
                || failure instanceof IllegalArgumentException
                || failure instanceof IllegalStateException) {
            return FailureCategory.NON_RETRYABLE;
        }
        return FailureCategory.RETRYABLE;
        // SOLUTION-END
    }

    public static final class RetryAndDlqRouter {

        private final String mainTopic;
        private final String retryTopic;
        private final String dlqTopic;
        private final int maxAttempts;
        private final List<BrokerMessage> processed = new ArrayList<>();
        private final List<BrokerMessage> retryMessages = new ArrayList<>();
        private final List<BrokerMessage> dlqMessages = new ArrayList<>();

        public RetryAndDlqRouter(String mainTopic, String retryTopic, String dlqTopic, int maxAttempts) {
            if (mainTopic == null || mainTopic.isBlank()
                    || retryTopic == null || retryTopic.isBlank()
                    || dlqTopic == null || dlqTopic.isBlank()) {
                throw new IllegalArgumentException("topics must not be blank");
            }
            if (maxAttempts < 1) {
                throw new IllegalArgumentException("maxAttempts must be >= 1");
            }
            this.mainTopic = mainTopic;
            this.retryTopic = retryTopic;
            this.dlqTopic = dlqTopic;
            this.maxAttempts = maxAttempts;
        }

        public RouteOutcome process(BrokerMessage message, MessageHandler handler) {
            // SOLUTION-BEGIN throw Q4
            if (message == null || handler == null) {
                throw new IllegalArgumentException("message and handler must not be null");
            }
            int attempt = parseAttempt(message.headers().get(HEADER_ATTEMPT_COUNT));
            String originalTopic = message.headers().getOrDefault(HEADER_ORIGINAL_TOPIC, message.topic());
            try {
                handler.handle(message);
                processed.add(message);
                return RouteOutcome.PROCESSED;
            } catch (RuntimeException ex) {
                FailureCategory category = classifyFailure(ex);
                Map<String, String> nextHeaders = new LinkedHashMap<>(message.headers());
                nextHeaders.put(HEADER_ORIGINAL_TOPIC, originalTopic);
                if (category == FailureCategory.RETRYABLE && attempt < maxAttempts) {
                    nextHeaders.put(HEADER_ATTEMPT_COUNT, String.valueOf(attempt + 1));
                    retryMessages.add(new BrokerMessage(
                            message.id(), retryTopic, message.key(), message.payload(), nextHeaders));
                    return RouteOutcome.SENT_TO_RETRY;
                }
                nextHeaders.put(HEADER_ATTEMPT_COUNT, String.valueOf(attempt));
                nextHeaders.put(HEADER_EXCEPTION_TYPE, ex.getClass().getSimpleName());
                nextHeaders.put(HEADER_ERROR_MESSAGE, Objects.toString(ex.getMessage(), ""));
                dlqMessages.add(new BrokerMessage(
                        message.id(), dlqTopic, message.key(), message.payload(), nextHeaders));
                return RouteOutcome.SENT_TO_DLQ;
            }
            // SOLUTION-END
        }

        public BrokerMessage replayFromDlq(BrokerMessage dlqMessage, String targetTopic) {
            // SOLUTION-BEGIN throw Q5
            if (dlqMessage == null || targetTopic == null || targetTopic.isBlank()) {
                throw new IllegalArgumentException("dlqMessage and targetTopic must be valid");
            }
            Map<String, String> cleaned = new LinkedHashMap<>(dlqMessage.headers());
            cleaned.remove(HEADER_ATTEMPT_COUNT);
            cleaned.remove(HEADER_EXCEPTION_TYPE);
            cleaned.remove(HEADER_ERROR_MESSAGE);
            cleaned.remove(HEADER_ORIGINAL_TOPIC);
            cleaned.put(HEADER_REPLAYED_FROM_DLQ, "true");
            return new BrokerMessage(
                    dlqMessage.id(), targetTopic, dlqMessage.key(), dlqMessage.payload(), cleaned);
            // SOLUTION-END
        }

        public List<BrokerMessage> processed() {
            return List.copyOf(processed);
        }

        public List<BrokerMessage> retryMessages() {
            return List.copyOf(retryMessages);
        }

        public List<BrokerMessage> dlqMessages() {
            return List.copyOf(dlqMessages);
        }

        public String mainTopic() {
            return mainTopic;
        }

        private static int parseAttempt(String raw) {
            if (raw == null || raw.isBlank()) {
                return 1;
            }
            try {
                int parsed = Integer.parseInt(raw.trim());
                return Math.max(1, parsed);
            } catch (NumberFormatException ignored) {
                return 1;
            }
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Kafka Transactions chỉ đảm bảo atomic read-process-write khép kín bên trong cụm Kafka; khi consumer phải
 * ghi PostgreSQL hoặc gọi HTTP API ngoài, không có 2PC tự động bao trùm cả hai. Vì vậy kiến trúc thực tế
 * là at-least-once delivery kết hợp idempotent consumer để bỏ qua bản tin lặp.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Nếu giữ nguyên offset chưa commit và retry vô tận một bản tin hỏng ngay trên main topic, consumer bị
 * kẹt tại đúng offset đó và chặn toàn bộ các bản tin hợp lệ phía sau trong cùng partition (head-of-line
 * blocking), đồng thời đốt CPU/DB vô ích.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Các lỗi không thể tự khỏi khi thử lại như JSON/schema sai định dạng, thiếu field bắt buộc, hoặc vi phạm
 * rule nghiệp vụ tĩnh (NonRetryableMessageException, IllegalArgumentException) phải chuyển thẳng vào DLQ
 * ngay từ lần thất bại đầu tiên mà không đi qua retry topic.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Bản tin vào DLQ cần mang tối thiểu: x-original-topic để biết nguồn gốc khi replay, x-exception-type và
 * x-error-message để chẩn đoán nguyên nhân, và x-attempt-count để theo dõi đã thử qua bao nhiêu lần.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Trước khi replay từ DLQ về main topic, phải xác nhận nguyên nhân lỗi (bug code, schema, dữ liệu thiếu)
 * đã được khắc phục, kiểm tra tính idempotent của consumer (tránh xử lý đúp nếu một phần side effect đã
 * chạy) và reset x-attempt-count để không bị đẩy ngược lại DLQ ngay lập tức.
 * SOLUTION-END
 */
