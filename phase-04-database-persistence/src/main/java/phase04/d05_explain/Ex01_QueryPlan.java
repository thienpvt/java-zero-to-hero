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
    static final Boolean Q1_PLAIN_EXPLAIN_HAS_ACTUAL_TIME = false; // SOLUTION-VALUE

    // Q1 — output của EXPLAIN ANALYZE có chứa "actual time=" hay không.
    static final Boolean Q1_ANALYZE_HAS_ACTUAL_TIME = true; // SOLUTION-VALUE

    // Q4 — số dòng tìm thấy cho customerName sau khi chạy EXPLAIN ANALYZE INSERT rồi ROLLBACK.
    static final Long Q4_COUNT_AFTER_ROLLBACK = 0L; // SOLUTION-VALUE

    // Q4 — số ID sequence bị bỏ qua (nhảy cóc) sau một lần EXPLAIN ANALYZE INSERT rồi ROLLBACK.
    static final Long Q4_SKIPPED_IDS_AFTER_ROLLBACK = 1L; // SOLUTION-VALUE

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
        // SOLUTION-BEGIN throw B5
        if (ds == null || customerId <= 0) {
            throw new IllegalArgumentException("DataSource và customer ID dương bắt buộc");
        }
        String sql = """
                EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)
                SELECT id, created_at, status FROM orders
                WHERE customer_id = ? ORDER BY created_at, id
                """;
        try (var c = ds.getConnection(); var s = c.prepareStatement(sql)) {
            s.setLong(1, customerId);
            s.setQueryTimeout(10);
            try (var r = s.executeQuery()) {
                var text = new StringBuilder();
                while (r.next()) {
                    text.append(r.getString(1)).append('\n');
                }
                return text.toString();
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Không thể đọc execution plan", failure);
        }
        // SOLUTION-END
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
        // SOLUTION-BEGIN throw Q4
        if (ds == null || customerName == null || customerName.isBlank()) {
            throw new IllegalArgumentException("DataSource không null và customerName không được rỗng");
        }
        try (var c = ds.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (var ps = c.prepareStatement("EXPLAIN ANALYZE INSERT INTO customers(name) VALUES (?)")) {
                    ps.setString(1, customerName);
                    try (var rs = ps.executeQuery()) {
                        while (rs.next()) {
                            // Đọc hết output EXPLAIN ANALYZE trước khi rollback.
                        }
                    }
                }
                c.rollback();
            } catch (SQLException failure) {
                try {
                    c.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
            c.setAutoCommit(true);

            long countAfterRollback;
            try (var countPs = c.prepareStatement("SELECT COUNT(*) FROM customers WHERE name = ?")) {
                countPs.setString(1, customerName);
                try (var rs = countPs.executeQuery()) {
                    rs.next();
                    countAfterRollback = rs.getLong(1);
                }
            }

            long nextGeneratedId;
            try (var insertPs = c.prepareStatement("INSERT INTO customers(name) VALUES (?) RETURNING id")) {
                insertPs.setString(1, customerName + "-after-rollback");
                try (var rs = insertPs.executeQuery()) {
                    rs.next();
                    nextGeneratedId = rs.getLong(1);
                }
            }
            return new ExplainMutationProbe(countAfterRollback, nextGeneratedId);
        } catch (SQLException failure) {
            throw new IllegalStateException("Không thể chạy thí nghiệm EXPLAIN ANALYZE INSERT", failure);
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * EXPLAIN chỉ lập kế hoạch và in cost cùng số hàng ước lượng; không thực thi truy vấn nên không có
 * actual time. EXPLAIN ANALYZE chạy thật câu lệnh và bổ sung actual time, actual rows và loops.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Cardinality ước lượng sai lệch lớn khiến planner chọn sai thuật toán join (ví dụ Nested Loop cho
 * tập lớn thay vì Hash Join), sai thứ tự join hoặc chọn nhầm Seq Scan/Index Scan.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * BUFFERS cho biết số page đọc từ shared buffers (hit), đọc từ OS/disk (read), dirtied và written.
 * Tuy nhiên shared read không tự đồng nghĩa physical disk I/O vì dữ liệu vẫn có thể nằm trong OS cache.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * EXPLAIN ANALYZE thực thi thực sự câu lệnh INSERT/UPDATE/DELETE, giữ lock, kích hoạt trigger và ghi
 * dữ liệu. Ngay cả khi bọc trong transaction rồi ROLLBACK, bộ đếm sequence (như identity ID) vẫn bị
 * tăng vĩnh viễn và không rollback theo, còn tác động bên ngoài DB thì không thể hoàn tác.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không. Planner cost chỉ là đơn vị tương đối ước lượng chi phí CPU/I/O, không phải millisecond thực tế.
 * Trạng thái warm/cold cache, concurrency, lock contention và phân bố dữ liệu thật quyết định latency.
 * SOLUTION-END
 */

/* B5 GHI CHÚ PLAN:
 * Node tốn kém/estimated và actual rows/buffers: ____________________
 * Lý do chọn thay đổi, giới hạn dataset và điều kiện kết luận đổi: ____________________
 * SOLUTION-BEGIN
 * So sánh hai plan cùng customer_id trước/sau khi tạo index (customer_id, created_at, id):
 * ghi nhận actual time, estimated/actual rows, loops và shared buffers hit/read; không dựa vào cost đơn lẻ.
 * SOLUTION-END
 */
