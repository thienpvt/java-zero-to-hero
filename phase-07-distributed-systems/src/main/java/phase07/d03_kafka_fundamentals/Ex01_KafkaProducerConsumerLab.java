package phase07.d03_kafka_fundamentals;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;

/**
 * Kafka Fundamentals — Bài 3: Partition Ordering, Idempotent Producer và Manual Offset Commit.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 3, câu 1–5.
 * Chạy trên Apache Kafka KRaft thật qua {@code DistributedContainers.kafkaBootstrapServers()}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code ensureTopic(bootstrapServers, topic, partitions)}:
 *       validate {@code bootstrapServers} và {@code topic} non-blank, {@code partitions >= 1}.
 *       Dùng {@link AdminClient} tạo {@link NewTopic} với {@code replicationFactor = (short) 1};
 *       nếu topic đã tồn tại ({@link TopicExistsException}) thì bỏ qua an toàn.</li>
 *   <li>{@code buildReliableProducerConfig(bootstrapServers)}:
 *       validate {@code bootstrapServers} non-blank; trả {@link Map} chứa
 *       {@link ProducerConfig#BOOTSTRAP_SERVERS_CONFIG}, {@link ProducerConfig#KEY_SERIALIZER_CLASS_CONFIG}
 *       ({@link StringSerializer}), {@link ProducerConfig#VALUE_SERIALIZER_CLASS_CONFIG} ({@link StringSerializer}),
 *       {@link ProducerConfig#ACKS_CONFIG} = {@code "all"}, và
 *       {@link ProducerConfig#ENABLE_IDEMPOTENCE_CONFIG} = {@code true}.</li>
 *   <li>{@code sendOrderedByKey(producer, topic, key, payloads)}:
 *       validate non-null/non-blank và {@code payloads != null && !payloads.isEmpty()}, phần tử không null;
 *       gửi tuần tự từng {@link ProducerRecord} với cùng {@code key}, chờ {@code get(10, TimeUnit.SECONDS)}
 *       và trả về danh sách {@link RecordMetadata} bất biến theo đúng thứ tự gửi.</li>
 *   <li>{@code buildManualCommitConsumerConfig(bootstrapServers, groupId)}:
 *       validate non-blank; trả {@link Map} chứa {@link ConsumerConfig#BOOTSTRAP_SERVERS_CONFIG},
 *       {@link ConsumerConfig#GROUP_ID_CONFIG}, {@link StringDeserializer} cho key/value,
 *       {@link ConsumerConfig#ENABLE_AUTO_COMMIT_CONFIG} = {@code false}, và
 *       {@link ConsumerConfig#AUTO_OFFSET_RESET_CONFIG} = {@code "earliest"}.</li>
 *   <li>{@code consumeBatchWithManualCommit(consumer, handler, pollTimeout)}:
 *       validate tham số ({@code pollTimeout != null && !pollTimeout.isNegative()});
 *       gọi {@code consumer.poll(pollTimeout)}; nếu rỗng trả {@code 0}; duyệt toàn bộ record qua
 *       {@code handler.accept(record)} và CHỈ gọi {@code consumer.commitSync()} sau khi cả batch xử lý thành công.
 *       Nếu {@code handler} ném exception thì không commit và ném lại lỗi.</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Kafka đảm bảo thứ tự message ở phạm vi toàn topic hay từng partition?
 *   Bắt đầu   : điền {@code Q1_ORDERING_SCOPE} bằng giá trị của {@link OrderingScope}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và nêu rõ lý do thiết kế append-only partition.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Làm thế nào để mọi sự kiện của cùng một {@code orderId} giữ đúng thứ tự nhân quả khi topic có 3 partition?
 *   Bắt đầu   : điền {@code Q2_SAME_KEY_SAME_PARTITION} (true nếu mọi record cùng key mặc định rơi vào cùng partition)
 *               và cài {@code buildReliableProducerConfig} + {@code sendOrderedByKey}.
 *   Kiểm chứng: chạy {@code q02_predictionAndOrderedKeyRouting}.
 *   Hoàn thành khi: mọi sự kiện cùng {@code orderId} có cùng {@code RecordMetadata.partition()} và offset tăng dần.
 * <p>
 * Q3 [DỰ ĐOÁN] Rủi ro lớn nhất của {@code enable.auto.commit=true} khi consumer crash giữa batch đang xử lý là gì?
 *   Bắt đầu   : điền {@code Q3_AUTO_COMMIT_CRASH_RISK} bằng {@link AutoCommitRisk}.
 *   Kiểm chứng: chạy {@code q03_prediction} và hoàn thành {@code ANSWER Q3}.
 *   Hoàn thành khi: test xanh và giải thích rõ tại sao auto-commit làm mất dữ liệu khi xử lý chưa xong.
 * <p>
 * Q4 [CODE] {@code acks=all}, {@code enable.idempotence=true} và manual commit phối hợp thế nào để tránh mất dữ liệu ở consumer?
 *   Bắt đầu   : cài {@code buildManualCommitConsumerConfig} và {@code consumeBatchWithManualCommit}.
 *   Kiểm chứng: chạy {@code q04_manualCommitReplaysAfterProcessingFailure} trên Kafka thật và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: batch lỗi giữa chừng không bị commit, consumer mới cùng {@code groupId} đọc lại trọn vẹn batch.
 * <p>
 * Q5 [CODE] Điều gì xảy ra nếu một consumer group có 4 consumer instance đọc từ một topic chỉ có 3 partition?
 *   Bắt đầu   : cài {@code ensureTopic(bootstrapServers, topic, partitions)} tạo topic 3 partition qua {@link AdminClient}.
 *   Kiểm chứng: chạy {@code q05_adminCreatesMultiPartitionTopicAndDeliversAllKeys} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: topic có đúng 3 partition và {@code ANSWER Q5} giải thích consumer thứ 4 sẽ ở trạng thái idle.
 */
public final class Ex01_KafkaProducerConsumerLab {

    public enum OrderingScope {
        GLOBAL_ACROSS_ALL_PARTITIONS,
        PER_PARTITION_ONLY,
        NO_ORDERING_GUARANTEE
    }

    public enum AutoCommitRisk {
        ZERO_RISK_BECAUSE_KAFKA_ROLLS_BACK,
        MESSAGE_LOSS_IF_CRASH_BEFORE_PROCESS_ENDS,
        ONLY_DUPLICATES_NEVER_LOSS
    }

    // Q1 — Phạm vi đảm bảo thứ tự của Kafka.
    static final OrderingScope Q1_ORDERING_SCOPE = OrderingScope.PER_PARTITION_ONLY; // SOLUTION-VALUE

    // Q2 — Mọi record cùng orderId key có rơi vào cùng 1 partition với thứ tự tăng dần không?
    static final Boolean Q2_SAME_KEY_SAME_PARTITION = true; // SOLUTION-VALUE

    // Q3 — Rủi ro khi enable.auto.commit=true và consumer crash giữa batch.
    static final AutoCommitRisk Q3_AUTO_COMMIT_CRASH_RISK = AutoCommitRisk.MESSAGE_LOSS_IF_CRASH_BEFORE_PROCESS_ENDS; // SOLUTION-VALUE

    private Ex01_KafkaProducerConsumerLab() {
    }

    public static void ensureTopic(String bootstrapServers, String topic, int partitions) {
        // SOLUTION-BEGIN throw Q5
        if (bootstrapServers == null || bootstrapServers.isBlank()) {
            throw new IllegalArgumentException("bootstrapServers must not be blank");
        }
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("topic must not be blank");
        }
        if (partitions < 1) {
            throw new IllegalArgumentException("partitions must be >= 1");
        }
        Map<String, Object> adminProps = Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        try (AdminClient admin = AdminClient.create(adminProps)) {
            admin.createTopics(List.of(new NewTopic(topic, partitions, (short) 1)))
                    .all()
                    .get(15, TimeUnit.SECONDS);
        } catch (ExecutionException ee) {
            if (!(ee.getCause() instanceof TopicExistsException)) {
                throw new IllegalStateException("Failed to create topic " + topic, ee);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted creating topic " + topic, ie);
        } catch (TimeoutException te) {
            throw new IllegalStateException("Timed out creating topic " + topic, te);
        }
        // SOLUTION-END
    }

    public static Map<String, Object> buildReliableProducerConfig(String bootstrapServers) {
        // SOLUTION-BEGIN throw Q2
        if (bootstrapServers == null || bootstrapServers.isBlank()) {
            throw new IllegalArgumentException("bootstrapServers must not be blank");
        }
        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        return config;
        // SOLUTION-END
    }

    public static List<RecordMetadata> sendOrderedByKey(
            KafkaProducer<String, String> producer,
            String topic,
            String key,
            List<String> payloads) {
        // SOLUTION-BEGIN throw Q2
        if (producer == null || topic == null || topic.isBlank() || key == null || key.isBlank()) {
            throw new IllegalArgumentException("producer, topic, key must be valid");
        }
        if (payloads == null || payloads.isEmpty()) {
            throw new IllegalArgumentException("payloads must not be null or empty");
        }
        List<RecordMetadata> result = new ArrayList<>(payloads.size());
        for (String payload : payloads) {
            if (payload == null) {
                throw new IllegalArgumentException("payload element must not be null");
            }
            try {
                RecordMetadata metadata = producer.send(new ProducerRecord<>(topic, key, payload))
                        .get(10, TimeUnit.SECONDS);
                result.add(metadata);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted sending Kafka record", ie);
            } catch (ExecutionException | TimeoutException ex) {
                throw new IllegalStateException("Failed sending Kafka record", ex);
            }
        }
        return List.copyOf(result);
        // SOLUTION-END
    }

    public static Map<String, Object> buildManualCommitConsumerConfig(String bootstrapServers, String groupId) {
        // SOLUTION-BEGIN throw Q4
        if (bootstrapServers == null || bootstrapServers.isBlank() || groupId == null || groupId.isBlank()) {
            throw new IllegalArgumentException("bootstrapServers and groupId must not be blank");
        }
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return config;
        // SOLUTION-END
    }

    public static int consumeBatchWithManualCommit(
            KafkaConsumer<String, String> consumer,
            Consumer<ConsumerRecord<String, String>> handler,
            Duration pollTimeout) {
        // SOLUTION-BEGIN throw Q4
        if (consumer == null || handler == null || pollTimeout == null || pollTimeout.isNegative()) {
            throw new IllegalArgumentException("consumer, handler, pollTimeout must be valid");
        }
        ConsumerRecords<String, String> records = consumer.poll(pollTimeout);
        if (records.isEmpty()) {
            return 0;
        }
        for (ConsumerRecord<String, String> record : records) {
            handler.accept(record);
        }
        consumer.commitSync();
        return records.count();
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Kafka chỉ đảm bảo thứ tự nghiêm ngặt bên trong từng partition vì mỗi partition là một log append-only
 * độc lập. Các partition khác nhau được ghi và tiêu thụ song song nên không có thứ tự toàn cục giữa
 * nhiều partition trong cùng một topic.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Dùng orderId làm message key để default partitioner băm nhất quán vào cùng một partition cho mọi sự kiện
 * của đơn hàng đó. Khi kết hợp acks=all và enable.idempotence=true, broker loại bỏ trùng lặp khi producer
 * retry mạng và giữ nguyên thứ tự ghi của cùng partition.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Với enable.auto.commit=true, consumer client tự động commit offset theo chu kỳ ở nền sau khi poll().
 * Nếu offset đã được auto-commit nhưng worker crash trước khi xử lý xong record trong batch, khi khởi động
 * lại consumer đọc từ offset mới và bỏ sót vĩnh viễn các record chưa xử lý xong.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * acks=all và enable.idempotence=true bảo vệ chiều ghi (producer -> broker ISR) khỏi mất dữ liệu và trùng
 * lặp do retry mạng, nhưng không thay thế cho xử lý an toàn ở consumer. Consumer phải tắt auto-commit,
 * xử lý xong nghiệp vụ rồi mới commitSync() và vẫn cần idempotent khi gặp redelivery do crash trước commit.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Mỗi partition tại một thời điểm chỉ gán cho tối đa một consumer trong cùng consumer group. Do đó nếu có
 * 4 consumer instance đọc từ topic 3 partition, chỉ 3 consumer nhận partition còn consumer thứ 4 ở trạng
 * thái nhàn rỗi (idle), không tăng throughput thêm trừ khi tăng số partition.
 * SOLUTION-END
 */
