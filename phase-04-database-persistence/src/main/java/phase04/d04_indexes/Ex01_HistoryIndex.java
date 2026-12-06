package phase04.d04_indexes;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

/**
 * Index và chi phí truy vấn — B4: thiết kế composite index, đọc catalog và đo chi phí ghi.
 * <p>Nguồn: 04-database-persistence.md, mục 4. Cần làm trước: B1–B3, B-tree và EXPLAIN.
 * Cách làm: điền hằng số dự đoán Q2, Q3, Q4; cài {@code indexDdl()} và
 * {@code listIndexNamesOnTable(DataSource, String)}; chạy {@code Ex01_HistoryIndexTest}
 * và điền {@code OBSERVATION Q5} cùng {@code ANSWER Q1..Q4}.
 * Hoàn thành khi toàn bộ test xanh trên PostgreSQL 18 và giải thích được bằng chứng plan/chi phí ghi.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Độ chọn lọc của cột ảnh hưởng quyết định dùng index thế nào?
 * Bắt đầu: viết {@code ANSWER Q1}; hoàn thành khi giải thích tỷ lệ hàng khớp và chi phí đọc heap page.
 * <p>
 * Q2 [DỰ ĐOÁN] Composite index {@code (a, b)} thường hữu ích cho điều kiện nào?
 * Bắt đầu: với composite index {@code (customer_id, created_at)} trên 20.000 dòng, điền
 * {@code Q2_PREFIX_WITH_LEADING_MATCHES} (liệu {@code WHERE customer_id = ? AND created_at >= ?}
 * có dùng index không) và {@code Q2_TRAILING_ONLY_MATCHES_PREFIX} (liệu {@code WHERE created_at >= ?}
 * không có cột đầu và chọn gần nửa bảng có dùng index đó không), sau đó hoàn thành {@code ANSWER Q2}.
 * <p>
 * Q3 [DỰ ĐOÁN] Vì sao index làm chậm một số thao tác ghi?
 * Bắt đầu: điền {@code Q3_INDEXES_UPDATED_ON_INSERT} (tổng số cấu trúc index trên bảng {@code orders}
 * mà PostgreSQL phải cập nhật khi {@code INSERT} nếu bảng có 1 PK index + 2 secondary B-tree index),
 * sau đó hoàn thành {@code ANSWER Q3}.
 * <p>
 * Q4 [DỰ ĐOÁN] Tại sao sequential scan đôi khi nhanh hơn index scan?
 * Bắt đầu: điền {@code Q4_TINY_TABLE_SCAN_NODE} (tên node scan mà PostgreSQL chọn trên bảng 3 dòng
 * dù đã có index và đã chạy {@code ANALYZE}: ví dụ {@code "Seq Scan"} hay {@code "Index Scan"}),
 * sau đó hoàn thành {@code ANSWER Q4}.
 * <p>
 * Q5 [THÍ NGHIỆM] Bằng chứng nào đủ để đề xuất index mới?
 * Bắt đầu: chạy {@code q05_experimentRuns} và {@code b04_catalogAndBoundedWriteObservation};
 * ghi {@code OBSERVATION Q5} với dataset, plan và chi phí ghi thực tế.
 */
public class Ex01_HistoryIndex {

    // Q2 — WHERE customer_id = ? AND created_at >= ? khớp leftmost prefix của (customer_id, created_at).
    static final Boolean Q2_PREFIX_WITH_LEADING_MATCHES = null;

    // Q2 — WHERE created_at >= ? bỏ qua cột đầu customer_id trên tập kết quả rộng không dùng prefix index này.
    static final Boolean Q2_TRAILING_ONLY_MATCHES_PREFIX = null;

    // Q3 — số index PostgreSQL phải cập nhật mỗi lần INSERT vào bảng có 1 PK + 2 secondary B-tree index.
    static final Integer Q3_INDEXES_UPDATED_ON_INSERT = null;

    // Q4 — tên scan node PostgreSQL chọn trên bảng nhỏ 3 dòng dù đã tạo index và ANALYZE.
    static final String Q4_TINY_TABLE_SCAN_NODE = null;

    /**
     * B4: Trả về câu lệnh DDL tạo composite B-tree index phục vụ truy vấn lịch sử đơn hàng:
     * {@code WHERE customer_id = ? ORDER BY created_at, id}.
     *
     * <p>Đặc tả chính xác bắt buộc:
     * {@code CREATE INDEX idx_orders_customer_created_id ON orders (customer_id, created_at, id)}
     *
     * @return câu lệnh {@code CREATE INDEX} đúng tên và đúng thứ tự cột trên bảng {@code orders}
     */
    static String indexDdl() {
        throw new UnsupportedOperationException("TODO B4");
    }

    /**
     * B4: Đọc danh sách tên các index hiện có của một bảng trong schema {@code public} từ catalog
     * {@code pg_indexes} ({@code WHERE schemaname = 'public' AND tablename = ? ORDER BY indexname}).
     *
     * @param ds nguồn kết nối PostgreSQL
     * @param tableName tên bảng cần tra cứu trong schema {@code public} (không null, không blank)
     * @return danh sách bất biến tên các index sắp xếp theo bảng chữ cái tăng dần
     * @throws IllegalArgumentException nếu {@code ds == null} hoặc {@code tableName == null || tableName.isBlank()}
     * @throws IllegalStateException bọc {@link SQLException} nếu truy vấn catalog thất bại
     */
    static List<String> listIndexNamesOnTable(DataSource ds, String tableName) {
        throw new UnsupportedOperationException("TODO B4");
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

/* OBSERVATION Q5:
 * Dataset/plan/rows/time trước và sau: ____________________
 * Chi phí ghi và giới hạn kết luận: ____________________
 *
 */
