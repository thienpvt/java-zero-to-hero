package phase05.d10_transactions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * <h2>Chủ đề 10 — Transaction và proxy boundary</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §10, Q1–Q5, B10. Tiên quyết: JDBC, Spring proxy.</p>
 * <p>B10: mở {@code OrderService.placeOrder} trong IntelliJ, hoàn thiện B10; điền các hằng số dự đoán
 * {@code SELF_HAS_TRANSACTION}, {@code Q2_CHECKED_EXCEPTION_ROLLS_BACK_BY_DEFAULT},
 * {@code Q4_SWALLOWED_INNER_FAILURE_THROWS_UNEXPECTED_ROLLBACK}; chạy {@code Ex01_ProxyAndRollbackTest}.
 * Debugger dừng ở failure seam sau stock update; kiểm tra dữ liệu bằng connection khác, không dùng transaction tự rollback của test.</p>
 * <p>Contract cần đạt cho B10:</p>
 * <ul>
 *   <li>{@code context(DataSource, afterStockUpdate)}: đăng ký {@code Transactions.class},
 *   {@code DataSourceTransactionManager}, {@code JdbcTemplate}, {@code OrderService}, {@code OuterService} rồi {@code refresh()}.</li>
 *   <li>{@code OrderService.placeOrder(subject, request)}: kiểm tra {@code subject} không null/blank,
 *   {@code request} và {@code request.items()} không null/rỗng, mỗi dòng khác null với {@code productId >= 1},
 *   {@code quantity} trong {@code 1..1000}, không trùng {@code productId} (vi phạm ném {@code IllegalArgumentException}).
 *   Thiếu tồn kho khi trừ ({@code update products set stock=stock-? where id=? and stock>=?}) thì ném {@code StockConflict};
 *   gọi {@code afterStockUpdate.run()} sau khi trừ tồn kho trong cùng transaction;
 *   trả {@code OrderResponse} với {@code status = "NEW"}, {@code currency = "USD"}, {@code total}, {@code lines} và {@code createdAt} từ DB.</li>
 *   <li>Nhãn chèn vào bảng {@code events}: {@code checkedDefault()} chèn {@code 'checked-default'} và ném {@code CheckedFailure};
 *   {@code checkedRollback()} ({@code rollbackFor = CheckedFailure.class}) chèn {@code 'checked-explicit'} và ném {@code CheckedFailure};
 *   {@code runtimeFailure()} chèn {@code 'runtime'} và ném {@code IllegalStateException};
 *   {@code errorFailure()} chèn {@code 'error'} và ném {@code AssertionError};
 *   {@code OuterService.successfulWrite()} chèn {@code 'control'};
 *   {@code OuterService.catchRequiredFailure()} chèn {@code 'outer'} rồi gọi {@code inner.runtimeFailure()} trong {@code try/catch (IllegalStateException)}.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao self-invocation bỏ qua transaction proxy?
 * <p>Điền {@code SELF_HAS_TRANSACTION}; đọc Spring transaction proxy mode, breakpoint vào selfInvocation.
 * Hoàn thành: external call có transaction, this-call không có transaction mới.</p>
 * <p>
 * Q2 [CODE] Mặc định checked exception có rollback không?
 * <p>Điền {@code Q2_CHECKED_EXCEPTION_ROLLS_BACK_BY_DEFAULT}, mở checkedDefault/checkedRollback; đọc rollback rules, không bật global ALL_EXCEPTIONS.
 * Hoàn thành: checked mặc định commit event, rollbackFor không để lại event mới.</p>
 * <p>
 * Q3 [TỰ TRẢ LỜI] {@code readOnly=true} có bảo đảm DB từ chối write không?
 * <p>Mở ANSWER Q3; đọc TransactionDefinition.isReadOnly và PostgreSQL read-only transaction.
 * Hoàn thành: phân biệt hint với enforceReadOnly/DB permission; không khái quát mọi manager.</p>
 * <p>
 * Q4 [THÍ NGHIỆM] {@code UnexpectedRollbackException} có thể xuất hiện khi nào?
 * <p>Điền {@code Q4_SWALLOWED_INNER_FAILURE_THROWS_UNEXPECTED_ROLLBACK}, chạy smoke Q4 rồi test rollback-only, debugger tại OuterService và inner REQUIRED bean.
 * Hoàn thành: ghi vì sao catch exception không xóa rollback-only vào ANSWER Q4.</p>
 * <p>
 * Q5 [CODE] Vì sao không gọi dịch vụ payment từ xa bên trong DB transaction dài?
 * <p>Mở placeOrder và failure seam; đọc Spring transaction resource scope.
 * Hoàn thành: use case chỉ ghi DB nguyên tử, RuntimeException/Error rollback; không gọi HTTP thật.</p>
 */
public final class Ex01_ProxyAndRollback {
    private Ex01_ProxyAndRollback() {}
    public static final Boolean SELF_HAS_TRANSACTION = null;
    public static final Boolean Q2_CHECKED_EXCEPTION_ROLLS_BACK_BY_DEFAULT = null;
    public static final Boolean Q4_SWALLOWED_INNER_FAILURE_THROWS_UNEXPECTED_ROLLBACK = null;
    public record LineRequest(long productId, int quantity) {}
    public record CreateOrderRequest(List<LineRequest> items) {}
    public record OrderItemResponse(long productId, int quantity, BigDecimal unitPrice) {}
    public record OrderResponse(long id, String status, String currency, BigDecimal total,
            List<OrderItemResponse> items, Instant createdAt) {}
    public static class CheckedFailure extends Exception {}
    public static class StockConflict extends RuntimeException {}

    @Configuration(proxyBeanMethods = false) @EnableTransactionManagement
    public static class Transactions {}

    public static AnnotationConfigApplicationContext context(DataSource dataSource, Runnable afterStockUpdate) {
        throw new UnsupportedOperationException("TODO B10");
    }
    public static class OrderService {
        private final JdbcTemplate jdbc;
        private final Runnable afterStockUpdate;
        public OrderService(JdbcTemplate jdbc, Runnable afterStockUpdate) {
            this.jdbc = jdbc; this.afterStockUpdate = afterStockUpdate;
        }
        @Transactional public boolean transactionActive() {
            throw new UnsupportedOperationException("TODO B10");
        }
        public boolean selfInvocation() {
            throw new UnsupportedOperationException("TODO B10");
        }
        @Transactional public OrderResponse placeOrder(String subject, CreateOrderRequest request) {
            throw new UnsupportedOperationException("TODO B10");
        }
        @Transactional public void checkedDefault() throws CheckedFailure {
            throw new UnsupportedOperationException("TODO B10");
        }
        @Transactional(rollbackFor = CheckedFailure.class) public void checkedRollback() throws CheckedFailure {
            throw new UnsupportedOperationException("TODO B10");
        }
        @Transactional public void runtimeFailure() {
            throw new UnsupportedOperationException("TODO B10");
        }
        @Transactional public void errorFailure() {
            throw new UnsupportedOperationException("TODO B10");
        }
    }
    public static class OuterService {
        private final JdbcTemplate jdbc;
        private final OrderService inner;
        public OuterService(JdbcTemplate jdbc, OrderService inner) { this.jdbc = jdbc; this.inner = inner; }
        @Transactional public int successfulWrite() {
            throw new UnsupportedOperationException("TODO B10");
        }
        @Transactional public void catchRequiredFailure() {
            throw new UnsupportedOperationException("TODO B10");
        }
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
