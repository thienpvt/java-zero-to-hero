package phase05.d11_concurrency;

import jakarta.persistence.*;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.hibernate.Session;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.*;

/**
 * <h2>Chủ đề 11 — Tồn kho đồng thời và locking</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §11, Q1–Q5, B11. Tiên quyết: transaction, isolation, JPA.</p>
 * <p>B11: mở {@code PurchaseService.buy} trong IntelliJ; hoàn thiện B11, điền hai hằng số dự đoán
 * {@code NAIVE_SUCCESSFUL_ORDERS} và {@code Q3_CONDITIONAL_UPDATE_AFFECTED_ROWS_WHEN_EMPTY}; chạy
 * {@code Ex01_StockRaceTest}. Hai worker dùng connection/transaction riêng, barrier hữu hạn ngay
 * trước cạnh tranh. Debugger xem stock, affected rows, version; không {@code Thread.sleep}/{@code synchronized}.</p>
 * <p>Contract cần đạt cho B11:</p>
 * <ul>
 *   <li>{@code context(DataSource, beforeWrite)}: đăng ký {@code Transactions.class},
 *   {@code DataSourceTransactionManager}, {@code PurchaseService} rồi {@code refresh()}.</li>
 *   <li>{@code unsafeBuy(connection, quantity, afterRead)}: kiểm tra {@code quantity} trong {@code 1..1000}
 *   (ném {@code IllegalArgumentException}), đặt {@code lock_timeout='5s'}/{@code statement_timeout='10s'},
 *   đọc {@code stock} của {@code products.id = 1}, gọi {@code afterRead.run()}, kiểm tra {@code stock < quantity} ở Java
 *   rồi {@code update products set stock=? where id=1} và chèn {@code orders(quantity)} (minh họa race).</li>
 *   <li>{@code optimisticBuy(session, quantity, afterRead)}: kiểm tra {@code quantity} trong {@code 1..1000},
 *   đặt timeout, {@code session.find(Product.class, 1L)} (dùng {@code @Version}), gọi {@code afterRead.run()},
 *   giảm {@code product.stock}, chèn {@code orders(quantity)} và BẮT BUỘC gọi {@code session.flush()} để
 *   Hibernate phát sinh {@code OptimisticLockException} ngay tại versioned update trước commit.</li>
 *   <li>{@code PurchaseService.buy(quantity)}: {@code @Transactional(timeout = 10)}, kiểm tra {@code quantity}
 *   trong {@code 1..1000} (ném {@code IllegalArgumentException}), đặt {@code lock_timeout='5s'}/{@code statement_timeout='10s'},
 *   gọi {@code beforeWrite.run()} trước conditional update {@code update products set stock=stock-? where id=1 and stock>=?};
 *   nếu affected rows == {@code 0} thì trả {@code false} (không chèn order), ngược lại chèn {@code orders(quantity)} và trả {@code true}.</li>
 *   <li>{@code conflictStatus()}: trả {@code 409}.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao check rồi update trong Java có race condition?
 * <p>Điền {@code NAIVE_SUCCESSFUL_ORDERS}; đọc PostgreSQL READ COMMITTED, chạy unsafeBuy trong DB bỏ đi.
 * Hoàn thành: hai order có thể bán một stock dù stock cuối không âm.</p>
 * <p>
 * Q2 [CODE] {@code @Version} phát hiện điều gì?
 * <p>Mở optimisticBuy, đọc Hibernate optimistic locking; breakpoint sau read trước flush.
 * Hoàn thành: stale version gây conflict, transaction thua không để lại order.</p>
 * <p>
 * Q3 [TỰ TRẢ LỜI] Conditional update giải quyết phần nào của race?
 * <p>Điền {@code Q3_CONDITIONAL_UPDATE_AFFECTED_ROWS_WHEN_EMPTY}, mở ANSWER Q3 và PostgreSQL UPDATE docs.
 * Hoàn thành: giải thích predicate/affected rows tại DB và vì sao ghi order phải chung transaction.</p>
 * <p>
 * Q4 [THÍ NGHIỆM] Vì sao {@code synchronized} không thể thay row lock/version trong ứng dụng nhiều instance?
 * <p>Chạy smoke Q4; debugger xem backend PID hai worker ở B11, đọc monitor/JVM scope.
 * Hoàn thành: ghi phạm vi lock Java vào ANSWER Q4; không dựng distributed-lock framework.</p>
 * <p>
 * Q5 [CODE] Khi conflict, API có thể trả status nào và vì sao?
 * <p>Mở conflictStatus/buy, đọc HTTP 409; giữ invalid quantity là lỗi input riêng.
 * Hoàn thành: một winner, stock conservation và status conflict 409; HTTP capstone chưa thuộc B11.</p>
 */
public final class Ex01_StockRace {
    private Ex01_StockRace() {}
    public static final Integer NAIVE_SUCCESSFUL_ORDERS = null;
    public static final Integer Q3_CONDITIONAL_UPDATE_AFFECTED_ROWS_WHEN_EMPTY = null;
    // Provided topic-local optimistic mapping; version column belongs only to this lab schema.
    @Entity(name = "StockProduct") @Table(name = "products")
    public static class Product {
        @Id public Long id;
        @Column(nullable = false) public int stock;
        @Version @Column(nullable = false) public long version;
        public Product() {}
    }
    @Configuration(proxyBeanMethods = false) @EnableTransactionManagement
    public static class Transactions {}
    public static AnnotationConfigApplicationContext context(DataSource dataSource, Runnable beforeWrite) {
        throw new UnsupportedOperationException("TODO B11");
    }
    public static boolean unsafeBuy(Connection connection, int quantity, Runnable afterRead) throws SQLException {
        throw new UnsupportedOperationException("TODO B11");
    }
    public static boolean optimisticBuy(Session session, int quantity, Runnable afterRead) {
        throw new UnsupportedOperationException("TODO B11");
    }
    public static int conflictStatus() {
        throw new UnsupportedOperationException("TODO B11");
    }
    public static class PurchaseService {
        private final JdbcTemplate jdbc;
        private final Runnable beforeWrite;
        public PurchaseService(JdbcTemplate jdbc, Runnable beforeWrite) { this.jdbc = jdbc; this.beforeWrite = beforeWrite; }
        @Transactional(timeout = 10) public boolean buy(int quantity) {
            throw new UnsupportedOperationException("TODO B11");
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
