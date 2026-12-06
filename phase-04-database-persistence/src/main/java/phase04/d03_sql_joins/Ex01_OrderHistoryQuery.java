package phase04.d03_sql_joins;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

/**
 * Truy vấn nhiều bảng — B3: lịch sử đơn hàng, NULL 3 giá trị, chống fan-out và window function.
 * <p>Nguồn: 04-database-persistence.md, mục 3. Cần làm trước: JOIN, GROUP BY và window function SQL.
 * Cách làm: điền hằng số dự đoán Q2, Q4; cài {@code forCustomer(DataSource, long)},
 * {@code allCustomers(DataSource)} và {@code latestOrderPerCustomer(DataSource)};
 * chạy {@code Ex01_OrderHistoryQueryTest}.
 * Hoàn thành khi toàn bộ test xanh trên PostgreSQL 18 và điền đầy đủ ANSWER Q1..Q5.
 * <p>
 * Q1 [TỰ TRẢ LỜI] {@code LEFT JOIN} tạo kết quả gì khi không có dòng khớp?
 * Bắt đầu: viết {@code ANSWER Q1}; hoàn thành khi mô tả hàng trái giữ nguyên và cột phải nhận {@code NULL}.
 * <p>
 * Q2 [DỰ ĐOÁN] Vì sao {@code column = NULL} không dùng để kiểm tra null?
 * Bắt đầu: điền {@code Q2_COUNT_WHERE_EQ_NULL} (số dòng trả về bởi
 * {@code SELECT count(*) FROM coupons WHERE code = NULL} khi bảng có cả dòng {@code NULL}),
 * sau đó hoàn thành {@code ANSWER Q2}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] {@code WHERE} khác {@code HAVING} ở đâu?
 * Bắt đầu: viết {@code ANSWER Q3}; hoàn thành khi phân biệt lọc hàng trước {@code GROUP BY} và lọc nhóm sau aggregate.
 * <p>
 * Q4 [DỰ ĐOÁN] Join orders với order_items có thể làm tổng đơn hàng bị nhân đôi thế nào?
 * Bắt đầu: điền {@code Q4_FAN_OUT_SHIPPING_TOTAL} (kết quả của
 * {@code SELECT SUM(o.shipping_fee) FROM orders o JOIN order_items oi ON oi.order_id = o.id}
 * khi Order 1 có {@code shipping_fee = 15.00} và có 3 dòng {@code order_items}), sau đó hoàn thành {@code ANSWER Q4}.
 * <p>
 * Q5 [CODE] Khi nào window function phù hợp hơn aggregate làm mất chi tiết từng dòng?
 * Bắt đầu: cài {@code latestOrderPerCustomer(DataSource)} dùng {@code ROW_NUMBER() OVER (...)}
 * để giữ thông tin từng đơn hàng mới nhất của mỗi khách hàng, sau đó hoàn thành {@code ANSWER Q5}.
 */
public class Ex01_OrderHistoryQuery {

    public record OrderHistory(long orderId, Instant createdAt, String status, long itemCount, BigDecimal total) {}

    public record CustomerOrderSummary(long customerId, String customerName, long orderCount) {}

    public record LatestCustomerOrder(
            long customerId, String customerName, long orderId, Instant createdAt, String status) {}

    // Q2 — kết quả của SELECT count(*) FROM coupons WHERE code = NULL khi bảng có các dòng NULL.
    static final Long Q2_COUNT_WHERE_EQ_NULL = null;

    // Q4 — tổng ngây thơ SUM(o.shipping_fee) khi Order 1 (shipping_fee = 15.00) nối với 3 order_items.
    static final BigDecimal Q4_FAN_OUT_SHIPPING_TOTAL = null;

    /**
     * B3: Truy vấn lịch sử đơn hàng của một khách hàng cụ thể ({@code o.customer_id = ?}).
     *
     * <p>Quy tắc SQL và đầu ra:
     * <ul>
     *   <li>Dùng {@code LEFT JOIN order_items oi ON oi.order_id = o.id} để đơn chưa có item vẫn xuất hiện.</li>
     *   <li>{@code itemCount = COUNT(oi.id)} (bằng {@code 0} nếu đơn không có item).</li>
     *   <li>{@code total = COALESCE(SUM(oi.quantity * oi.unit_price), 0.00)} (giữ scale 2 của {@code NUMERIC(19,2)}).</li>
     *   <li>Sắp xếp ổn định theo {@code ORDER BY o.created_at ASC, o.id ASC}.</li>
     *   <li>Trả về danh sách rỗng nếu khách hàng không có đơn hàng nào.</li>
     * </ul>
     *
     * @param ds nguồn kết nối PostgreSQL
     * @param customerId id khách hàng (> 0)
     * @return danh sách bất biến {@link OrderHistory} của khách hàng
     * @throws IllegalArgumentException nếu {@code ds == null} hoặc {@code customerId <= 0}
     * @throws IllegalStateException bọc {@link SQLException} nếu truy vấn thất bại
     */
    static List<OrderHistory> forCustomer(DataSource ds, long customerId) {
        throw new UnsupportedOperationException("TODO B3");
    }

    /**
     * B3: Thống kê tổng số đơn hàng của mọi khách hàng (kể cả khách hàng chưa đặt đơn nào).
     *
     * <p>Quy tắc SQL và đầu ra:
     * <ul>
     *   <li>Dùng {@code customers c LEFT JOIN orders o ON o.customer_id = c.id}.</li>
     *   <li>{@code orderCount = COUNT(o.id)} (bằng {@code 0} với khách hàng chưa có đơn).</li>
     *   <li>Sắp xếp theo {@code ORDER BY c.id ASC}.</li>
     * </ul>
     *
     * @param ds nguồn kết nối PostgreSQL
     * @return danh sách bất biến {@link CustomerOrderSummary} theo {@code c.id ASC}
     * @throws IllegalArgumentException nếu {@code ds == null}
     * @throws IllegalStateException bọc {@link SQLException} nếu truy vấn thất bại
     */
    static List<CustomerOrderSummary> allCustomers(DataSource ds) {
        throw new UnsupportedOperationException("TODO B3");
    }

    /**
     * Q5: Lấy đơn hàng mới nhất của mỗi khách hàng đã có ít nhất một đơn mà vẫn giữ chi tiết từng đơn
     * ({@code orderId}, {@code createdAt}, {@code status}) nhờ window function.
     *
     * <p>Quy tắc SQL và đầu ra:
     * <ul>
     *   <li>Dùng CTE với {@code ROW_NUMBER() OVER (PARTITION BY o.customer_id ORDER BY o.created_at DESC, o.id DESC) AS rn}.</li>
     *   <li>Join với {@code customers} để lấy {@code customerName}, lọc {@code rn = 1}.</li>
     *   <li>Bỏ qua khách hàng chưa có đơn nào; sắp xếp kết quả theo {@code customer_id ASC}.</li>
     * </ul>
     *
     * @param ds nguồn kết nối PostgreSQL
     * @return danh sách bất biến {@link LatestCustomerOrder} theo {@code customerId ASC}
     * @throws IllegalArgumentException nếu {@code ds == null}
     * @throws IllegalStateException bọc {@link SQLException} nếu truy vấn thất bại
     */
    static List<LatestCustomerOrder> latestOrderPerCustomer(DataSource ds) {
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
