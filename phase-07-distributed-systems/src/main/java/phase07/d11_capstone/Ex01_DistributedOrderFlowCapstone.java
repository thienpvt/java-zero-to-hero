package phase07.d11_capstone;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.internals.RecordHeader;

/**
 * Capstone Distributed Order Flow — Redis + PostgreSQL + Apache Kafka End-to-End.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 11 (Capstone).
 * Thực hiện lần lượt 5 bước B1–B5 để bảo toàn tồn kho và nhất quán read-model qua cả retry từ client
 * lẫn redelivery từ Kafka.
 *
 * <p>Hợp đồng API 5 bước:
 * <ul>
 *   <li><b>B1 [BƯỚC 1]</b> {@code guardEdgeAndExecute(redis, rateKey, limit, windowMs, idempotencyKey, payloadHash, dbAction)}:
 *     <ul>
 *       <li>Validate tham số; chạy Lua script rate limiter nguyên tử trên {@code rateKey}
 *           (nếu vượt {@code limit} trong {@code windowMs} ném {@link RateLimitExceededException}).</li>
 *       <li>Khóa idempotency {@code "idem:" + idempotencyKey} bằng {@code SET ... NX PX 10000} với
 *           {@code "IN_PROGRESS:" + payloadHash}.</li>
 *       <li>Nếu đã {@code "DONE:"}: kiểm tra khớp {@code payloadHash} (lệch ném {@link IdempotencyConflictException});
 *           khớp trả {@link OrderAck} với {@code replayed = true}. Nếu đang {@code IN_PROGRESS} ném {@link IdempotencyConflictException}.</li>
 *       <li>Nếu thắng lock: gọi {@code dbAction.get()}, lưu {@code "DONE:" + payloadHash + "\n" + orderId + ":" + totalCents}
 *           với {@code PX 60000} và trả {@link OrderAck} ({@code replayed = false}). Nếu {@code dbAction} lỗi,
 *           nhả lock {@code IN_PROGRESS} bằng Lua CAS rồi ném lại lỗi.</li>
 *     </ul>
 *   </li>
 *   <li><b>B2 [BƯỚC 2]</b> {@code createOrderAndOutboxInPostgres(ds, orderId, customerId, productId, quantity, eventId)}:
 *     <ul>
 *       <li>Validate {@code ds != null}, chuỗi non-blank, {@code quantity > 0}, {@code eventId != null}.</li>
 *       <li>Trong 1 transaction PostgreSQL: trừ kho có điều kiện
 *           {@code UPDATE products SET stock = stock - ? WHERE product_id = ? AND stock >= ? RETURNING price_cents}
 *           (không có dòng trả về -> ném {@link InsufficientStockException}), tính {@code totalCents = priceCents * quantity},
 *           chèn {@code orders} ({@code status = 'CONFIRMED'}) và {@code outbox_events} ({@code event_type = 'OrderConfirmed'},
 *           {@code payload = orderId + "|" + customerId + "|" + productId + "|" + quantity + "|" + totalCents}).
 *           Mọi lỗi rollback toàn bộ transaction.</li>
 *     </ul>
 *   </li>
 *   <li><b>B3 [BƯỚC 3]</b> {@code relayOutboxToKafka(ds, producer, topic, batchSize, afterBrokerAckBeforeMark)}:
 *     <ul>
 *       <li>Trong 1 transaction: {@code SELECT id, aggregate_id, payload FROM outbox_events WHERE published_at IS NULL ORDER BY created_at ASC, id ASC LIMIT ? FOR UPDATE SKIP LOCKED}.</li>
 *       <li>Publish lên Kafka với key = {@code aggregate_id}, value = {@code payload}, header {@code "eventId"} = {@code id.toString()},
 *           chờ {@code get(10, TimeUnit.SECONDS)}; gọi {@code afterBrokerAckBeforeMark} (nếu khác null);
 *           cập nhật {@code published_at = CURRENT_TIMESTAMP} rồi commit.</li>
 *     </ul>
 *   </li>
 *   <li><b>B4 [BƯỚC 4]</b> {@code consumeAndProjectToRedis(ds, redis, consumer, pollTimeout)}:
 *     <ul>
 *       <li>Poll batch từ Kafka ({@code enable.auto.commit=false}). Với mỗi record đọc header {@code "eventId"} (UUID);
 *           trong 1 transaction PostgreSQL thực hiện {@code INSERT INTO processed_events(event_id) VALUES (?) ON CONFLICT (event_id) DO NOTHING}.</li>
 *       <li>Chỉ khi {@code inserted == 1}: cập nhật read-cache projection {@code redis.set("order:summary:" + record.key(), record.value(), SetArgs.Builder.px(60_000))}
 *           và tăng bộ đếm áp dụng. Cuối batch gọi {@code consumer.commitSync()} và trả về số event mới đã áp dụng.</li>
 *     </ul>
 *   </li>
 *   <li><b>B5 [BƯỚC 5]</b> {@code placeOrderEndToEnd(ds, redis, rateKey, limit, windowMs, req)}:
 *       kết hợp {@code guardEdgeAndExecute} (B1) bao quanh {@code createOrderAndOutboxInPostgres} (B2) với {@code payloadHash = req.payloadHash()}.</li>
 * </ul>
 */
public final class Ex01_DistributedOrderFlowCapstone {

    public static final String HEADER_EVENT_ID = "eventId";

    private static final String RATE_LIMIT_LUA =
            "local current = redis.call('incr', KEYS[1])\n"
                    + "if current == 1 then redis.call('pexpire', KEYS[1], ARGV[1]) end\n"
                    + "if current <= tonumber(ARGV[2]) then return 1 end\n"
                    + "return 0";

    private static final String RELEASE_IF_MATCH_LUA =
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";

    public static final class RateLimitExceededException extends RuntimeException {
        public RateLimitExceededException(String message) {
            super(message);
        }
    }

    public static final class IdempotencyConflictException extends RuntimeException {
        public IdempotencyConflictException(String message) {
            super(message);
        }
    }

    public static final class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(String message) {
            super(message);
        }
    }

    public record OrderRequest(
            String idempotencyKey,
            String orderId,
            String customerId,
            String productId,
            int quantity,
            UUID eventId) {

        public OrderRequest {
            if (idempotencyKey == null || idempotencyKey.isBlank()
                    || orderId == null || orderId.isBlank()
                    || customerId == null || customerId.isBlank()
                    || productId == null || productId.isBlank()
                    || quantity <= 0 || eventId == null) {
                throw new IllegalArgumentException("Invalid OrderRequest");
            }
        }

        public String payloadHash() {
            return customerId + ":" + productId + ":" + quantity;
        }
    }

    public record OrderAck(String orderId, long totalCents, boolean replayed) {
    }

    private Ex01_DistributedOrderFlowCapstone() {
    }

    public static OrderAck guardEdgeAndExecute(
            RedisCommands<String, String> redis,
            String rateKey,
            int limit,
            long windowMillis,
            String idempotencyKey,
            String payloadHash,
            Supplier<OrderAck> dbAction) {
        throw new UnsupportedOperationException("TODO B1");
    }

    public static OrderAck createOrderAndOutboxInPostgres(
            DataSource ds,
            String orderId,
            String customerId,
            String productId,
            int quantity,
            UUID eventId) throws SQLException {
        throw new UnsupportedOperationException("TODO B2");
    }

    public static int relayOutboxToKafka(
            DataSource ds,
            KafkaProducer<String, String> producer,
            String topic,
            int batchSize,
            Runnable afterBrokerAckBeforeMark) throws SQLException {
        throw new UnsupportedOperationException("TODO B3");
    }

    public static int consumeAndProjectToRedis(
            DataSource ds,
            RedisCommands<String, String> redis,
            KafkaConsumer<String, String> consumer,
            Duration pollTimeout) throws SQLException {
        throw new UnsupportedOperationException("TODO B4");
    }

    public static OrderAck placeOrderEndToEnd(
            DataSource ds,
            RedisCommands<String, String> redis,
            String rateKey,
            int limit,
            long windowMillis,
            OrderRequest request) {
        throw new UnsupportedOperationException("TODO B5");
    }
}
