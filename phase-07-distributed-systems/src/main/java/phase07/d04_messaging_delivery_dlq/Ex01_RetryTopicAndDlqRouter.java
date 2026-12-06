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
    static final DeliveryPattern Q1_PRACTICAL_DELIVERY_PATTERN = null;

    // Q2 — Hậu quả khi retry vô tận poison-pill ngay trên main topic.
    static final PoisonPillImpact Q2_POISON_PILL_IMPACT = null;

    // Q5 — Số lần chạy handler cho một poison-pill (non-retryable) khi maxAttempts = 3.
    static final Integer Q5_POISON_PILL_ATTEMPTS_BEFORE_DLQ = null;

    private Ex01_RetryTopicAndDlqRouter() {
    }

    public static FailureCategory classifyFailure(Throwable failure) {
        throw new UnsupportedOperationException("TODO Q3");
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
            throw new UnsupportedOperationException("TODO Q4");
        }

        public BrokerMessage replayFromDlq(BrokerMessage dlqMessage, String targetTopic) {
            throw new UnsupportedOperationException("TODO Q5");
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
