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
    static final Long Q2_COUNT_WHERE_EQ_NULL = 0L; // SOLUTION-VALUE

    // Q4 — tổng ngây thơ SUM(o.shipping_fee) khi Order 1 (shipping_fee = 15.00) nối với 3 order_items.
    static final BigDecimal Q4_FAN_OUT_SHIPPING_TOTAL = new BigDecimal("45.00"); // SOLUTION-VALUE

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
        // SOLUTION-BEGIN throw B3
        if (ds == null || customerId <= 0) {
            throw new IllegalArgumentException("DataSource không null và customerId phải > 0");
        }
        String sql = """
                SELECT o.id, o.created_at, o.status, COUNT(i.id) AS item_count,
                       COALESCE(SUM(i.quantity * i.unit_price), 0.00) AS total
                FROM orders o
                LEFT JOIN order_items i ON i.order_id = o.id
                WHERE o.customer_id = ?
                GROUP BY o.id, o.created_at, o.status
                ORDER BY o.created_at ASC, o.id ASC
                """;
        try (var connection = ds.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, customerId);
            try (var result = statement.executeQuery()) {
                List<OrderHistory> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(new OrderHistory(
                            result.getLong("id"),
                            result.getObject("created_at", OffsetDateTime.class).toInstant(),
                            result.getString("status"),
                            result.getLong("item_count"),
                            result.getBigDecimal("total")));
                }
                return List.copyOf(rows);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Không thể truy vấn lịch sử đơn hàng", failure);
        }
        // SOLUTION-END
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
        // SOLUTION-BEGIN throw B3
        if (ds == null) {
            throw new IllegalArgumentException("DataSource không được null");
        }
        String sql = """
                SELECT c.id AS customer_id, c.name, COUNT(o.id) AS order_count
                FROM customers c
                LEFT JOIN orders o ON o.customer_id = c.id
                GROUP BY c.id, c.name
                ORDER BY c.id ASC
                """;
        try (var connection = ds.getConnection();
             var statement = connection.prepareStatement(sql);
             var result = statement.executeQuery()) {
            List<CustomerOrderSummary> rows = new ArrayList<>();
            while (result.next()) {
                rows.add(new CustomerOrderSummary(
                        result.getLong("customer_id"),
                        result.getString("name"),
                        result.getLong("order_count")));
            }
            return List.copyOf(rows);
        } catch (SQLException failure) {
            throw new IllegalStateException("Không thể truy vấn tổng hợp khách hàng", failure);
        }
        // SOLUTION-END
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
        // SOLUTION-BEGIN throw Q5
        if (ds == null) {
            throw new IllegalArgumentException("DataSource không được null");
        }
        String sql = """
                WITH ranked_orders AS (
                    SELECT o.customer_id,
                           c.name AS customer_name,
                           o.id AS order_id,
                           o.created_at,
                           o.status,
                           ROW_NUMBER() OVER (
                               PARTITION BY o.customer_id
                               ORDER BY o.created_at DESC, o.id DESC
                           ) AS rn
                    FROM orders o
                    JOIN customers c ON c.id = o.customer_id
                )
                SELECT customer_id, customer_name, order_id, created_at, status
                FROM ranked_orders
                WHERE rn = 1
                ORDER BY customer_id ASC
                """;
        try (var connection = ds.getConnection();
             var statement = connection.prepareStatement(sql);
             var result = statement.executeQuery()) {
            List<LatestCustomerOrder> rows = new ArrayList<>();
            while (result.next()) {
                rows.add(new LatestCustomerOrder(
                        result.getLong("customer_id"),
                        result.getString("customer_name"),
                        result.getLong("order_id"),
                        result.getObject("created_at", OffsetDateTime.class).toInstant(),
                        result.getString("status")));
            }
            return List.copyOf(rows);
        } catch (SQLException failure) {
            throw new IllegalStateException("Không thể truy vấn đơn hàng mới nhất mỗi khách hàng", failure);
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * LEFT JOIN giữ mọi hàng ở bảng bên trái. Khi không có hàng bên phải thỏa điều kiện ON,
 * hàng bên trái vẫn xuất hiện trong kết quả và tất cả cột từ bảng bên phải mang giá trị NULL.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * NULL biểu diễn chưa biết; theo logic ba giá trị của SQL, (code = NULL) trả về UNKNOWN (không phải TRUE)
 * nên mệnh đề WHERE loại bỏ mọi dòng và count(*) trả về 0. Phải dùng IS NULL hoặc IS NOT NULL.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * WHERE lọc từng hàng đầu vào trước khi gom nhóm (GROUP BY) và tính aggregate;
 * HAVING lọc các nhóm sau khi GROUP BY và các hàm tổng hợp (COUNT, SUM) đã được tính.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Một order nối với 3 order_items sẽ tạo ra 3 dòng trong kết quả JOIN, mỗi dòng lặp lại các cột
 * ở mức order như shipping_fee. Nếu SUM(o.shipping_fee) trực tiếp sau JOIN, phí 15.00 bị cộng 3 lần
 * thành 45.00. Phải tổng hợp theo grain của từng bảng trước khi JOIN hoặc cộng trên grain item.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Window function (như ROW_NUMBER() OVER (PARTITION BY ... ORDER BY ...)) phù hợp khi cần xếp hạng
 * hoặc tính toán theo nhóm khách hàng nhưng vẫn phải giữ nguyên các cột chi tiết của bản ghi order
 * (như order_id, created_at, status) thay vì gộp mất chi tiết bằng GROUP BY.
 * SOLUTION-END
 */
