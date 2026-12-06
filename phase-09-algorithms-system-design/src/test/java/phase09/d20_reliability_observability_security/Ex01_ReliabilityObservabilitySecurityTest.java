package phase09.d20_reliability_observability_security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d20_reliability_observability_security.Ex01_ReliabilityObservabilitySecurity.SimpleCircuitBreaker;
import phase09.d20_reliability_observability_security.Ex01_ReliabilityObservabilitySecurity.State;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ReliabilityObservabilitySecurityTest {

    private static final String HINT_Q2 =
            "Khi probe trong HALF_OPEN thất bại, circuit breaker phải mở lại (OPEN) ngay để bảo vệ dependency.";
    private static final String HINT_Q3 =
            "100_000 userId khác nhau tạo ra 100_000 time series riêng biệt ngay cả với một endpoint.";

    @Test
    @DisplayName("Q2 dự đoán: probe lỗi ở HALF_OPEN đẩy circuit breaker về lại OPEN")
    void q02_halfOpenFailureReopensBreaker_prediction() {
        AtomicLong now = new AtomicLong(1_000L);
        SimpleCircuitBreaker breaker = new SimpleCircuitBreaker(2, 5_000L, now::get);

        assertThrows(IllegalStateException.class, () -> breaker.execute(() -> {
            throw new IllegalStateException("downstream-1");
        }));
        assertThrows(IllegalStateException.class, () -> breaker.execute(() -> {
            throw new IllegalStateException("downstream-2");
        }));
        assertEquals(State.OPEN, breaker.currentState());

        now.set(6_000L);
        assertEquals(State.HALF_OPEN, breaker.currentState());

        assertThrows(IllegalStateException.class, () -> breaker.execute(() -> {
            throw new IllegalStateException("probe-failed");
        }));
        assertPrediction("Q2_BREAKER_STATE_ON_HALF_OPEN_FAILURE", breaker.currentState(),
                Ex01_ReliabilityObservabilitySecurity.Q2_BREAKER_STATE_ON_HALF_OPEN_FAILURE, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: gắn userId vào metric label tạo 100_000 time series")
    void q03_highCardinalityMetricSeries_prediction() {
        assertPrediction("Q3_METRIC_SERIES_WITH_USER_ID_LABEL", 100_000,
                Ex01_ReliabilityObservabilitySecurity.Q3_METRIC_SERIES_WITH_USER_ID_LABEL, HINT_Q3);
    }

    @Test
    @DisplayName("B1 code: SimpleCircuitBreaker mở mạch không gọi action và hồi phục khi probe thành công")
    void b01_circuitBreaker_openBlocksAndHalfOpenRecovers() {
        AtomicLong now = new AtomicLong(100L);
        SimpleCircuitBreaker breaker = new SimpleCircuitBreaker(2, 500L, now::get);
        AtomicInteger calls = new AtomicInteger();

        for (int i = 0; i < 2; i++) {
            assertThrows(IllegalArgumentException.class, () -> breaker.execute(() -> {
                calls.incrementAndGet();
                throw new IllegalArgumentException("fail");
            }));
        }
        assertEquals(State.OPEN, breaker.currentState());
        assertThrows(IllegalStateException.class, () -> breaker.execute(() -> {
            calls.incrementAndGet();
            return "never";
        }));
        // Action không bị gọi khi mạch đang OPEN.
        assertEquals(2, calls.get());

        now.set(600L);
        assertEquals(State.HALF_OPEN, breaker.currentState());
        assertEquals("ok", breaker.execute(() -> {
            calls.incrementAndGet();
            return "ok";
        }));
        assertEquals(State.CLOSED, breaker.currentState());
        assertEquals(3, calls.get());
    }

    @Test
    @DisplayName("B1 code: sanitizeLogEntry chống CRLF log injection và che secret không phân biệt hoa thường")
    void b01_sanitizeLogEntry_crlfAndSecretRedaction() {
        String entry = Ex01_ReliabilityObservabilitySecurity.sanitizeLogEntry(
                "cid-1\r\nFAKE",
                "order failed\nfor retry",
                Map.of(
                        "Authorization", "Bearer abc.def",
                        "api_Token", "secret-tok",
                        "dbPassword", "pw123",
                        "clientSecret", "shh",
                        "status", "503\r\n"
                ));

        assertFalse(entry.contains("\r"));
        assertFalse(entry.contains("\n"));
        assertFalse(entry.contains("Bearer abc.def"));
        assertFalse(entry.contains("secret-tok"));
        assertFalse(entry.contains("pw123"));
        assertFalse(entry.contains("shh"));
        assertTrue(entry.contains("corr=cid-1__FAKE"));
        assertTrue(entry.contains("Authorization=[REDACTED]"));
        assertTrue(entry.contains("api_Token=[REDACTED]"));
        assertTrue(entry.contains("dbPassword=[REDACTED]"));
        assertTrue(entry.contains("clientSecret=[REDACTED]"));
        assertTrue(entry.contains("status=503__"));

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_ReliabilityObservabilitySecurity.sanitizeLogEntry(" ", "msg", Map.of()));
        assertThrows(NullPointerException.class,
                () -> Ex01_ReliabilityObservabilitySecurity.sanitizeLogEntry("cid", null, Map.of()));
    }
}
