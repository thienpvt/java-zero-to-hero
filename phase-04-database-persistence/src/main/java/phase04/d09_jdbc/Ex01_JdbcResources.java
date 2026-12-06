package phase04.d09_jdbc;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * JDBC resources và pool — B9: lookup và giảm stock bằng JDBC trực tiếp.
 * <p>Nguồn: 04-database-persistence.md, mục 9. Cần trước: JDBC và schema domain được cung cấp.
 * Bắt đầu: điền hằng dự đoán Q2, cài bốn phương thức, chạy {@code Ex01_JdbcResourcesTest} trên PostgreSQL 18.
 * {@code findOrder} chỉ nhận ID số; thử input giống SQL bằng {@code findProductByName} và {@code listProductsSorted}.
 * Hoàn thành: đọc đúng dữ liệu, cập nhật an toàn, đóng tài nguyên theo thứ tự {@code ResultSet -> PreparedStatement -> Connection}
 * cả khi SQL lỗi, trả Hikari lease và không in URL/password/kết quả ra console.
 * <p>
 * Q1 [CODE] {@code PreparedStatement} bảo vệ dữ liệu đầu vào theo cách nào?
 * Bắt đầu: cài lookup ID và tên; đối chiếu tên bình thường với tên có dấu nháy trong {@code q01}.
 * Hoàn thành khi trả đúng literal đã lưu, không làm đổi cấu trúc truy vấn.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Vì sao không thể bind tên cột bằng parameter placeholder thông thường?
 * Bắt đầu: điền {@code Q2_BOUND_ORDER_BY_PARAM_SORTS_COLUMN} (thay {@code null}), cài {@code listProductsSorted}
 * dùng allowlist cố định, chạy {@code q02_boundPlaceholderSortsByConstantAndAllowlistSortsByColumn} và viết ANSWER Q2.
 * Hoàn thành khi chứng minh {@code ORDER BY ? DESC} với {@code "price"} không sắp theo cột giá, còn allowlist sắp đúng và từ chối input ngoài danh sách.
 * <p>
 * Q3 [TỰ TRẢ LỜI] {@code Connection.close()} có ý nghĩa gì khi connection do pool cấp?
 * Bắt đầu: viết ANSWER Q3, phân biệt logical lease với connection vật lý.
 * Hoàn thành khi giải thích lifecycle từ acquire đến tái sử dụng.
 * <p>
 * Q4 [THÍ NGHIỆM] Điều gì xảy ra nếu không đóng {@code ResultSet}/statement/connection?
 * Bắt đầu: chạy {@code q04} và {@code b09} với pool một connection; ghi OBSERVATION Q4 từ kết quả thật.
 * Hoàn thành khi quan sát thứ tự close và acquire lại sau SQL failure trong thời hạn test.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao bắt SQLException rồi tiếp tục trả response thành công là nguy hiểm?
 * Bắt đầu: viết ANSWER Q5; đối chiếu đường lỗi bảng không tồn tại trong {@code b09} với kết quả rỗng hợp lệ.
 * Hoàn thành khi phân biệt lỗi DB với không tìm thấy dữ liệu và giữ chẩn đoán lỗi.
 */
public class Ex01_JdbcResources {
    public record OrderRow(long id, long customerId, Instant createdAt, String status) {}
    public record Product(long id, String name, int stock, BigDecimal price) {}

    // Q2 — Nếu bind chuỗi "price" vào "SELECT name FROM products ORDER BY ? DESC", PostgreSQL có sắp xếp theo cột price không?
    static final Boolean Q2_BOUND_ORDER_BY_PARAM_SORTS_COLUMN = false; // SOLUTION-VALUE

    /**
     * Tìm một đơn hàng theo {@code id} bằng {@code PreparedStatement}.
     * <ul>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code ds == null}.</li>
     *   <li>Trả {@code Optional.empty()} nếu không tìm thấy; ném nguyên {@link SQLException} khi lỗi DB (không nuốt lỗi).</li>
     *   <li>Đóng tài nguyên qua {@code try-with-resources} đúng thứ tự {@code ResultSet -> PreparedStatement -> Connection}; không in ra console/log.</li>
     * </ul>
     */
    static Optional<OrderRow> findOrder(DataSource ds, long id) throws SQLException {
        // SOLUTION-BEGIN throw B9
        if (ds == null) throw new IllegalArgumentException("DataSource không được null");
        try (var connection = ds.getConnection(); var statement = connection.prepareStatement(
                "SELECT id,customer_id,created_at,status FROM orders WHERE id=?")) {
            statement.setLong(1, id);
            try (var result = statement.executeQuery()) {
                return result.next() ? Optional.of(new OrderRow(result.getLong("id"), result.getLong("customer_id"),
                        result.getTimestamp("created_at").toInstant(), result.getString("status"))) : Optional.empty();
            }
        }
        // SOLUTION-END
    }

    /**
     * Tìm sản phẩm khớp chính xác tên {@code name} bằng parameter binding {@code setString}.
     * <ul>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code ds == null || name == null}.</li>
     *   <li>Chuỗi chứa dấu nháy đơn hoặc dạng SQL vẫn được so khớp literal; trả {@code List.copyOf(...)}.</li>
     *   <li>Ném nguyên {@link SQLException} khi lỗi DB và đóng tài nguyên theo thứ tự {@code ResultSet -> PreparedStatement -> Connection}.</li>
     * </ul>
     */
    static List<Product> findProductByName(DataSource ds, String name) throws SQLException {
        // SOLUTION-BEGIN throw B9
        if (ds == null || name == null) throw new IllegalArgumentException("DataSource và tên product không được null");
        try (var connection = ds.getConnection(); var statement = connection.prepareStatement(
                "SELECT id,name,stock,price FROM products WHERE name=?")) {
            statement.setString(1, name);
            try (var result = statement.executeQuery()) {
                List<Product> products = new ArrayList<>();
                while (result.next()) {
                    products.add(new Product(result.getLong("id"), result.getString("name"),
                            result.getInt("stock"), result.getBigDecimal("price")));
                }
                return List.copyOf(products);
            }
        }
        // SOLUTION-END
    }

    /**
     * Liệt kê tất cả sản phẩm theo thứ tự {@code sortKey} được ánh xạ qua allowlist cố định.
     * <ul>
     *   <li>Chỉ chấp nhận {@code "name"} ({@code name ASC, id ASC}), {@code "price_desc"} ({@code price DESC, id ASC}),
     *       hoặc {@code "stock_asc"} ({@code stock ASC, id ASC}).</li>
     *   <li>Mọi giá trị khác (kể cả {@code null} hoặc chuỗi có dấu {@code ;}) phải ném {@link IllegalArgumentException}
     *       TRƯỚC khi gọi {@code ds.getConnection()}.</li>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code ds == null}; trả {@code List.copyOf(...)};
     *       ném nguyên {@link SQLException} khi lỗi DB và đóng {@code ResultSet -> PreparedStatement -> Connection}.</li>
     * </ul>
     */
    static List<Product> listProductsSorted(DataSource ds, String sortKey) throws SQLException {
        // SOLUTION-BEGIN throw Q2
        String orderBy = switch (sortKey == null ? "" : sortKey) {
            case "name" -> "name ASC, id ASC";
            case "price_desc" -> "price DESC, id ASC";
            case "stock_asc" -> "stock ASC, id ASC";
            default -> throw new IllegalArgumentException("sortKey không hợp lệ: " + sortKey);
        };
        if (ds == null) throw new IllegalArgumentException("DataSource không được null");
        String sql = "SELECT id,name,stock,price FROM products ORDER BY " + orderBy;
        try (var connection = ds.getConnection();
             var statement = connection.prepareStatement(sql);
             var result = statement.executeQuery()) {
            List<Product> products = new ArrayList<>();
            while (result.next()) {
                products.add(new Product(result.getLong("id"), result.getString("name"),
                        result.getInt("stock"), result.getBigDecimal("price")));
            }
            return List.copyOf(products);
        }
        // SOLUTION-END
    }

    /**
     * Trừ tồn kho có điều kiện {@code UPDATE products SET stock=stock-? WHERE id=? AND stock>=?}.
     * <ul>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code ds == null} hoặc {@code quantity} ngoài {@code 1..1000}.</li>
     *   <li>Trả số hàng được cập nhật ({@code 1} hoặc {@code 0}); ném nguyên {@link SQLException} khi lỗi DB.</li>
     *   <li>Đóng tài nguyên qua {@code try-with-resources} đúng thứ tự {@code PreparedStatement -> Connection}.</li>
     * </ul>
     */
    static int reduceStock(DataSource ds, long id, int quantity) throws SQLException {
        // SOLUTION-BEGIN throw B9
        if (ds == null || quantity < 1 || quantity > 1000)
            throw new IllegalArgumentException("DataSource và quantity trong 1–1000 bắt buộc");
        try (var connection = ds.getConnection(); var statement = connection.prepareStatement(
                "UPDATE products SET stock=stock-? WHERE id=? AND stock>=?")) {
            statement.setInt(1, quantity);
            statement.setLong(2, id);
            statement.setInt(3, quantity);
            return statement.executeUpdate();
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * SQL cố định và parameter được gửi riêng; setString/setLong coi input là dữ liệu, không phải cú pháp SQL.
 * Input có dấu nháy vẫn được so khớp literal. ID long không phải thí nghiệm injection chuỗi.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Placeholder đứng ở vị trí giá trị, không tạo identifier hoặc keyword khi DB phân tích cú pháp.
 * ORDER BY ? với "price" khiến PostgreSQL sắp theo hằng chuỗi 'price' (no-op cho mọi hàng), không sắp theo cột price.
 * Cột/sort động phải ánh xạ qua allowlist cố định trước khi chạm DataSource; không nối trực tiếp tên caller gửi.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * close kết thúc logical lease và trả connection về pool để tái sử dụng; thường không đóng socket vật lý.
 * Không dùng lại handle đã close. Pool giữ lifecycle vật lý và đóng chúng khi shutdown hoặc connection hỏng.
 * SOLUTION-END
 */

/* OBSERVATION Q4:
 * SOLUTION-BEGIN
 * q04 quan sát close ResultSet, PreparedStatement rồi Connection trên JDBC PostgreSQL thật.
 * b09 dùng Hikari tối đa một lease: active=0 sau thành công và SQLSTATE 42P01;
 * acquire/close/acquire lại chạy SELECT 1 trong 2 giây. Nếu quên close lease, pool một connection bị cạn,
 * lời gọi tiếp theo chờ rồi timeout; cursor/statement không đóng còn giữ tài nguyên phía driver/server.
 * Dataset: một order, ba products, một tên dạng injection; PostgreSQL 18.0, không dùng timing golden.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Trả thành công che lỗi ghi/đọc, khiến caller tin dữ liệu đã lưu hoặc không tồn tại và không thể phục hồi đúng.
 * Propagate SQLException nguyên bản để giữ SQLSTATE, cause và exception chain; không đổi lỗi thành empty/0 giả.
 * Không log URL/password; try-with-resources vẫn giải phóng tài nguyên khi exception lan ra.
 * SOLUTION-END
 */
