package phase07.d07_transactional_outbox;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import javax.sql.DataSource;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.internals.RecordHeader;

/**
 * Transactional Outbox — Bài 7: Local ACID Outbox, Relay {@code FOR UPDATE SKIP LOCKED} và Idempotent Consumer.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 7, câu 1–5.
 * Chạy trên PostgreSQL 18 thật và Apache Kafka KRaft thật qua {@code DistributedContainers}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code createOrderWithOutbox(ds, orderId, amountCents, eventId, payload)}:
 *     <ul>
 *       <li>Validate {@code ds != null}, {@code orderId} non-blank, {@code amountCents > 0}, {@code eventId != null}, {@code payload != null}.</li>
 *       <li>Trong 1 transaction PostgreSQL ({@code setAutoCommit(false)}):
 *           chèn {@code orders(order_id, amount_cents, status)} với {@code status = 'CONFIRMED'}
 *           và {@code outbox_events(id, aggregate_id, event_type, payload)} với {@code event_type = 'OrderConfirmed'}.
 *           Mọi lỗi đều rollback cả hai bảng (kèm {@code addSuppressed} nếu rollback lỗi).</li>
 *     </ul>
 *   </li>
 *   <li>{@code relayPendingEvents(ds, producer, topic, batchSize)} và overload có hook
 *       {@code relayPendingEvents(ds, producer, topic, batchSize, afterBrokerAckBeforeMark)}:
 *     <ul>
 *       <li>Validate {@code ds != null}, {@code producer != null}, {@code topic} non-blank, {@code batchSize >= 1}.</li>
 *       <li>Trong 1 transaction:
 *           {@code SELECT id, aggregate_id, event_type, payload FROM outbox_events WHERE published_at IS NULL ORDER BY created_at ASC, id ASC LIMIT ? FOR UPDATE SKIP LOCKED}.</li>
 *       <li>Publish từng event lên Kafka với key = {@code aggregate_id}, value = {@code payload},
 *           header {@code "eventId"} = {@code id.toString()} (UTF-8) và chờ {@code get(10, TimeUnit.SECONDS)}.</li>
 *       <li>Chạy {@code afterBrokerAckBeforeMark.run()} (nếu khác null) trước khi đánh dấu; nếu lỗi, rollback để giữ {@code published_at IS NULL}.</li>
 *       <li>Cập nhật {@code UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE id = ?} rồi commit; trả về số event đã publish.</li>
 *     </ul>
 *   </li>
 *   <li>{@code consumeIdempotently(ds, record, sideEffect)}:
 *     <ul>
 *       <li>Validate {@code ds != null}, {@code record != null}, {@code sideEffect != null}, và đọc header {@code "eventId"} dạng {@link UUID}.</li>
 *       <li>Trong 1 transaction PostgreSQL:
 *           {@code INSERT INTO processed_events(event_id) VALUES (?) ON CONFLICT (event_id) DO NOTHING}.
 *           Chỉ khi insert được 1 dòng mới gọi {@code sideEffect.accept(record.value())} rồi commit và trả {@code true};
 *           nếu đã tồn tại (0 dòng) thì commit và trả {@code false}.</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Tại sao mô hình Dual-Write (ghi DB rồi gọi Kafka trực tiếp) không thể đảm bảo nhất quán khi có crash hoặc lỗi mạng?
 *   Bắt đầu   : điền {@code Q1_DUAL_WRITE_FAILURE_MODE} bằng {@link DualWriteFailure}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và giải thích rõ hai kịch bản mất event hoặc ghost event.
 * <p>
 * Q2 [CODE] Outbox pattern đảm bảo hai thao tác nào luôn thành công hoặc thất bại cùng nhau?
 *   Bắt đầu   : cài {@code createOrderWithOutbox}.
 *   Kiểm chứng: chạy {@code q02_createOrderAndOutboxAreAtomicInPostgres} trên PostgreSQL thật và viết {@code ANSWER Q2}.
 *   Hoàn thành khi: lỗi chèn outbox (ví dụ trùng UUID) rollback sạch bảng {@code orders}.
 * <p>
 * Q3 [CODE] Vì sao polling relay dùng {@code FOR UPDATE SKIP LOCKED} thay vì {@code SELECT} thường khi chạy nhiều worker relay?
 *   Bắt đầu   : cài {@code relayPendingEvents}.
 *   Kiểm chứng: chạy {@code q03_relayPublishesToKafkaAndMarksPublishedAt} trên PostgreSQL + Kafka thật và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: event lên Kafka kèm header {@code eventId}, {@code published_at} khác null và lần chạy sau trả {@code 0}.
 * <p>
 * Q4 [DỰ ĐOÁN] Nếu relay gửi event lên Kafka xong nhưng sập ngay trước câu lệnh cập nhật {@code published_at}, điều gì xảy ra khi relay khởi động lại?
 *   Bắt đầu   : điền {@code Q4_CRASH_BEFORE_MARK_PUBLISHED} bằng {@link CrashAfterAckOutcome}.
 *   Kiểm chứng: chạy {@code q04_prediction} và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: test xanh và nêu rõ đây chính là ngữ nghĩa at-least-once của Outbox Relay.
 * <p>
 * Q5 [CODE] Bảng {@code processed_events(event_id PRIMARY KEY)} ở phía consumer giải quyết lỗ hổng nào của toàn bộ pipeline Outbox?
 *   Bắt đầu   : cài {@code consumeIdempotently}.
 *   Kiểm chứng: chạy {@code q05_duplicateKafkaRedeliveryAfterRelayCrashProducesSingleSideEffect} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: mô phỏng relay crash trước khi mark {@code published_at} gây gửi 2 bản tin lên Kafka nhưng {@code sideEffect} chỉ chạy 1 lần.
 */
public final class Ex01_OutboxRelayLab {

    public static final String HEADER_EVENT_ID = "eventId";

    public enum DualWriteFailure {
        KAFKA_PARTICIPATES_IN_POSTGRES_2PC,
        DB_COMMITTED_BUT_KAFKA_MISSING_OR_ORPHAN_EVENT,
        JVM_GARBAGE_COLLECTOR_ROLLS_BACK_DB
    }

    public enum CrashAfterAckOutcome {
        KAFKA_DELETES_ACKNOWLEDGED_RECORD,
        REPUBLISH_CAUSING_AT_LEAST_ONCE_DUPLICATE,
        POSTGRES_AUTO_FILLS_PUBLISHED_AT
    }

    // Q1 — Rủi ro nhất quán của mô hình Dual-Write.
    static final DualWriteFailure Q1_DUAL_WRITE_FAILURE_MODE = null;

    // Q4 — Điều gì xảy ra khi relay crash ngay sau broker ack nhưng trước UPDATE published_at.
    static final CrashAfterAckOutcome Q4_CRASH_BEFORE_MARK_PUBLISHED = null;

    private Ex01_OutboxRelayLab() {
    }

    public static void createOrderWithOutbox(
            DataSource ds,
            String orderId,
            long amountCents,
            UUID eventId,
            String payload) throws SQLException {
        throw new UnsupportedOperationException("TODO Q2");
    }

    public static int relayPendingEvents(
            DataSource ds,
            KafkaProducer<String, String> producer,
            String topic,
            int batchSize) throws SQLException {
        return relayPendingEvents(ds, producer, topic, batchSize, null);
    }

    public static int relayPendingEvents(
            DataSource ds,
            KafkaProducer<String, String> producer,
            String topic,
            int batchSize,
            Runnable afterBrokerAckBeforeMark) throws SQLException {
        throw new UnsupportedOperationException("TODO Q3");
    }

    public static boolean consumeIdempotently(
            DataSource ds,
            ConsumerRecord<String, String> record,
            Consumer<String> sideEffect) throws SQLException {
        throw new UnsupportedOperationException("TODO Q5");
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
