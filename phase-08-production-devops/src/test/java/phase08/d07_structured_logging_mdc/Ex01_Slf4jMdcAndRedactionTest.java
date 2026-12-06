package phase08.d07_structured_logging_mdc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import phase08.d07_structured_logging_mdc.Ex01_Slf4jMdcAndRedaction.LogSanitizer;
import phase08.d07_structured_logging_mdc.Ex01_Slf4jMdcAndRedaction.RequestLoggingContext;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_Slf4jMdcAndRedactionTest {

    private Logger logbackLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attachAppender() {
        MDC.clear();
        logbackLogger = (Logger) LoggerFactory.getLogger(Ex01_Slf4jMdcAndRedaction.class);
        appender = new ListAppender<>();
        appender.start();
        logbackLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        MDC.clear();
        if (logbackLogger != null && appender != null) {
            logbackLogger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    @DisplayName("Q1 dự đoán: thiếu dọn MDC trong finally làm rò rỉ sang request kế tiếp")
    void q01_mdcLeakPrediction() {
        assertPrediction(
                "Q1_MISSING_MDC_CLEANUP_LEAKS_TO_NEXT_REQUEST",
                true,
                Ex01_Slf4jMdcAndRedaction.Q1_MISSING_MDC_CLEANUP_LEAKS_TO_NEXT_REQUEST,
                "Thread pool tái sử dụng worker thread nên ThreadLocal MDC còn sót lại.");
    }

    @Test
    @DisplayName("Q2 dự đoán: nối chuỗi log.debug đánh giá biểu thức trước khi kiểm tra log level")
    void q02_parameterizedLoggingPrediction() {
        assertPrediction(
                "Q2_CONCAT_EVALUATES_BEFORE_LEVEL_CHECK",
                true,
                Ex01_Slf4jMdcAndRedaction.Q2_CONCAT_EVALUATES_BEFORE_LEVEL_CHECK,
                "Java đánh giá đối số phương thức trước khi gọi SLF4J Logger.debug.");
    }

    @Test
    @DisplayName("Q3: kiểm tra trường correlation traceId trong MDC snapshot")
    void q03_structuredFormatCheck() {
        assertTrue(Ex01_Slf4jMdcAndRedaction.hasStructuredCorrelationFields(Map.of("traceId", "tr-123")));
        assertFalse(Ex01_Slf4jMdcAndRedaction.hasStructuredCorrelationFields(Map.of()));
    }

    @Test
    @DisplayName("Q4: Logback ListAppender ghi nhận MDC đúng trong scope và dọn sạch kể cả khi task ném lỗi")
    void q04_runWithTraceRecordsMdcAndCleansUpOnException() {
        RequestLoggingContext.runWithTrace("trace-101", "user-7", () -> {
            assertEquals("trace-101", MDC.get("traceId"));
            assertEquals("user-7", MDC.get("userId"));
        });
        assertNull(MDC.get("traceId"));
        assertFalse(appender.list.isEmpty());
        assertEquals("trace-101", appender.list.get(0).getMDCPropertyMap().get("traceId"));

        MDC.put("existing", "keep-me");
        assertThrows(IllegalStateException.class,
                () -> RequestLoggingContext.runWithTrace("trace-err", null, () -> {
                    throw new IllegalStateException("boom");
                }));
        assertEquals("keep-me", MDC.get("existing"));
        assertNull(MDC.get("traceId"));
    }

    @Test
    @DisplayName("Q4: wrapWithMdc truyền traceId sang worker thread và không làm bẩn thread đó sau khi xong")
    void q04_wrapWithMdcPropagatesToWorkerAndRestoresWorker() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            AtomicReference<String> seenOnWorker = new AtomicReference<>();
            RequestLoggingContext.runWithTrace("trace-async-9", "u-9", () -> {
                Runnable wrapped = RequestLoggingContext.wrapWithMdc(() -> seenOnWorker.set(MDC.get("traceId")));
                Future<?> future = pool.submit(wrapped);
                try {
                    future.get(3, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            });
            assertEquals("trace-async-9", seenOnWorker.get());

            String afterTask = pool.submit(() -> MDC.get("traceId")).get(3, TimeUnit.SECONDS);
            assertNull(afterTask, "Worker thread không được giữ sót traceId sau khi tác vụ kết thúc.");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Q4: LogSanitizer chống CRLF log injection và redact sensitive headers")
    void q04_logSanitizerNeutralizesCrlfAndRedactsSecrets() {
        assertEquals("order ok  FAKE INFO hacked",
                LogSanitizer.sanitizeForLog("order ok\r\nFAKE INFO hacked"));

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer top-secret-jwt");
        headers.put("X-Api-Key", "ak_live_999");
        headers.put("Cookie", "sid=abc");
        headers.put("X-Request-Id", "req-1\nforged");

        Map<String, String> sanitized = LogSanitizer.redactSensitiveHeaders(headers);
        assertEquals("[REDACTED]", sanitized.get("Authorization"));
        assertEquals("[REDACTED]", sanitized.get("X-Api-Key"));
        assertEquals("[REDACTED]", sanitized.get("Cookie"));
        assertEquals("req-1 forged", sanitized.get("X-Request-Id"));

        assertThrows(IllegalArgumentException.class, () -> LogSanitizer.redactSensitiveHeaders(null));
        assertThrows(IllegalArgumentException.class, () -> RequestLoggingContext.runWithTrace(" ", "u1", () -> {}));
    }

    @Test
    @DisplayName("Q5: từ chối ghi raw password, token, secret, card")
    void q05_sensitiveDataPolicyCheck() {
        assertTrue(Ex01_Slf4jMdcAndRedaction.isSafeToLogRaw("orderId"));
        assertFalse(Ex01_Slf4jMdcAndRedaction.isSafeToLogRaw("accessToken"));
        assertFalse(Ex01_Slf4jMdcAndRedaction.isSafeToLogRaw("dbPassword"));
    }
}
