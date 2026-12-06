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
    static final DualWriteFailure Q1_DUAL_WRITE_FAILURE_MODE = DualWriteFailure.DB_COMMITTED_BUT_KAFKA_MISSING_OR_ORPHAN_EVENT; // SOLUTION-VALUE

    // Q4 — Điều gì xảy ra khi relay crash ngay sau broker ack nhưng trước UPDATE published_at.
    static final CrashAfterAckOutcome Q4_CRASH_BEFORE_MARK_PUBLISHED = CrashAfterAckOutcome.REPUBLISH_CAUSING_AT_LEAST_ONCE_DUPLICATE; // SOLUTION-VALUE

    private Ex01_OutboxRelayLab() {
    }

    public static void createOrderWithOutbox(
            DataSource ds,
            String orderId,
            long amountCents,
            UUID eventId,
            String payload) throws SQLException {
        // SOLUTION-BEGIN throw Q2
        if (ds == null || orderId == null || orderId.isBlank()
                || amountCents <= 0 || eventId == null || payload == null) {
            throw new IllegalArgumentException("Invalid createOrderWithOutbox arguments");
        }
        try (Connection conn = ds.getConnection()) {
            boolean prevAuto = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement insOrder = conn.prepareStatement(
                        "INSERT INTO orders(order_id, amount_cents, status) VALUES (?, ?, 'CONFIRMED')")) {
                    insOrder.setString(1, orderId);
                    insOrder.setLong(2, amountCents);
                    insOrder.executeUpdate();
                }
                try (PreparedStatement insOutbox = conn.prepareStatement(
                        "INSERT INTO outbox_events(id, aggregate_id, event_type, payload) "
                                + "VALUES (?, ?, 'OrderConfirmed', ?)")) {
                    insOutbox.setObject(1, eventId);
                    insOutbox.setString(2, orderId);
                    insOutbox.setString(3, payload);
                    insOutbox.executeUpdate();
                }
                conn.commit();
            } catch (Throwable ex) {
                try {
                    conn.rollback();
                } catch (Throwable rbEx) {
                    ex.addSuppressed(rbEx);
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(prevAuto);
                } catch (SQLException ignored) {
                }
            }
        }
        // SOLUTION-END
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
        // SOLUTION-BEGIN throw Q3
        if (ds == null || producer == null || topic == null || topic.isBlank() || batchSize < 1) {
            throw new IllegalArgumentException("Invalid relayPendingEvents arguments");
        }
        record OutboxRow(UUID id, String aggregateId, String eventType, String payload) {
        }
        try (Connection conn = ds.getConnection()) {
            boolean prevAuto = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                List<OutboxRow> rows = new ArrayList<>();
                try (PreparedStatement sel = conn.prepareStatement(
                        "SELECT id, aggregate_id, event_type, payload FROM outbox_events "
                                + "WHERE published_at IS NULL ORDER BY created_at ASC, id ASC "
                                + "LIMIT ? FOR UPDATE SKIP LOCKED")) {
                    sel.setInt(1, batchSize);
                    try (ResultSet rs = sel.executeQuery()) {
                        while (rs.next()) {
                            rows.add(new OutboxRow(
                                    rs.getObject(1, UUID.class),
                                    rs.getString(2),
                                    rs.getString(3),
                                    rs.getString(4)));
                        }
                    }
                }
                for (OutboxRow row : rows) {
                    ProducerRecord<String, String> record = new ProducerRecord<>(topic, row.aggregateId(), row.payload());
                    record.headers().add(new RecordHeader(
                            HEADER_EVENT_ID, row.id().toString().getBytes(StandardCharsets.UTF_8)));
                    try {
                        producer.send(record).get(10, TimeUnit.SECONDS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Interrupted sending outbox event", ie);
                    } catch (ExecutionException | TimeoutException ex) {
                        throw new IllegalStateException("Failed sending outbox event", ex);
                    }
                }
                if (afterBrokerAckBeforeMark != null && !rows.isEmpty()) {
                    afterBrokerAckBeforeMark.run();
                }
                if (!rows.isEmpty()) {
                    try (PreparedStatement upd = conn.prepareStatement(
                            "UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                        for (OutboxRow row : rows) {
                            upd.setObject(1, row.id());
                            upd.addBatch();
                        }
                        upd.executeBatch();
                    }
                }
                conn.commit();
                return rows.size();
            } catch (Throwable ex) {
                try {
                    conn.rollback();
                } catch (Throwable rbEx) {
                    ex.addSuppressed(rbEx);
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(prevAuto);
                } catch (SQLException ignored) {
                }
            }
        }
        // SOLUTION-END
    }

    public static boolean consumeIdempotently(
            DataSource ds,
            ConsumerRecord<String, String> record,
            Consumer<String> sideEffect) throws SQLException {
        // SOLUTION-BEGIN throw Q5
        if (ds == null || record == null || sideEffect == null) {
            throw new IllegalArgumentException("ds, record, sideEffect must not be null");
        }
        Header eventIdHeader = record.headers().lastHeader(HEADER_EVENT_ID);
        if (eventIdHeader == null || eventIdHeader.value() == null) {
            throw new IllegalArgumentException("Missing eventId header on Kafka record");
        }
        UUID eventId = UUID.fromString(new String(eventIdHeader.value(), StandardCharsets.UTF_8));
        try (Connection conn = ds.getConnection()) {
            boolean prevAuto = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int inserted;
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO processed_events(event_id) VALUES (?) ON CONFLICT (event_id) DO NOTHING")) {
                    ins.setObject(1, eventId);
                    inserted = ins.executeUpdate();
                }
                if (inserted == 1) {
                    sideEffect.accept(record.value());
                }
                conn.commit();
                return inserted == 1;
            } catch (Throwable ex) {
                try {
                    conn.rollback();
                } catch (Throwable rbEx) {
                    ex.addSuppressed(rbEx);
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(prevAuto);
                } catch (SQLException ignored) {
                }
            }
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * PostgreSQL và Kafka là hai hệ thống độc lập không dùng chung một giao dịch ACID. Nếu ghi DB xong mới gọi
 * Kafka mà ứng dụng sập hoặc broker lỗi thì DB có đơn hàng nhưng mất event; nếu gửi Kafka trước khi commit
 * DB mà DB rollback thì tạo event ma cho đơn hàng chưa từng tồn tại.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Transactional Outbox gộp thao tác ghi dữ liệu nghiệp vụ (bảng orders) và ghi bản tin sự kiện (bảng
 * outbox_events) vào cùng một local PostgreSQL transaction. Nhờ ACID của DB, hai bảng luôn cùng commit
 * hoặc cùng rollback nguyên tử.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * FOR UPDATE SKIP LOCKED cho phép nhiều worker relay chạy song song mà không tranh chấp hoặc đọc trùng cùng
 * một batch dòng outbox: các dòng đang được worker A khóa sẽ bị worker B bỏ qua ngay thay vì chờ block.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Vì bản tin đã lên Kafka nhưng transaction cập nhật published_at chưa kịp commit (nên published_at vẫn
 * NULL), khi relay khởi động lại nó sẽ đọc lại dòng đó và publish một bản sao thứ hai. Vì vậy Outbox Relay
 * cung cấp bảo đảm giao hàng at-least-once chứ không phải exactly-once.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Bảng processed_events(event_id PRIMARY KEY) biến consumer thành idempotent: khi nhận bản tin lặp từ
 * relay hoặc Kafka rebalance, INSERT ... ON CONFLICT DO NOTHING chỉ cho phép đúng một lần chèn thành công
 * để thực thi side effect, các bản sao sau tự động bị bỏ qua an toàn.
 * SOLUTION-END
 */
