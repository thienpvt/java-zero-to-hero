package phase07.d03_kafka_fundamentals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase07.support.Predictions.assertPrediction;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import phase07.d03_kafka_fundamentals.Ex01_KafkaProducerConsumerLab.AutoCommitRisk;
import phase07.d03_kafka_fundamentals.Ex01_KafkaProducerConsumerLab.OrderingScope;
import phase07.support.DistributedContainers;

@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
@Timeout(90)
class Ex01_KafkaProducerConsumerLabTest {

    private static String bootstrapServers;

    @BeforeAll
    static void initKafka() {
        bootstrapServers = DistributedContainers.kafkaBootstrapServers();
    }

    private static void createFixtureTopic(String topic, int partitions) throws Exception {
        try (AdminClient admin = AdminClient.create(
                Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers))) {
            admin.createTopics(List.of(new NewTopic(topic, partitions, (short) 1)))
                    .all()
                    .get(15, TimeUnit.SECONDS);
        }
    }

    @Test
    @DisplayName("Q1 dự đoán: phạm vi đảm bảo thứ tự của Kafka")
    void q01_prediction() {
        assertPrediction(
                "Q1_ORDERING_SCOPE",
                OrderingScope.PER_PARTITION_ONLY,
                Ex01_KafkaProducerConsumerLab.Q1_ORDERING_SCOPE,
                "Kafka chỉ giữ thứ tự nghiêm ngặt trong phạm vi từng partition.");
    }

    @Test
    @DisplayName("Q2 dự đoán + code: producer acks=all + idempotence giữ mọi sự kiện cùng orderId trong một partition")
    void q02_predictionAndOrderedKeyRouting() throws Exception {
        String topic = "orders-ordered-" + UUID.randomUUID();
        createFixtureTopic(topic, 3);

        Map<String, Object> producerCfg = Ex01_KafkaProducerConsumerLab.buildReliableProducerConfig(bootstrapServers);
        assertEquals("all", producerCfg.get(ProducerConfig.ACKS_CONFIG));
        assertEquals(Boolean.TRUE, producerCfg.get(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG));

        try (KafkaProducer<String, String> producer = new KafkaProducer<>(producerCfg)) {
            List<RecordMetadata> metas = Ex01_KafkaProducerConsumerLab.sendOrderedByKey(
                    producer, topic, "order-100", List.of("CREATED", "PAID", "SHIPPED"));
            assertEquals(3, metas.size());
            Set<Integer> partitions = new HashSet<>();
            for (RecordMetadata m : metas) {
                partitions.add(m.partition());
            }
            assertPrediction(
                    "Q2_SAME_KEY_SAME_PARTITION",
                    partitions.size() == 1,
                    Ex01_KafkaProducerConsumerLab.Q2_SAME_KEY_SAME_PARTITION,
                    "Cùng record key đi qua default partitioner luôn rơi vào cùng 1 partition.");
            assertTrue(metas.get(0).offset() < metas.get(1).offset());
            assertTrue(metas.get(1).offset() < metas.get(2).offset());
        }

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_KafkaProducerConsumerLab.buildReliableProducerConfig(" "));
    }

    @Test
    @DisplayName("Q3 dự đoán: rủi ro mất message khi enable.auto.commit=true")
    void q03_prediction() {
        assertPrediction(
                "Q3_AUTO_COMMIT_CRASH_RISK",
                AutoCommitRisk.MESSAGE_LOSS_IF_CRASH_BEFORE_PROCESS_ENDS,
                Ex01_KafkaProducerConsumerLab.Q3_AUTO_COMMIT_CRASH_RISK,
                "Auto-commit chạy nền trước khi batch xử lý xong sẽ bỏ sót record khi restart.");
    }

    @Test
    @DisplayName("Q4: manual offset commit không commit khi batch lỗi nên consumer kế tiếp replay lại được")
    void q04_manualCommitReplaysAfterProcessingFailure() throws Exception {
        String topic = "orders-manual-commit-" + UUID.randomUUID();
        String groupId = "grp-" + UUID.randomUUID();
        createFixtureTopic(topic, 1);

        Map<String, Object> producerCfg = Ex01_KafkaProducerConsumerLab.buildReliableProducerConfig(bootstrapServers);
        try (KafkaProducer<String, String> producer = new KafkaProducer<>(producerCfg)) {
            Ex01_KafkaProducerConsumerLab.sendOrderedByKey(
                    producer, topic, "order-1", List.of("ev-1", "ev-2", "ev-3"));
        }

        Map<String, Object> consumerCfg =
                Ex01_KafkaProducerConsumerLab.buildManualCommitConsumerConfig(bootstrapServers, groupId);
        assertEquals(Boolean.FALSE, consumerCfg.get(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG));

        // Consumer 1 poll batch nhưng crash ở ev-2 -> không được commitSync()
        try (KafkaConsumer<String, String> consumer1 = new KafkaConsumer<>(consumerCfg)) {
            consumer1.subscribe(List.of(topic));
            AtomicInteger seen = new AtomicInteger();
            long deadline = System.currentTimeMillis() + 15_000;
            boolean crashed = false;
            while (System.currentTimeMillis() < deadline && !crashed) {
                try {
                    Ex01_KafkaProducerConsumerLab.consumeBatchWithManualCommit(consumer1, rec -> {
                        if (seen.incrementAndGet() == 2) {
                            throw new IllegalStateException("simulated-worker-crash");
                        }
                    }, Duration.ofMillis(500));
                } catch (IllegalStateException expected) {
                    assertEquals("simulated-worker-crash", expected.getMessage());
                    crashed = true;
                }
            }
            assertTrue(crashed, "Consumer 1 phải nhận được batch và crash ở record thứ 2.");
        }

        // Consumer 2 cùng groupId mở lại phải nhận đủ cả 3 record từ offset 0, rồi commit sạch
        List<String> replayed = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer2 = new KafkaConsumer<>(consumerCfg)) {
            consumer2.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 15_000;
            while (System.currentTimeMillis() < deadline && replayed.size() < 3) {
                Ex01_KafkaProducerConsumerLab.consumeBatchWithManualCommit(
                        consumer2, rec -> replayed.add(rec.value()), Duration.ofMillis(500));
            }
            assertEquals(List.of("ev-1", "ev-2", "ev-3"), replayed);
            int extra = Ex01_KafkaProducerConsumerLab.consumeBatchWithManualCommit(
                    consumer2, rec -> replayed.add(rec.value()), Duration.ofMillis(300));
            assertEquals(0, extra);
        }

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_KafkaProducerConsumerLab.buildManualCommitConsumerConfig(bootstrapServers, ""));
    }

    @Test
    @DisplayName("Q5: AdminClient tạo topic 3 partition và phân phối nhiều key")
    void q05_adminCreatesMultiPartitionTopicAndDeliversAllKeys() throws Exception {
        String topic = "orders-admin-" + UUID.randomUUID();
        Ex01_KafkaProducerConsumerLab.ensureTopic(bootstrapServers, topic, 3);
        // Gọi lại lần 2 phải idempotent (không ném TopicExistsException)
        Ex01_KafkaProducerConsumerLab.ensureTopic(bootstrapServers, topic, 3);

        try (AdminClient admin = AdminClient.create(
                Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers))) {
            int partitionCount = admin.describeTopics(List.of(topic))
                    .allTopicNames()
                    .get(10, TimeUnit.SECONDS)
                    .get(topic)
                    .partitions()
                    .size();
            assertEquals(3, partitionCount);
        }

        Map<String, Object> producerCfg = Ex01_KafkaProducerConsumerLab.buildReliableProducerConfig(bootstrapServers);
        Set<Integer> usedPartitions = new HashSet<>();
        try (KafkaProducer<String, String> producer = new KafkaProducer<>(producerCfg)) {
            for (int i = 1; i <= 12; i++) {
                List<RecordMetadata> metas = Ex01_KafkaProducerConsumerLab.sendOrderedByKey(
                        producer, topic, "order-k-" + i, List.of("CREATED"));
                usedPartitions.add(metas.get(0).partition());
            }
        }
        assertFalse(usedPartitions.isEmpty());
        assertTrue(usedPartitions.size() > 1, "Nhiều key khác nhau phân bổ qua hơn 1 partition.");

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_KafkaProducerConsumerLab.ensureTopic(bootstrapServers, topic, 0));
    }
}
