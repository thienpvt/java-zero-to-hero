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
    static final OrderingScope Q1_ORDERING_SCOPE = null;

    // Q2 — Mọi record cùng orderId key có rơi vào cùng 1 partition với thứ tự tăng dần không?
    static final Boolean Q2_SAME_KEY_SAME_PARTITION = null;

    // Q3 — Rủi ro khi enable.auto.commit=true và consumer crash giữa batch.
    static final AutoCommitRisk Q3_AUTO_COMMIT_CRASH_RISK = null;

    private Ex01_KafkaProducerConsumerLab() {
    }

    public static void ensureTopic(String bootstrapServers, String topic, int partitions) {
        throw new UnsupportedOperationException("TODO Q5");
    }

    public static Map<String, Object> buildReliableProducerConfig(String bootstrapServers) {
        throw new UnsupportedOperationException("TODO Q2");
    }

    public static List<RecordMetadata> sendOrderedByKey(
            KafkaProducer<String, String> producer,
            String topic,
            String key,
            List<String> payloads) {
        throw new UnsupportedOperationException("TODO Q2");
    }

    public static Map<String, Object> buildManualCommitConsumerConfig(String bootstrapServers, String groupId) {
        throw new UnsupportedOperationException("TODO Q4");
    }

    public static int consumeBatchWithManualCommit(
            KafkaConsumer<String, String> consumer,
            Consumer<ConsumerRecord<String, String>> handler,
            Duration pollTimeout) {
        throw new UnsupportedOperationException("TODO Q4");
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
