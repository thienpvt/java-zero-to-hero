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
        // SOLUTION-BEGIN throw B3
        return jdbc.query("select id from customers where subject=?", (rs, row) -> rs.getLong(1), subject)
                .stream().findFirst().orElseThrow(NotFound::new);
        // SOLUTION-END
    }
    Header insert(long customer) {
        // SOLUTION-BEGIN throw B3
        return jdbc.queryForObject("insert into orders(customer_id,status,currency,created_at) "
                + "values(?,'NEW','USD',current_timestamp) returning id,status,currency,created_at",
                (rs, row) -> header(rs), customer);
        // SOLUTION-END
    }
    void insertItem(long order, long product, int quantity, BigDecimal price) {
        // SOLUTION-BEGIN throw B3
        jdbc.update("insert into order_items(order_id,product_id,quantity,unit_price) values(?,?,?,?)",
                order, product, quantity, price);
        // SOLUTION-END
    }
    Header owned(String subject, long id) {
        // SOLUTION-BEGIN throw B3
        return jdbc.query("select o.id,o.status,o.currency,o.created_at from orders o join customers c "
                + "on c.id=o.customer_id where c.subject=? and o.id=?", (rs, row) -> header(rs), subject, id)
                .stream().findFirst().orElseThrow(NotFound::new);
        // SOLUTION-END
    }
    boolean cancel(String subject, long id) {
        // SOLUTION-BEGIN throw B3
        return jdbc.update("update orders set status='CANCELLED' where id=? and status='NEW' "
                + "and customer_id=(select id from customers where subject=?)", id, subject) == 1;
        // SOLUTION-END
    }
    long countOwned(String subject) {
        // SOLUTION-BEGIN throw B3
        return jdbc.query("select count(o.id) from customers c left join orders o on o.customer_id=c.id "
                + "where c.subject=? group by c.id", (rs, row) -> rs.getLong(1), subject)
                .stream().findFirst().orElseThrow(NotFound::new);
        // SOLUTION-END
    }
    List<Header> pageOwned(String subject, int size, long offset) {
        // SOLUTION-BEGIN throw B3
        return jdbc.query("select o.id,o.status,o.currency,o.created_at from orders o join customers c "
                + "on c.id=o.customer_id where c.subject=? order by o.created_at,o.id limit ? offset ?",
                (rs, row) -> header(rs), subject, size, offset);
        // SOLUTION-END
    }
    Map<Long, List<OrderItemResponse>> items(List<Long> ids) {
        // SOLUTION-BEGIN throw B3
        if (ids.isEmpty()) return Map.of(); // empty page: genuinely no item rows to read
        Map<Long, List<OrderItemResponse>> result = new HashMap<>();
        jdbc.query("select order_id,product_id,quantity,unit_price from order_items where order_id in ("
                + String.join(",", Collections.nCopies(ids.size(), "?")) + ") order by order_id,product_id",
                (RowCallbackHandler) rs -> result.computeIfAbsent(rs.getLong(1), ignored -> new ArrayList<>())
                        .add(new OrderItemResponse(rs.getLong(2), rs.getInt(3), rs.getBigDecimal(4))), ids.toArray());
        result.replaceAll((id, lines) -> List.copyOf(lines));
        return result;
        // SOLUTION-END
    }
    private static Header header(ResultSet rs) throws SQLException {
        // SOLUTION-BEGIN throw B3
        return new Header(rs.getLong("id"), rs.getString("status"), rs.getString("currency"),
                rs.getTimestamp("created_at").toInstant());
        // SOLUTION-END
    }
}
