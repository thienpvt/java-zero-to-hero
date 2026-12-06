package phase07.d07_transactional_outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase07.support.Predictions.assertPrediction;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import phase07.d07_transactional_outbox.Ex01_OutboxRelayLab.CrashAfterAckOutcome;
import phase07.d07_transactional_outbox.Ex01_OutboxRelayLab.DualWriteFailure;
import phase07.support.DistributedContainers;

@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
@Timeout(90)
class Ex01_OutboxRelayLabTest {

    private static final String SCHEMA = """
            CREATE TABLE orders (
                order_id TEXT PRIMARY KEY,
                amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
                status TEXT NOT NULL
            );
            CREATE TABLE outbox_events (
                id UUID PRIMARY KEY,
                aggregate_id TEXT NOT NULL,
                event_type TEXT NOT NULL,
                payload TEXT NOT NULL,
                created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                published_at TIMESTAMPTZ
            );
            CREATE TABLE processed_events (
                event_id UUID PRIMARY KEY,
                processed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
            );
            """;

    private static String bootstrapServers;
    private DataSource ds;

    @BeforeAll
    static void startInfra() {
        DistributedContainers.postgresDataSource();
        bootstrapServers = DistributedContainers.kafkaBootstrapServers();
    }

    @BeforeEach
    void resetDb() throws SQLException {
        DistributedContainers.resetPostgres(SCHEMA, null);
        ds = DistributedContainers.postgresDataSource();
    }

    private static void createTopic(String topic) throws Exception {
        try (AdminClient admin = AdminClient.create(
                Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers))) {
            admin.createTopics(List.of(new NewTopic(topic, 1, (short) 1)))
                    .all()
                    .get(15, TimeUnit.SECONDS);
        }
    }

    private static KafkaProducer<String, String> newProducer() {
        return new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                ProducerConfig.ACKS_CONFIG, "all",
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true));
    }

    private static KafkaConsumer<String, String> newConsumer(String groupId) {
        return new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG, groupId,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName(),
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"));
    }

    @Test
    @DisplayName("Q1 dự đoán: lỗi nhất quán khi Dual-Write giữa DB và Kafka")
    void q01_prediction() {
        assertPrediction(
                "Q1_DUAL_WRITE_FAILURE_MODE",
                DualWriteFailure.DB_COMMITTED_BUT_KAFKA_MISSING_OR_ORPHAN_EVENT,
                Ex01_OutboxRelayLab.Q1_DUAL_WRITE_FAILURE_MODE,
                "Không có transaction chung giữa DB và Kafka nên crash tạo mất event hoặc event ma.");
    }

    @Test
    @DisplayName("Q2: createOrderWithOutbox ghi nguyên tử orders + outbox_events và rollback cả hai khi lỗi")
    void q02_createOrderAndOutboxAreAtomicInPostgres() throws SQLException {
        UUID ev1 = UUID.randomUUID();
        Ex01_OutboxRelayLab.createOrderWithOutbox(ds, "ord-1", 5_000, ev1, "{\"orderId\":\"ord-1\"}");

        // Cố tình tạo ord-2 nhưng tái sử dụng ev1 (PK outbox_events trùng) -> orders KHÔNG được giữ ord-2!
        assertThrows(SQLException.class, () ->
                Ex01_OutboxRelayLab.createOrderWithOutbox(ds, "ord-2", 6_000, ev1, "{\"orderId\":\"ord-2\"}"));

        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            ResultSet rsOrders = st.executeQuery("SELECT COUNT(*) FROM orders WHERE order_id = 'ord-2'");
            assertTrue(rsOrders.next());
            assertEquals(0, rsOrders.getInt(1), "Lỗi ghi outbox phải rollback luôn bảng orders.");

            ResultSet rsTotal = st.executeQuery("SELECT COUNT(*) FROM outbox_events");
            assertTrue(rsTotal.next());
            assertEquals(1, rsTotal.getInt(1));
        }
    }

    @Test
    @DisplayName("Q3: relayPendingEvents đẩy lên Kafka với header eventId và cập nhật published_at")
    void q03_relayPublishesToKafkaAndMarksPublishedAt() throws Exception {
        UUID evId = UUID.randomUUID();
        Ex01_OutboxRelayLab.createOrderWithOutbox(ds, "ord-30", 9_900, evId, "{\"orderId\":\"ord-30\"}");

        String topic = "outbox-relay-" + UUID.randomUUID();
        createTopic(topic);

        try (KafkaProducer<String, String> producer = newProducer()) {
            int relayed = Ex01_OutboxRelayLab.relayPendingEvents(ds, producer, topic, 10);
            assertEquals(1, relayed);
            int secondPass = Ex01_OutboxRelayLab.relayPendingEvents(ds, producer, topic, 10);
            assertEquals(0, secondPass, "Event đã đánh dấu published_at không được relay lại.");
        }

        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            ResultSet rs = st.executeQuery("SELECT published_at FROM outbox_events WHERE id = '" + evId + "'");
            assertTrue(rs.next());
            assertNotNull(rs.getTimestamp(1));
        }

        List<ConsumerRecord<String, String>> received = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = newConsumer("grp-" + UUID.randomUUID())) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 15_000;
            while (System.currentTimeMillis() < deadline && received.isEmpty()) {
                ConsumerRecords<String, String> batch = consumer.poll(Duration.ofMillis(400));
                batch.forEach(received::add);
            }
        }
        assertEquals(1, received.size());
        assertEquals("ord-30", received.get(0).key());
        assertEquals(evId.toString(), new String(
                received.get(0).headers().lastHeader(Ex01_OutboxRelayLab.HEADER_EVENT_ID).value(),
                StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Q4 dự đoán: hành vi khi relay crash sau broker ack nhưng trước UPDATE published_at")
    void q04_prediction() {
        assertPrediction(
                "Q4_CRASH_BEFORE_MARK_PUBLISHED",
                CrashAfterAckOutcome.REPUBLISH_CAUSING_AT_LEAST_ONCE_DUPLICATE,
                Ex01_OutboxRelayLab.Q4_CRASH_BEFORE_MARK_PUBLISHED,
                "published_at vẫn NULL nên relay gửi lại bản sao, tạo giao hàng at-least-once.");
    }

    @Test
    @DisplayName("Q5: consumeIdempotently qua processed_events chống trùng khi relay crash trước mark published_at")
    void q05_duplicateKafkaRedeliveryAfterRelayCrashProducesSingleSideEffect() throws Exception {
        UUID evId = UUID.randomUUID();
        Ex01_OutboxRelayLab.createOrderWithOutbox(ds, "ord-55", 12_000, evId, "{\"orderId\":\"ord-55\"}");

        String topic = "outbox-dup-" + UUID.randomUUID();
        createTopic(topic);

        // Lần 1: Relay publish lên Kafka thành công nhưng crash NGAY TRƯỚC khi UPDATE published_at!
        try (KafkaProducer<String, String> producer = newProducer()) {
            assertThrows(IllegalStateException.class, () -> Ex01_OutboxRelayLab.relayPendingEvents(
                    ds, producer, topic, 10, () -> {
                        throw new IllegalStateException("simulated-crash-before-mark");
                    }));
            // Lần 2: Relay khởi động lại, publish bản sao thứ 2 và mark published_at thành công
            int relayed = Ex01_OutboxRelayLab.relayPendingEvents(ds, producer, topic, 10);
            assertEquals(1, relayed);
        }

        List<ConsumerRecord<String, String>> records = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = newConsumer("grp-" + UUID.randomUUID())) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 15_000;
            while (System.currentTimeMillis() < deadline && records.size() < 2) {
                ConsumerRecords<String, String> batch = consumer.poll(Duration.ofMillis(400));
                batch.forEach(records::add);
            }
            assertEquals(2, records.size(), "Kafka phải chứa cả 2 bản ghi trùng do relay crash.");

            AtomicInteger sideEffects = new AtomicInteger();
            boolean firstApplied = Ex01_OutboxRelayLab.consumeIdempotently(
                    ds, records.get(0), v -> sideEffects.incrementAndGet());
            boolean secondApplied = Ex01_OutboxRelayLab.consumeIdempotently(
                    ds, records.get(1), v -> sideEffects.incrementAndGet());
            consumer.commitSync();

            assertTrue(firstApplied);
            assertFalse(secondApplied, "Bản tin trùng eventId phải bị processed_events chặn lại.");
            assertEquals(1, sideEffects.get());
        }
    }
}
