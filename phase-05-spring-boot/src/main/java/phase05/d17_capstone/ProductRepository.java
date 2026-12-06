package phase05.d17_capstone;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import phase05.d17_capstone.CapstoneFailures.NotFound;

/**
 * <h2>B3 — JDBC projection và atomic stock repository cho {@code products}</h2>
 * <p>Cập nhật tồn kho bằng native conditional SQL; không trộn JPA managed {@code Product} dirty-flush
 * với bulk update và không dùng check-then-update phía Java.</p>
 * <ul>
 *   <li>{@code price(id)}: đọc giá server-side của sản phẩm; ném {@link CapstoneFailures.NotFound} nếu không có.</li>
 *   <li>{@code decrement(id, quantity)}: {@code UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?};
 *       trả {@code true} khi đúng 1 row bị ảnh hưởng, {@code false} (0 row) báo hết hàng để service ném 409 Conflict.</li>
 *   <li>{@code restock(id, quantity)}: {@code UPDATE products SET stock = stock + ? WHERE id = ?};
 *       ném {@code IllegalStateException} nếu số row cập nhật khác 1.</li>
 *   <li>{@code count()} và {@code page(size, offset, sort)}: map {@code sort} đã allowlist sang
 *       mảnh {@code ORDER BY} cố định kèm tie-breaker {@code id} ({@code "id"}, {@code "name,id"}, {@code "price,id"})
 *       và phân trang tại DB bằng {@code LIMIT ? OFFSET ?}.</li>
 * </ul>
 */
@Repository
public class ProductRepository {
    private final JdbcTemplate jdbc;
    public ProductRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    BigDecimal price(long id) {
        throw new UnsupportedOperationException("TODO B3");
    }
    /** Affected rows decide: 0 means insufficient stock, never a Java check-then-update. */
    boolean decrement(long id, int quantity) {
        throw new UnsupportedOperationException("TODO B3");
    }
    void restock(long id, int quantity) {
        throw new UnsupportedOperationException("TODO B3");
    }
    long count() {
        throw new UnsupportedOperationException("TODO B3");
    }
    /** {@code sort} already allowlisted by service; only fixed SQL fragments reach ORDER BY. */
    List<ProductResponse> page(int size, long offset, String sort) {
        throw new UnsupportedOperationException("TODO B3");
    }
}
