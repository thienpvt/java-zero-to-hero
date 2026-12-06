package phase04.d17_capstone;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import javax.sql.DataSource;

/**
 * Capstone Order và Inventory Persistence — B17; JDBC, PostgreSQL 18, giá {@link BigDecimal} USD cố định.
 *
 * <p>Nguồn: 04-database-persistence.md, mục 17. Topic 16 cung cấp schema đã migrate.
 * {@code customerId} là định danh caller đã được xác thực; SQL scope không thay thế HTTP authorization.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code createOrder(DataSource ds, long customerId, List<Line> items)}:
 *     <ul>
 *       <li>Validation trước khi gọi {@code ds.getConnection()}: {@code ds != null}, {@code customerId > 0},
 *           {@code items != null && !items.isEmpty()}, mọi phần tử {@code Line} khác null,
 *           {@code productId > 0}, {@code quantity} trong {@code 1..1000}, KHÔNG trùng {@code productId}
 *           trong {@code items} — vi phạm ném {@link IllegalArgumentException}.</li>
 *       <li>Không bao giờ sắp xếp hoặc sửa đổi danh sách {@code items} của caller.</li>
 *       <li>Trong 1 transaction ({@code setAutoCommit(false)}): khóa chia sẻ khách hàng
 *           ({@code SELECT id FROM customers WHERE id = ? FOR KEY SHARE}; thiếu ném
 *           {@link NoSuchElementException}), chèn đơn hàng ({@code status = 'NEW'},
 *           {@code created_at = CURRENT_TIMESTAMP}, {@code RETURNING id}).</li>
 *       <li>Khóa và trừ tồn kho các sản phẩm theo thứ tự {@code productId} tăng dần để ngăn deadlock
 *           giữa các đơn nhiều mặt hàng: {@code SELECT price FROM products WHERE id = ? FOR UPDATE}
 *           (thiếu ném {@link NoSuchElementException}), trừ kho có điều kiện
 *           {@code UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?}
 *           (affected != 1 ném {@link InsufficientStockException}), chèn {@code order_items} với
 *           {@code unit_price = price} snapshot từ DB (không nhận giá từ client).</li>
 *       <li>Commit nguyên tử và trả về {@code orderId}. Mọi lỗi ({@link InsufficientStockException},
 *           {@link NoSuchElementException}, {@link SQLException}, {@link RuntimeException}, {@link Error})
 *           đều rollback toàn bộ đơn/item/stock, giữ nguyên ngoại lệ gốc và gắn lỗi rollback (nếu có)
 *           bằng {@code addSuppressed}.</li>
 *     </ul>
 *   </li>
 *   <li>{@code ordersForCustomer(DataSource ds, long customerId, int page, int size)}:
 *     <ul>
 *       <li>Validation trước khi gọi {@code ds.getConnection()}: {@code ds != null}, {@code customerId > 0},
 *           {@code page >= 0}, {@code size} trong {@code 1..100} — vi phạm ném {@link IllegalArgumentException}.</li>
 *       <li>Tính {@code offset = (long) page * size} bằng kiểu {@code long} để không tràn {@code int}
 *           khi {@code page} lớn; trang vượt quá dữ liệu trả danh sách rỗng.</li>
 *       <li>Thực thi <strong>tối đa 1 câu SQL</strong> ({@code LEFT JOIN order_items i ON i.order_id = o.id}
 *           trên subquery phân trang theo {@code customer_id}, {@code GROUP BY o.id, o.created_at, o.status},
 *           {@code ORDER BY o.created_at ASC, o.id ASC}).</li>
 *       <li>Trả về danh sách bất biến {@link OrderHistory} với {@code itemCount = COUNT(i.id)} và
 *           {@code total = COALESCE(SUM(i.quantity * i.unit_price), 0.00)} (scale 2).</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Giá order item lấy từ đâu và vì sao?
 *   Cần trước: {@code NUMERIC} và snapshot.
 *   Bắt đầu: giả sử sản phẩm {@code id = 1} có giá {@code 12.30}, đơn hàng mua {@code quantity = 2}
 *   rồi quản trị viên tăng giá sản phẩm lên {@code 99.99}. Điền
 *   {@code Q1_ORDER_UNIT_PRICE_AFTER_CATALOG_CHANGE} (giá {@code unit_price} lưu trong {@code order_items}
 *   của đơn đã đặt).
 *   Kiểm chứng: chạy {@code q01_priceSnapshotPrediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi tổng lịch sử giữ nguyên khi giá catalog đổi, currency lab luôn USD.
 * <p>
 * Q2 [CODE] Thành phần nào phải rollback cùng nhau khi một item thiếu stock?
 *   Cần trước: transaction JDBC và constraint. Bắt đầu: cài {@code createOrder}, chạy {@code q02_*}/{@code b17_*}.
 *   Tài liệu: https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/Connection.html
 *   Debug: fresh connection kiểm tra {@code orders}/{@code order_items}/{@code stock} sau lỗi item thứ hai.
 *   Hoàn thành: validate trước writes; rollback cả {@code SQLException}/{@code RuntimeException}/{@code Error}.
 * <p>
 * Q3 [CODE] Làm sao chứng minh hai request đồng thời không oversell?
 *   Cần trước: affected-row count và row lock. Bắt đầu: hoàn thành {@code createOrder}, chạy {@code q03_twoIndependentRequestsConserveStock}.
 *   Tài liệu: https://www.postgresql.org/docs/18/explicit-locking.html
 *   Debug: hai backend PID, gate trước locks, timeout có giới hạn, không sleep/JVM lock.
 *   Hoàn thành: {@code acceptedQuantity + finalStock == initialStock}, chỉ một request mua được {@code stock = 1}.
 * <p>
 * Q4 [DỰ ĐOÁN + CODE] Làm sao chứng minh query list không bị N+1 và pagination đúng?
 *   Cần trước: {@code JOIN}/aggregate, {@code ORDER BY} và {@code OFFSET}.
 *   Bắt đầu: điền {@code Q4_HISTORY_PAGE_QUERY_COUNT} (tổng số câu lệnh SQL JDBC thực thi khi gọi
 *   {@code ordersForCustomer(ds, 1, 0, 20)} cho trang 20 đơn hàng), cài {@code ordersForCustomer}
 *   và chạy {@code q04_historyPageQueryCountPrediction}, {@code q04_customerPredicateStableTimestampTiesPageBoundsAndQueryCount}.
 *   Hoàn thành khi dùng đúng một projection query/trang, page zero-based, size 1–100, không lọt dòng khách hàng khác.
 * <p>
 * Q5 [THÍ NGHIỆM] Bằng chứng nào cần lưu để giải thích lựa chọn index và transaction?
 *   Cần trước: {@code EXPLAIN ANALYZE BUFFERS}. Bắt đầu: chạy {@code q05_historyPlanEvidence_experimentRuns},
 *   đọc file {@code target/task6-evidence/history-plan.txt}.
 *   Tài liệu: https://www.postgresql.org/docs/18/using-explain.html
 *   Debug: lưu version/dataset/SQL/params/query count/plan trước-sau, không timing golden.
 *   Hoàn thành khi {@code OBSERVATION Q5} ghi trade-off index và transaction, không khẳng định production SLA.
 */
public class Ex01_OrderPersistence {
    public record Line(long productId, int quantity) {}
    public record OrderHistory(long orderId, Instant createdAt, String status, long itemCount, BigDecimal total) {}
    public static class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(long productId) {
            super("Insufficient stock for product " + productId);
        }
    }

    // Q1 — Giá unit_price lưu trong order_items (dạng chuỗi scale 2) sau khi catalog tăng giá từ 12.30 lên 99.99.
    static final String Q1_ORDER_UNIT_PRICE_AFTER_CATALOG_CHANGE = null;
    // Q4 — Số lần JDBC executeQuery thực thi khi tải 1 trang 20 đơn hàng qua ordersForCustomer.
    static final Integer Q4_HISTORY_PAGE_QUERY_COUNT = null;

    /**
     * Tạo đơn hàng mới, trừ tồn kho nguyên tử theo thứ tự {@code productId} tăng dần và snapshot giá từ DB.
     *
     * @param ds         nguồn kết nối DB (không null)
     * @param customerId mã khách hàng (> 0)
     * @param items      danh sách dòng hàng không rỗng, không null, không trùng {@code productId}, {@code quantity} 1..1000
     * @return {@code orderId} mới được sinh
     * @throws IllegalArgumentException   nếu input vi phạm ràng buộc (trước khi gọi {@code ds.getConnection()})
     * @throws NoSuchElementException     nếu không tìm thấy customer hoặc product
     * @throws InsufficientStockException nếu tồn kho không đủ
     * @throws SQLException               nếu lỗi DB
     */
    public static long createOrder(DataSource ds, long customerId, List<Line> items) throws SQLException {
        throw new UnsupportedOperationException("TODO B17");
    }

    /**
     * Đọc lịch sử đơn hàng của một khách hàng bằng đúng một truy vấn tổng hợp có phân trang ổn định.
     *
     * @param ds         nguồn kết nối DB (không null)
     * @param customerId mã khách hàng (> 0)
     * @param page       số trang zero-based (>= 0)
     * @param size       kích thước trang (1..100)
     * @return danh sách bất biến {@link OrderHistory} sắp xếp theo {@code created_at ASC, id ASC}
     * @throws IllegalArgumentException nếu input vi phạm ràng buộc (trước khi gọi {@code ds.getConnection()})
     * @throws SQLException             nếu lỗi truy cập DB
     */
    public static List<OrderHistory> ordersForCustomer(DataSource ds, long customerId, int page, int size)
            throws SQLException {
        throw new UnsupportedOperationException("TODO Q4");
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2,Q3,Q4 / OBSERVATION B17:
 *
 */

/* OBSERVATION Q5:
 *
 */
