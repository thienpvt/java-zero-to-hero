package phase04.d05_explain;

import java.sql.SQLException;
import javax.sql.DataSource;

/**
 * Execution plan — B5: đọc EXPLAIN ANALYZE BUFFERS và chứng minh side effect khi ANALYZE câu lệnh ghi.
 * <p>Nguồn: 04-database-persistence.md, mục 5. Cần làm trước: B3–B4 và JDBC cơ bản.
 * Cách làm: điền hằng số dự đoán Q1, Q4; cài {@code explain(DataSource, long)} và
 * {@code probeExplainAnalyzeInsertThenRollback(DataSource, String)}; chạy {@code Ex01_QueryPlanTest}
 * trên PostgreSQL 18 disposable.
 * Hoàn thành khi toàn bộ test xanh, điền đầy đủ {@code ANSWER Q1..Q5} và {@code B5 GHI CHÚ PLAN}.
 * <p>
 * Q1 [DỰ ĐOÁN] {@code EXPLAIN} khác {@code EXPLAIN ANALYZE} ở điểm nào?
 * Bắt đầu: điền {@code Q1_PLAIN_EXPLAIN_HAS_ACTUAL_TIME} (liệu {@code EXPLAIN} thường có chứa
 * {@code "actual time="} không) và {@code Q1_ANALYZE_HAS_ACTUAL_TIME} (liệu {@code EXPLAIN ANALYZE}
 * có chứa {@code "actual time="} không), sau đó hoàn thành {@code ANSWER Q1}.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Vì sao actual rows lệch xa estimated rows có thể làm plan kém?
 * Bắt đầu: viết {@code ANSWER Q2}; hoàn thành khi nối được sai số cardinality với việc chọn join/scan kém.
 * <p>
 * Q3 [TỰ TRẢ LỜI] {@code BUFFERS} cung cấp loại bằng chứng nào?
 * Bắt đầu: viết {@code ANSWER Q3}; hoàn thành khi phân biệt shared hit/read và giới hạn của OS cache.
 * <p>
 * Q4 [DỰ ĐOÁN + CODE] Vì sao không được chạy {@code EXPLAIN ANALYZE} câu lệnh sửa dữ liệu tùy tiện?
 * Bắt đầu: điền {@code Q4_COUNT_AFTER_ROLLBACK} (số dòng tên khách hàng tìm thấy sau khi chạy
 * {@code EXPLAIN ANALYZE INSERT ...} rồi {@code ROLLBACK}) và {@code Q4_SKIPPED_IDS_AFTER_ROLLBACK}
 * (số ID sequence bị nhảy qua dù đã {@code ROLLBACK}), đồng thời cài
 * {@code probeExplainAnalyzeInsertThenRollback(DataSource, String)}, sau đó hoàn thành {@code ANSWER Q4}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Một plan có cost thấp hơn có luôn đồng nghĩa latency production thấp hơn không?
 * Bắt đầu: viết {@code ANSWER Q5}; hoàn thành khi nêu giới hạn của cost model và trạng thái cache/I/O.
 */
public class Ex01_QueryPlan {

    public record ExplainMutationProbe(long countAfterRollback, long nextGeneratedId) {}

    // Q1 — output của EXPLAIN (không có ANALYZE) có chứa "actual time=" hay không.
    static final Boolean Q1_PLAIN_EXPLAIN_HAS_ACTUAL_TIME = null;

    // Q1 — output của EXPLAIN ANALYZE có chứa "actual time=" hay không.
    static final Boolean Q1_ANALYZE_HAS_ACTUAL_TIME = null;

    // Q4 — số dòng tìm thấy cho customerName sau khi chạy EXPLAIN ANALYZE INSERT rồi ROLLBACK.
    static final Long Q4_COUNT_AFTER_ROLLBACK = null;

    // Q4 — số ID sequence bị bỏ qua (nhảy cóc) sau một lần EXPLAIN ANALYZE INSERT rồi ROLLBACK.
    static final Long Q4_SKIPPED_IDS_AFTER_ROLLBACK = null;

    /**
     * B5: Chạy {@code EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)} cho truy vấn lịch sử đơn hàng theo khách:
     * {@code SELECT id, created_at, status FROM orders WHERE customer_id = ? ORDER BY created_at, id}.
     *
     * <p>Quy tắc thực thi:
     * <ul>
     *   <li>Validate {@code ds != null} và {@code customerId > 0}, nếu sai ném {@link IllegalArgumentException}.</li>
     *   <li>Bind {@code customerId} bằng placeholder {@code ?} (đặt {@code queryTimeout} hợp lý, ví dụ 10s).</li>
     *   <li>Đọc từng dòng từ {@code ResultSet}, nối bằng ký tự xuống dòng {@code '\n'} sau mỗi dòng.</li>
     *   <li>Bọc mọi {@link SQLException} trong {@link IllegalStateException}.</li>
     * </ul>
     *
     * @param ds nguồn kết nối PostgreSQL
     * @param customerId id khách hàng (> 0)
     * @return toàn bộ văn bản execution plan từ PostgreSQL
     * @throws IllegalArgumentException nếu {@code ds == null} hoặc {@code customerId <= 0}
     * @throws IllegalStateException bọc {@link SQLException} nếu câu lệnh thất bại
     */
    static String explain(DataSource ds, long customerId) {
        throw new UnsupportedOperationException("TODO B5");
    }

    /**
     * Q4: Chứng minh {@code EXPLAIN ANALYZE INSERT} thực sự thực thi lệnh ghi và tiêu thụ sequence ID
     * ngay cả khi transaction gọi {@code ROLLBACK}.
     *
     * <p>Các bước bắt buộc:
     * <ol>
     *   <li>Validate {@code ds != null} và {@code customerName != null && !customerName.isBlank()}.</li>
     *   <li>Tắt auto-commit ({@code setAutoCommit(false)}), chạy
     *       {@code EXPLAIN ANALYZE INSERT INTO customers(name) VALUES (?)} với {@code customerName},
     *       đọc hết {@code ResultSet}, sau đó gọi {@code rollback()}.</li>
     *   <li>Bật lại auto-commit ({@code setAutoCommit(true)}), truy vấn
     *       {@code SELECT COUNT(*) FROM customers WHERE name = ?} để lấy {@code countAfterRollback}.</li>
     *   <li>Chèn một dòng thật {@code INSERT INTO customers(name) VALUES (?) RETURNING id} với tên
     *       {@code customerName + "-after-rollback"} để lấy {@code nextGeneratedId}.</li>
     *   <li>Trả về {@code new ExplainMutationProbe(countAfterRollback, nextGeneratedId)}.</li>
     * </ol>
     *
     * @param ds nguồn kết nối PostgreSQL
     * @param customerName tên khách hàng dùng thử nghiệm (không null, không blank)
     * @return {@link ExplainMutationProbe} chứa số dòng còn lại sau rollback và ID sinh kế tiếp
     * @throws IllegalArgumentException nếu {@code ds == null} hoặc {@code customerName == null || customerName.isBlank()}
     * @throws IllegalStateException bọc {@link SQLException} nếu thao tác SQL thất bại
     */
    static ExplainMutationProbe probeExplainAnalyzeInsertThenRollback(DataSource ds, String customerName) {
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

/* B5 GHI CHÚ PLAN:
 * Node tốn kém/estimated và actual rows/buffers: ____________________
 * Lý do chọn thay đổi, giới hạn dataset và điều kiện kết luận đổi: ____________________
 *
 */
