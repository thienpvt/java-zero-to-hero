package phase05.d12_aop;

import javax.sql.DataSource;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * <h2>Chủ đề 12 — AOP và cross-cutting concern</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §12, Q1–Q5, B12. Tiên quyết: Spring bean, proxy, transaction.</p>
 * <p>B12: mở {@code Worker} trong IntelliJ, hoàn thiện B12; điền hai hằng số dự đoán
 * {@code SELF_HAS_TRANSACTION} và {@code Q4_SAFE_LOG_CONTAINS_BEARER_TOKEN}; chạy {@code Ex01_ProxyBoundaryTest}.
 * Debugger xem {@code AopUtils} và {@code transactionActive}. {@code Caller} là bean khác, không có aspect mới hoặc scan rộng.</p>
 * <p>Contract cần đạt cho B12:</p>
 * <ul>
 *   <li>{@code context(DataSource)}: đăng ký {@code Transactions.class}, {@code DataSourceTransactionManager},
 *   {@code Worker}, {@code Caller} rồi {@code refresh()}.</li>
 *   <li>{@code Worker}: {@code transactionActive()} ({@code @Transactional}) trả {@code TransactionSynchronizationManager.isActualTransactionActive()};
 *   {@code selfActive()} gọi {@code transactionActive()} trực tiếp (self-invocation);
 *   {@code success()} ({@code @Transactional}) chèn {@code 'success'} vào {@code audit_events};
 *   {@code failure()} ({@code @Transactional}) chèn {@code 'before-failure'} vào {@code audit_events} rồi ném {@code IllegalStateException};
 *   {@code selfFailure()} gọi {@code failure()} trực tiếp qua {@code this} (bỏ qua proxy nên autocommit giữ lại row).</li>
 *   <li>{@code Caller}: gọi {@code worker.transactionActive()}, {@code worker.success()}, {@code worker.failure()} qua proxy bean.</li>
 *   <li>{@code safeLog(RequestBody)}: chỉ xuất {@code "operation=" + op} cho allowlist {@code {"login", "place-order"}},
 *   mọi giá trị khác hoặc {@code request == null} xuất {@code "operation=unknown"}; KHÔNG bao giờ ghi raw headers,
 *   Bearer token, password, email hay body.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao proxy không tự intercept lời gọi nội bộ cùng object?
 * <p>Điền {@code SELF_HAS_TRANSACTION}; đọc Spring AOP proxying, breakpoint this-call.
 * Hoàn thành: externalActive true còn selfActive false qua proxy thật.</p>
 * <p>
 * Q2 [CODE] Khi nào AOP phù hợp hơn lời gọi method tường minh?
 * <p>Mở Caller.externalFailure và transaction advice có sẵn; đọc TransactionInterceptor.
 * Hoàn thành: cross-cutting transaction rollback thực tế, business call vẫn tường minh.</p>
 * <p>
 * Q3 [TỰ TRẢ LỜI] Dấu hiệu nào cho thấy aspect đang che giấu business flow?
 * <p>Mở ANSWER Q3; debugger truy vết Caller/Worker. Đọc Spring AOP advice ordering.
 * Hoàn thành: nêu dấu hiệu side effect/order khó tìm, không dùng test no-op để chấm lý thuyết.</p>
 * <p>
 * Q4 [THÍ NGHIỆM] Vì sao log toàn bộ request body nguy hiểm?
 * <p>Điền {@code Q4_SAFE_LOG_CONTAINS_BEARER_TOKEN}, chạy smoke Q4 và test với Bearer token/password sentinel, xem output;
 * đọc logging data minimization. Hoàn thành: ghi quan sát vào ANSWER Q4; không log body rồi redact bằng regex tổng quát.</p>
 * <p>
 * Q5 [CODE] Nên kiểm chứng transaction/security aspect ở test nào?
 * <p>Mở test Q5/B12; kiểm tra bean từ context và dữ liệu commit qua connection khác.
 * Hoàn thành: real transaction advice và sentinel redaction; security/filter thật thuộc d13/d14.</p>
 */
public final class Ex01_ProxyBoundary {
    private Ex01_ProxyBoundary() {}
    public static final Boolean SELF_HAS_TRANSACTION = null;
    public static final Boolean Q4_SAFE_LOG_CONTAINS_BEARER_TOKEN = null;
    public record RequestBody(String operation, String password, String token, String email) {}
    @Configuration(proxyBeanMethods = false) @EnableTransactionManagement
    public static class Transactions {}
    public static AnnotationConfigApplicationContext context(DataSource dataSource) {
        throw new UnsupportedOperationException("TODO B12");
    }
    public static String safeLog(RequestBody request) {
        throw new UnsupportedOperationException("TODO B12");
    }
    public static class Worker {
        private final JdbcTemplate jdbc;
        public Worker(JdbcTemplate jdbc) { this.jdbc = jdbc; }
        @Transactional public boolean transactionActive() {
            throw new UnsupportedOperationException("TODO B12");
        }
        public boolean selfActive() {
            throw new UnsupportedOperationException("TODO B12");
        }
        @Transactional public void success() {
            throw new UnsupportedOperationException("TODO B12");
        }
        @Transactional public void failure() {
            throw new UnsupportedOperationException("TODO B12");
        }
        public void selfFailure() {
            throw new UnsupportedOperationException("TODO B12");
        }
    }
    public static class Caller {
        private final Worker worker;
        public Caller(Worker worker) { this.worker = worker; }
        public boolean externalActive() {
            throw new UnsupportedOperationException("TODO B12");
        }
        public void externalSuccess() {
            throw new UnsupportedOperationException("TODO B12");
        }
        public void externalFailure() {
            throw new UnsupportedOperationException("TODO B12");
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
