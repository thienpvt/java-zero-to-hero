package phase07.d11_capstone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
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
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import phase07.d11_capstone.Ex01_DistributedOrderFlowCapstone.IdempotencyConflictException;
import phase07.d11_capstone.Ex01_DistributedOrderFlowCapstone.InsufficientStockException;
import phase07.d11_capstone.Ex01_DistributedOrderFlowCapstone.OrderAck;
import phase07.d11_capstone.Ex01_DistributedOrderFlowCapstone.OrderRequest;
import phase07.d11_capstone.Ex01_DistributedOrderFlowCapstone.RateLimitExceededException;
import phase07.support.DistributedContainers;

@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
@Timeout(90)
class Ex01_DistributedOrderFlowCapstoneTest {

    private static final String SCHEMA = """
            CREATE TABLE products (
                product_id TEXT PRIMARY KEY,
                price_cents BIGINT NOT NULL CHECK (price_cents > 0),
                stock INTEGER NOT NULL CHECK (stock >= 0)
            );
            CREATE TABLE orders (
                order_id TEXT PRIMARY KEY,
                customer_id TEXT NOT NULL,
                product_id TEXT NOT NULL REFERENCES products(product_id),
                quantity INTEGER NOT NULL CHECK (quantity > 0),
                total_cents BIGINT NOT NULL CHECK (total_cents > 0),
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

    private static final String SEED = """
            INSERT INTO products(product_id, price_cents, stock) VALUES ('sku-laptop', 150000, 5);
            """;

    private static RedisClient redisClient;
    private static StatefulRedisConnection<String, String> redisConn;
    private static String bootstrapServers;
    private RedisCommands<String, String> redis;
    private DataSource ds;

    @BeforeAll
    static void initInfra() {
        redisClient = RedisClient.create(DistributedContainers.redisUri());
        redisConn = redisClient.connect();
        DistributedContainers.postgresDataSource();
        bootstrapServers = DistributedContainers.kafkaBootstrapServers();
    }

    @AfterAll
    static void stopInfra() {
        if (redisConn != null) {
            redisConn.close();
        }
        if (redisClient != null) {
            redisClient.shutdown();
        }
    }

    @BeforeEach
    void resetAll() throws SQLException {
        redis = redisConn.sync();
        redis.flushall();
        DistributedContainers.resetPostgres(SCHEMA, SEED);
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
    @DisplayName("B1: Redis rate limiter + idempotency guard chặn vượt ngưỡng, replay và mismatch")
    void b01_edgeRateLimiterAndIdempotencyProtectDb() {
        AtomicInteger dbRuns = new AtomicInteger();

        OrderAck first = Ex01_DistributedOrderFlowCapstone.guardEdgeAndExecute(
                redis, "rl:cust-1", 3, 10_000, "k-1", "hash-1",
                () -> new OrderAck("ord-1", 100 * dbRuns.incrementAndGet(), false));
        assertFalse(first.replayed());
        assertEquals(100L, first.totalCents());

        OrderAck replay = Ex01_DistributedOrderFlowCapstone.guardEdgeAndExecute(
                redis, "rl:cust-1", 3, 10_000, "k-1", "hash-1",
                () -> new OrderAck("ord-1", 999 * dbRuns.incrementAndGet(), false));
        assertTrue(replay.replayed());
        assertEquals(100L, replay.totalCents());
        assertEquals(1, dbRuns.get());

        // Lượt 3 đổi payloadHash cùng key -> IdempotencyConflictException
        assertThrows(IdempotencyConflictException.class, () ->
                Ex01_DistributedOrderFlowCapstone.guardEdgeAndExecute(
                        redis, "rl:cust-1", 3, 10_000, "k-1", "hash-OTHER",
                        () -> new OrderAck("ord-1", 100, false)));

        // Lượt 4 vượt limit=3 -> RateLimitExceededException
        assertThrows(RateLimitExceededException.class, () ->
                Ex01_DistributedOrderFlowCapstone.guardEdgeAndExecute(
                        redis, "rl:cust-1", 3, 10_000, "k-2", "hash-2",
                        () -> new OrderAck("ord-2", 100, false)));
    }

    @Test
    @DisplayName("B2: PostgreSQL transaction trừ kho có điều kiện, ghi orders + outbox và rollback khi thiếu kho")
    void b02_postgresOrderAndOutboxRollbackOnInsufficientStock() throws SQLException {
        OrderAck ok = Ex01_DistributedOrderFlowCapstone.createOrderAndOutboxInPostgres(
                ds, "ord-1", "cust-1", "sku-laptop", 2, UUID.randomUUID());
        assertEquals(300_000L, ok.totalCents());

        // Còn stock=3, đặt 4 -> InsufficientStockException và không có order/outbox mới
        assertThrows(InsufficientStockException.class, () ->
                Ex01_DistributedOrderFlowCapstone.createOrderAndOutboxInPostgres(
                        ds, "ord-fail", "cust-1", "sku-laptop", 4, UUID.randomUUID()));

        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            ResultSet rsStock = st.executeQuery("SELECT stock FROM products WHERE product_id = 'sku-laptop'");
            assertTrue(rsStock.next());
            assertEquals(3, rsStock.getInt(1));

            ResultSet rsFail = st.executeQuery("SELECT COUNT(*) FROM orders WHERE order_id = 'ord-fail'");
            assertTrue(rsFail.next());
            assertEquals(0, rsFail.getInt(1));

            ResultSet rsOutbox = st.executeQuery("SELECT COUNT(*) FROM outbox_events");
            assertTrue(rsOutbox.next());
            assertEquals(1, rsOutbox.getInt(1));
        }
    }

    @Test
    @DisplayName("B3: Outbox relay gửi OrderConfirmed lên Kafka và cập nhật published_at")
    void b03_outboxRelayPublishesOrderConfirmedToKafka() throws Exception {
        UUID eventId = UUID.randomUUID();
        Ex01_DistributedOrderFlowCapstone.createOrderAndOutboxInPostgres(
                ds, "ord-3", "cust-3", "sku-laptop", 1, eventId);

        String topic = "capstone-orders-" + UUID.randomUUID();
        createTopic(topic);

        try (KafkaProducer<String, String> producer = newProducer()) {
            int relayed = Ex01_DistributedOrderFlowCapstone.relayOutboxToKafka(ds, producer, topic, 10, null);
            assertEquals(1, relayed);
            assertEquals(0, Ex01_DistributedOrderFlowCapstone.relayOutboxToKafka(ds, producer, topic, 10, null));
        }

        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            ResultSet rs = st.executeQuery("SELECT published_at FROM outbox_events WHERE id = '" + eventId + "'");
            assertTrue(rs.next());
            assertNotNull(rs.getTimestamp(1));
        }
    }

    @Test
    @DisplayName("B4: Consumer deduplicate qua processed_events và projection read-cache sang Redis")
    void b04_consumerDeduplicatesAndProjectsOrderSummaryToRedis() throws Exception {
        UUID eventId = UUID.randomUUID();
        Ex01_DistributedOrderFlowCapstone.createOrderAndOutboxInPostgres(
                ds, "ord-4", "cust-4", "sku-laptop", 2, eventId);

        String topic = "capstone-proj-" + UUID.randomUUID();
        createTopic(topic);

        try (KafkaProducer<String, String> producer = newProducer()) {
            // Crash trước mark -> gửi lần 1
            assertThrows(IllegalStateException.class, () ->
                    Ex01_DistributedOrderFlowCapstone.relayOutboxToKafka(ds, producer, topic, 10, () -> {
                        throw new IllegalStateException("crash-before-mark");
                    }));
            // Relay lại -> gửi lần 2 cùng eventId
            assertEquals(1, Ex01_DistributedOrderFlowCapstone.relayOutboxToKafka(ds, producer, topic, 10, null));
        }

        int totalApplied = 0;
        try (KafkaConsumer<String, String> consumer = newConsumer("grp-" + UUID.randomUUID())) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 15_000;
            while (System.currentTimeMillis() < deadline && totalApplied == 0) {
                totalApplied += Ex01_DistributedOrderFlowCapstone.consumeAndProjectToRedis(
                        ds, redis, consumer, Duration.ofMillis(500));
            }
            // Chờ thêm một lượt nữa phòng 2 record về ở 2 poll khác nhau
            totalApplied += Ex01_DistributedOrderFlowCapstone.consumeAndProjectToRedis(
                    ds, redis, consumer, Duration.ofMillis(500));
        }

        assertEquals(1, totalApplied, "Dù Kafka chứa 2 bản tin trùng eventId, projection chỉ áp dụng đúng 1 lần.");
        assertEquals("ord-4|cust-4|sku-laptop|2|300000", redis.get("order:summary:ord-4"));
    }

    @Test
    @DisplayName("B5: Luồng End-to-End giữ đúng tồn kho qua client retry và duplicate Kafka delivery")
    void b05_endToEndFlowPreservesStockUnderClientRetriesAndKafkaDuplicates() throws Exception {
        String topic = "capstone-e2e-" + UUID.randomUUID();
        createTopic(topic);

        OrderRequest req = new OrderRequest(
                "idem-e2e-1", "ord-e2e-1", "cust-99", "sku-laptop", 2, UUID.randomUUID());

        // 1. Client gửi lần 1 + retry ngay sau đó với cùng Idempotency-Key
        OrderAck first = Ex01_DistributedOrderFlowCapstone.placeOrderEndToEnd(
                ds, redis, "rl:cust-99", 5, 30_000, req);
        OrderAck retry = Ex01_DistributedOrderFlowCapstone.placeOrderEndToEnd(
                ds, redis, "rl:cust-99", 5, 30_000, req);
        assertFalse(first.replayed());
        assertTrue(retry.replayed());
        assertEquals(300_000L, retry.totalCents());

        // 2. Relay gặp crash sau ack ở lần 1 rồi phục hồi ở lần 2 -> Kafka có 2 bản tin trùng
        try (KafkaProducer<String, String> producer = newProducer()) {
            assertThrows(IllegalStateException.class, () ->
                    Ex01_DistributedOrderFlowCapstone.relayOutboxToKafka(ds, producer, topic, 10, () -> {
                        throw new IllegalStateException("relay-crash");
                    }));
            assertEquals(1, Ex01_DistributedOrderFlowCapstone.relayOutboxToKafka(ds, producer, topic, 10, null));
        }

        // 3. Consumer đọc từ Kafka, deduplicate và cập nhật projection Redis
        int applied = 0;
        try (KafkaConsumer<String, String> consumer = newConsumer("grp-" + UUID.randomUUID())) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 15_000;
            while (System.currentTimeMillis() < deadline && applied == 0) {
                applied += Ex01_DistributedOrderFlowCapstone.consumeAndProjectToRedis(
                        ds, redis, consumer, Duration.ofMillis(500));
            }
            applied += Ex01_DistributedOrderFlowCapstone.consumeAndProjectToRedis(
                    ds, redis, consumer, Duration.ofMillis(500));
        }

        assertEquals(1, applied);
        assertEquals("ord-e2e-1|cust-99|sku-laptop|2|300000", redis.get("order:summary:ord-e2e-1"));
        assertNull(redis.get("order:summary:missing"));

        // 4. Kiểm chứng toàn bộ bất biến DB: stock còn 3 (từ 5 trừ 2 đúng 1 lần), 1 order, 1 processed_events
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            ResultSet rsStock = st.executeQuery("SELECT stock FROM products WHERE product_id = 'sku-laptop'");
            assertTrue(rsStock.next());
            assertEquals(3, rsStock.getInt(1));

            ResultSet rsOrders = st.executeQuery("SELECT COUNT(*) FROM orders");
            assertTrue(rsOrders.next());
            assertEquals(1, rsOrders.getInt(1));

            ResultSet rsProcessed = st.executeQuery("SELECT COUNT(*) FROM processed_events");
            assertTrue(rsProcessed.next());
            assertEquals(1, rsProcessed.getInt(1));
        }
    }
}
