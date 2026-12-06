package phase04.d10_jdbc_transactions;

import java.math.BigDecimal;
import java.sql.BatchUpdateException;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;

/**
 * JDBC transaction và batch — B10: nhiều order items cùng commit hoặc rollback.
 * <p>Nguồn: 04-database-persistence.md, mục 10. Cần trước: JDBC và schema domain được cung cấp.
 * Bắt đầu: điền hằng dự đoán Q1/Q5, cài {@code insertItems}, chạy {@code Ex01_JdbcBatchTest} trên PostgreSQL 18.
 * Giá USD lấy từ {@code products} trong transaction bằng {@code BigDecimal}; caller chỉ cung cấp product và quantity.
 * B10 cố ý để DB CHECK/UNIQUE/FK từ chối member sai, không chấp nhận quantity ngoài 1–1000.
 * Hoàn thành khi counts đúng cho control hợp lệ và lỗi constraint sau member đầu rollback cả batch.
 * <p>
 * Q1 [DỰ ĐOÁN + THÍ NGHIỆM] Auto-commit làm mỗi câu lệnh có ranh giới transaction thế nào?
 * Bắt đầu: điền {@code Q1_AUTOCOMMIT_TRUE_REMAINING_ROWS} và {@code Q1_AUTOCOMMIT_FALSE_ROLLBACK_ROWS} (thay {@code null}),
 * chạy {@code q01_autoCommitPartialWriteVsExplicitTransaction}, và viết ANSWER Q1.
 * Hoàn thành khi phân biệt statement thành công trước lỗi với atomicity toàn nghiệp vụ.
 * <p>
 * Q2 [CODE] Khi nào cần rollback trong {@code catch} và lỗi rollback cần được xử lý ra sao?
 * Bắt đầu: cài đường lỗi {@code insertItems}, chạy {@code q02} và {@code b10} rồi kiểm tra DB bằng connection mới.
 * Hoàn thành khi lỗi gốc vẫn được trả về, lỗi cleanup không thay lỗi nghiệp vụ.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Batch cải thiện chi phí nào, và không đảm bảo điều gì?
 * Bắt đầu: viết ANSWER Q3, tách tối ưu gọi driver khỏi đảm bảo transaction.
 * Hoàn thành khi nêu chi phí được giảm và giới hạn về atomicity/constraint.
 * <p>
 * Q4 [CODE] Vì sao batch result cần được kiểm tra?
 * Bắt đầu: đối chiếu mỗi count với member trong {@code q04}; phân biệt count số với sentinel JDBC.
 * Hoàn thành khi không commit nếu kết quả không chứng minh từng member đã thành công.
 * <p>
 * Q5 [DỰ ĐOÁN] Có nên retry mọi SQLException không? Vì sao?
 * Bắt đầu: điền {@code Q5_RETRYABLE_SQLSTATES} (thay {@code null}) cho 4 mã {@code 23505}, {@code 23514},
 * {@code 40001}, {@code 42P01}; chạy {@code q05_retryableSqlStatesPrediction} và viết ANSWER Q5.
 * Hoàn thành khi phân biệt lỗi cần sửa dữ liệu/schema với lỗi tranh chấp tạm thời và giới hạn retry.
 */
public class Ex01_JdbcBatch {
    public record Line(long productId, int quantity) {}

    // Q1 — Câu lệnh 1 insert item hợp lệ, câu lệnh 2 vi phạm CHECK quantity (SQLSTATE 23514):
    // số dòng còn lại trong order_items khi autoCommit=true vs autoCommit=false (đã rollback)?
    static final Integer Q1_AUTOCOMMIT_TRUE_REMAINING_ROWS = null;
    static final Integer Q1_AUTOCOMMIT_FALSE_ROLLBACK_ROWS = null;

    // Q5 — Trong {23505 (unique), 23514 (check), 40001 (serialization), 42P01 (undefined table)},
    // tập SQLSTATE nào là ứng viên lỗi tạm thời an toàn để cân nhắc retry?
    static final Set<String> Q5_RETRYABLE_SQLSTATES = null;

    /**
     * Chèn nhiều dòng {@code order_items} cho {@code orderId} bằng JDBC batch trong một transaction tường minh.
     * <ul>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code ds == null || orderId <= 0 || items == null || items.isEmpty()}
     *       hoặc có phần tử {@code Line} null.</li>
     *   <li>Tắt {@code autoCommit} ({@code false}); tra {@code products.price} trên server cho từng {@code productId} —
     *       nếu không tìm thấy product, rollback và ném {@link SQLException} với {@code SQLSTATE = "02000"}.</li>
     *   <li>Batch insert vào {@code order_items(order_id, product_id, quantity, unit_price)} và kiểm tra mảng
     *       {@code int[] counts}: phải có độ dài bằng {@code items.size()} và mọi phần tử là {@code 1} hoặc
     *       {@link Statement#SUCCESS_NO_INFO}; nếu không, rollback và ném {@link SQLException} với {@code SQLSTATE = "HY000"}.</li>
     *   <li>Khi gặp {@link BatchUpdateException}, {@link SQLException} hoặc {@link RuntimeException}, gọi
     *       {@code connection.rollback()} (gắn lỗi rollback nếu có qua {@code addSuppressed}) rồi ném nguyên exception gốc không bọc lại.</li>
     * </ul>
     */
    static int[] insertItems(DataSource ds, long orderId, List<Line> items) throws SQLException {
        throw new UnsupportedOperationException("TODO B10");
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
