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
    static final Boolean Q2_BOUND_ORDER_BY_PARAM_SORTS_COLUMN = null;

    /**
     * Tìm một đơn hàng theo {@code id} bằng {@code PreparedStatement}.
     * <ul>
     *   <li>Ném {@link IllegalArgumentException} nếu {@code ds == null}.</li>
     *   <li>Trả {@code Optional.empty()} nếu không tìm thấy; ném nguyên {@link SQLException} khi lỗi DB (không nuốt lỗi).</li>
     *   <li>Đóng tài nguyên qua {@code try-with-resources} đúng thứ tự {@code ResultSet -> PreparedStatement -> Connection}; không in ra console/log.</li>
     * </ul>
     */
    static Optional<OrderRow> findOrder(DataSource ds, long id) throws SQLException {
        throw new UnsupportedOperationException("TODO B9");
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
        throw new UnsupportedOperationException("TODO B9");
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
        throw new UnsupportedOperationException("TODO Q2");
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
        throw new UnsupportedOperationException("TODO B9");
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

/* OBSERVATION Q4:
 *
 */

/* ANSWER Q5:
 *
 */
