package phase05.d17_capstone;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;
import phase05.d17_capstone.CapstoneFailures.NotFound;

/**
 * <h2>B3 — JDBC projection repository cho {@code orders} và {@code order_items}</h2>
 * <p>Thực thi truy vấn projection và owner predicate trực tiếp trong PostgreSQL trước {@code LIMIT};
 * không bao giờ trả JPA entity ra HTTP boundary.</p>
 * <ul>
 *   <li>{@code customerId(subject)}, {@code owned(subject, id)}: ném {@link CapstoneFailures.NotFound}
 *       khi customer hoặc order thuộc {@code subject} không tồn tại.</li>
 *   <li>{@code insert(customer)}: chèn {@code status='NEW'}, {@code currency='USD'},
 *       {@code created_at=current_timestamp} và dùng {@code RETURNING id,status,currency,created_at}.</li>
 *   <li>{@code cancel(subject, id)}: guarded update {@code WHERE id=? AND status='NEW' AND customer_id=(SELECT id FROM customers WHERE subject=?)}
 *       trả {@code true} khi đúng 1 row được cập nhật.</li>
 *   <li>{@code countOwned(subject)}: {@code LEFT JOIN} từ {@code customers} theo {@code c.subject=? GROUP BY c.id}
 *       để trả {@code 0} nếu customer có 0 đơn và ném {@link CapstoneFailures.NotFound} nếu {@code subject} không tồn tại.</li>
 *   <li>{@code pageOwned(subject, size, offset)}: lọc {@code c.subject=?}, sắp xếp ổn định
 *       {@code ORDER BY o.created_at, o.id} trước {@code LIMIT ? OFFSET ?}.</li>
 *   <li>{@code items(ids)}: trả {@code Map.of()} ngay khi {@code ids.isEmpty()} (không chạy SQL thừa);
 *       ngược lại chạy 1 câu batch {@code WHERE order_id IN (...) ORDER BY order_id, product_id}
 *       và bọc danh sách item bất biến theo từng {@code order_id}.</li>
 * </ul>
 */
@Repository
public class OrderRepository {
    private final JdbcTemplate jdbc;
    public OrderRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    record Header(long id, String status, String currency, Instant createdAt) {}

    long customerId(String subject) {
        throw new UnsupportedOperationException("TODO B3");
    }
    Header insert(long customer) {
        throw new UnsupportedOperationException("TODO B3");
    }
    void insertItem(long order, long product, int quantity, BigDecimal price) {
        throw new UnsupportedOperationException("TODO B3");
    }
    Header owned(String subject, long id) {
        throw new UnsupportedOperationException("TODO B3");
    }
    boolean cancel(String subject, long id) {
        throw new UnsupportedOperationException("TODO B3");
    }
    long countOwned(String subject) {
        throw new UnsupportedOperationException("TODO B3");
    }
    List<Header> pageOwned(String subject, int size, long offset) {
        throw new UnsupportedOperationException("TODO B3");
    }
    Map<Long, List<OrderItemResponse>> items(List<Long> ids) {
        throw new UnsupportedOperationException("TODO B3");
    }
    private static Header header(ResultSet rs) throws SQLException {
        throw new UnsupportedOperationException("TODO B3");
    }
}
