package phase04.d08_isolation;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import javax.sql.DataSource;

/**
 * Isolation — B8: hai connection đọc trước khi ghi hai hàng khác nhau.
 * <p>Nguồn: 04-database-persistence.md, mục 8. Cần trước: JDBC, transaction và MVCC.
 * Bắt đầu: điền các hằng dự đoán Q1–Q3, hoàn thành {@code run} và {@code reserve}; chạy {@code Ex01_IsolationAnomalyTest} trên PostgreSQL 18.
 * Debug: ghi snapshot, commit/SQLSTATE và đọc stock qua connection thứ ba.
 * Tài liệu: https://www.postgresql.org/docs/18/transaction-iso.html
 * Hoàn thành: tái hiện write skew, {@code SERIALIZABLE} hủy một transaction ({@code 40001}), invariant được bảo vệ.
 * <p>
 * Q1 [DỰ ĐOÁN + THÍ NGHIỆM] Dirty read khác non-repeatable read thế nào?
 * Bắt đầu: điền {@code Q1_POSTGRES_READ_UNCOMMITTED_SEES_DIRTY_WRITE} (thay {@code null}),
 * chạy {@code q01_prediction_noDirtyReadInPostgres} và {@code q01_q02_q03_snapshot_experimentRuns}, rồi viết ANSWER Q1.
 * Hoàn thành khi phân biệt dữ liệu chưa commit với hai lần đọc dữ liệu đã commit và chỉ rõ transaction nào commit giữa các lần đọc.
 * <p>
 * Q2 [DỰ ĐOÁN + THÍ NGHIỆM] {@code READ COMMITTED} cho snapshot ở phạm vi nào trong PostgreSQL?
 * Bắt đầu: điền {@code Q2_READ_COMMITTED_SECOND_SELECT_STOCK} và {@code Q2_REPEATABLE_READ_SECOND_SELECT_STOCK},
 * chạy {@code q02_prediction_readCommittedVsRepeatableRead}, rồi viết ANSWER Q2.
 * Hoàn thành khi phân biệt snapshot statement với snapshot transaction.
 * <p>
 * Q3 [DỰ ĐOÁN] Vì sao PostgreSQL {@code REPEATABLE READ} vẫn có thể có serialization anomaly?
 * Bắt đầu: điền {@code Q3_SERIALIZABLE_ABORT_SQLSTATE} (thay {@code null}), chạy {@code q03_prediction_serializableWriteSkewSqlState}
 * và {@code b08_writeSkewAndSerializable}, rồi viết ANSWER Q3.
 * Hoàn thành khi giải thích write skew dù đọc ổn định và không có phantom.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Vì sao test race dựa trên {@code sleep} không đáng tin?
 * Bắt đầu: viết ANSWER Q4, thay delay bằng gate có timeout.
 * Hoàn thành khi gate xác nhận cả hai đã đọc, không chờ peer đang cần lock của mình.
 * <p>
 * Q5 [CODE] Test cần assert invariant nào khi hai request mua cùng sản phẩm?
 * Bắt đầu: hoàn thành {@code reserve} và chạy {@code q05_sameProductConservesStock} với hai transaction riêng.
 * Hoàn thành khi lượng được chấp nhận cộng stock cuối bằng stock đầu, không oversell.
 */
public class Ex01_IsolationAnomaly {
    public enum IsolationLevel {
        READ_UNCOMMITTED(Connection.TRANSACTION_READ_UNCOMMITTED),
        READ_COMMITTED(Connection.TRANSACTION_READ_COMMITTED),
        REPEATABLE_READ(Connection.TRANSACTION_REPEATABLE_READ),
        SERIALIZABLE(Connection.TRANSACTION_SERIALIZABLE);
        final int jdbc;
        IsolationLevel(int jdbc) { this.jdbc = jdbc; }
    }
    public record Observation(List<String> events, boolean invariantHeld) {}

    // Q1 — Trong PostgreSQL, TRANSACTION_READ_UNCOMMITTED có thấy dữ liệu chưa commit của writer khác không?
    static final Boolean Q1_POSTGRES_READ_UNCOMMITTED_SEES_DIRTY_WRITE = null;

    // Q2 — Với stock ban đầu = 10 và Transaction B commit stock = 99 sau lần SELECT đầu của Transaction A:
    // lần SELECT thứ hai của Transaction A thấy bao nhiêu ở READ_COMMITTED và REPEATABLE_READ?
    static final Integer Q2_READ_COMMITTED_SECOND_SELECT_STOCK = null;
    static final Integer Q2_REPEATABLE_READ_SECOND_SELECT_STOCK = null;

    // Q3 — Mã SQLSTATE PostgreSQL ném ra khi SERIALIZABLE hủy một transaction để ngăn write skew?
    static final String Q3_SERIALIZABLE_ABORT_SQLSTATE = null;

    /**
     * Tái hiện write skew với hai worker dùng hai {@code Connection} độc lập ở mức {@code level.jdbc}.
     * <ul>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code ds == null || level == null}.</li>
     *   <li>Mỗi worker ({@code product = 1} và {@code 2}) mở transaction {@code autoCommit = false}, đặt
     *       {@code setTransactionIsolation(level.jdbc)} và {@code SET LOCAL lock_timeout='5s'}.</li>
     *   <li>Worker đọc {@code SELECT sum(stock) FROM products WHERE id IN (1,2)}, ghi event
     *       {@code "tx" + product + " read=" + total}, rồi đồng bộ tại {@code CyclicBarrier(2)} (timeout 5s)
     *       trước khi bất kỳ worker nào ghi.</li>
     *   <li>Nếu {@code total > 1}, worker chạy {@code UPDATE products SET stock=0 WHERE id=?} cho hàng riêng của mình,
     *       rồi {@code commit()} và ghi event {@code "tx" + product + " commit"}.</li>
     *   <li>Nếu PostgreSQL hủy transaction với {@code SQLSTATE = "40001"}, worker rollback và ghi event
     *       {@code "tx" + product + " SQLSTATE=" + e.getSQLState()} (không ném lỗi); lỗi SQL khác rollback và ném lại.</li>
     *   <li>Đọc lại tổng stock bằng connection thứ ba và trả về {@code Observation(List.copyOf(events), invariantHeld)}
     *       với invariant {@code stock(1) + stock(2) >= 1}.</li>
     * </ul>
     */
    static Observation run(DataSource ds, IsolationLevel level) throws SQLException {
        throw new UnsupportedOperationException("TODO B8");
    }

    /**
     * Giữ stock nguyên tử trên {@code Connection c} sẵn có bằng {@code UPDATE products SET stock=stock-? WHERE id=? AND stock>=?}.
     * <ul>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code c == null || productId < 1 || quantity < 1 || quantity > 1000}.</li>
     *   <li>Caller sở hữu vòng đời transaction trên {@code c} và tự gọi {@code commit}/{@code rollback}/đóng connection.</li>
     *   <li>Trả {@code true} nếu cập nhật đúng 1 hàng, {@code false} nếu thiếu tồn kho hoặc không tìm thấy product.</li>
     * </ul>
     */
    static boolean reserve(Connection c, long productId, int quantity) throws SQLException {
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

/* OBSERVATION B8 / ANSWER Q5:
 *
 */
