package phase05.d12_aop;

import static org.junit.jupiter.api.Assertions.*;
import static phase05.support.Predictions.assertPrediction;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.aop.support.AopUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import phase05.support.PostgresFixture;

@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ProxyBoundaryTest {
    private static final String HINT_Q1 =
            "Spring AOP chỉ chặn lời gọi từ bên ngoài đi vào proxy bean; self-invocation qua this bỏ qua proxy nên không có transaction.";
    private static final String HINT_Q4 =
            "safeLog chỉ xuất operation thuộc allowlist (login hoặc place-order), tuyệt đối không ghi header Authorization, Bearer token, password hay body.";

    static PostgresFixture db;
    JdbcTemplate jdbc;
    @BeforeAll static void start() { db = PostgresFixture.shared(); }
    @BeforeEach void reset() throws Exception {
        db.reset("create table audit_events(label varchar(100) not null)", "");
        jdbc = new JdbcTemplate(db.dataSource());
    }

    @Test void q01_inspectsRealProxyAndSelfInvocation() {
        try (var context = Ex01_ProxyBoundary.context(db.dataSource())) {
            var worker = context.getBean(Ex01_ProxyBoundary.Worker.class);
            var caller = context.getBean(Ex01_ProxyBoundary.Caller.class);
            assertTrue(AopUtils.isAopProxy(worker));
            assertTrue(caller.externalActive());
            boolean selfActive = worker.selfActive();
            assertPrediction("SELF_HAS_TRANSACTION",
                    selfActive, Ex01_ProxyBoundary.SELF_HAS_TRANSACTION, HINT_Q1);
            assertFalse(selfActive);
        }
    }

    @Test void q02_existingTransactionAdviceIsCrossCuttingBoundary() {
        try (var context = Ex01_ProxyBoundary.context(db.dataSource())) {
            var caller = context.getBean(Ex01_ProxyBoundary.Caller.class);
            caller.externalSuccess();
            assertEquals(1, rows());
            assertThrows(IllegalStateException.class, caller::externalFailure);
            assertEquals(1, rows());
        }
    }

    @Test void b12_selfInvocationLeavesAutocommitWriteUnlikeExternalCall() {
        try (var context = Ex01_ProxyBoundary.context(db.dataSource())) {
            var worker = context.getBean(Ex01_ProxyBoundary.Worker.class);
            assertTrue(worker.transactionActive());
            worker.success();
            assertEquals(1, rows());
            assertThrows(IllegalStateException.class, worker::selfFailure);
            assertEquals(2, rows());
        }
    }

    @Test void q05_testActualAdviceAndSafeLogOutput() {
        try (var context = Ex01_ProxyBoundary.context(db.dataSource())) {
            assertTrue(context.getBean(Ex01_ProxyBoundary.Caller.class).externalActive());
        }
        String secret = "SENTINEL_PASSWORD_42";
        String token = "SENTINEL_TOKEN_99";
        String email = "private@example.test";
        String log = Ex01_ProxyBoundary.safeLog(new Ex01_ProxyBoundary.RequestBody("login", secret, token, email));
        assertEquals("operation=login", log);
        assertFalse(log.contains(secret)); assertFalse(log.contains(token)); assertFalse(log.contains(email));
        assertEquals("operation=unknown", Ex01_ProxyBoundary.safeLog(
                new Ex01_ProxyBoundary.RequestBody(secret + "\n" + token, secret, token, email)));
    }

    @Test void q04_safeLogNeverLeaksBearerTokenOrPassword() {
        String log = Ex01_ProxyBoundary.safeLog(new Ex01_ProxyBoundary.RequestBody(
                "login", "\"password\":\"123\"", "Authorization: Bearer secret-jwt", "private@example.test"));
        assertEquals("operation=login", log);
        assertFalse(log.contains("Bearer"));
        assertFalse(log.contains("secret-jwt"));
        assertFalse(log.contains("123"));
        assertFalse(log.contains("password"));
        assertPrediction("Q4_SAFE_LOG_CONTAINS_BEARER_TOKEN",
                log.contains("secret-jwt"), Ex01_ProxyBoundary.Q4_SAFE_LOG_CONTAINS_BEARER_TOKEN, HINT_Q4);
        assertEquals("operation=unknown", Ex01_ProxyBoundary.safeLog(new Ex01_ProxyBoundary.RequestBody(
                "Authorization: Bearer secret-jwt", "\"password\":\"123\"", "secret-jwt", "private@example.test")));
    }

    @Test void q04_experimentRuns() {
        System.out.println(Ex01_ProxyBoundary.safeLog(new Ex01_ProxyBoundary.RequestBody("login", "not-logged", "not-logged", "not-logged")));
    }
    int rows() { return jdbc.queryForObject("select count(*) from audit_events", Integer.class); }
}
