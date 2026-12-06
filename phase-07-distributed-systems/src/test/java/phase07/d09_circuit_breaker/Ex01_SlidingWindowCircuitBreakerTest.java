package phase07.d09_circuit_breaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase07.support.Predictions.assertPrediction;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.BreakerConfig;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.BreakerGoal;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.BreakerState;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.BusinessValidationException;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.CircuitOpenException;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.Counting4xxRisk;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.DownstreamException;
import phase07.d09_circuit_breaker.Ex01_SlidingWindowCircuitBreaker.SlidingWindowCircuitBreaker;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_SlidingWindowCircuitBreakerTest {

    @Test
    @DisplayName("Q1 dự đoán: mục tiêu fail-fast và bảo vệ downstream của Circuit Breaker")
    void q01_prediction() {
        assertPrediction(
                "Q1_CIRCUIT_BREAKER_GOAL",
                BreakerGoal.FAIL_FAST_AND_PROTECT_DEGRADED_DOWNSTREAM,
                Ex01_SlidingWindowCircuitBreaker.Q1_CIRCUIT_BREAKER_GOAL,
                "Circuit Breaker ngắt mạch để fail-fast và giảm tải cho downstream đang suy giảm.");
    }

    @Test
    @DisplayName("Q2 dự đoán: trạng thái chuyển tiếp sau openWaitMillis")
    void q02_prediction() {
        assertPrediction(
                "Q2_STATE_AFTER_OPEN_WAIT",
                BreakerState.HALF_OPEN,
                Ex01_SlidingWindowCircuitBreaker.Q2_STATE_AFTER_OPEN_WAIT,
                "Hết thời gian chờ OPEN sẽ mở hé sang HALF_OPEN để thăm dò.");
    }

    @Test
    @DisplayName("Q3: SlidingWindowCircuitBreaker đóng -> mở (lỗi + slow-call) -> HALF_OPEN -> đóng lại")
    void q03_slidingWindowTransitionsClosedOpenHalfOpenAndDetectsSlowCalls() {
        AtomicLong clock = new AtomicLong(1_000L);
        BreakerConfig cfg = new BreakerConfig(4, 4, 50, 5_000L, 2, 200L);
        SlidingWindowCircuitBreaker cb = new SlidingWindowCircuitBreaker(cfg, clock::get);

        // 2 call đầu đều lỗi nhưng chưa đủ minimumCalls = 4 -> vẫn CLOSED
        for (int i = 0; i < 2; i++) {
            assertThrows(DownstreamException.class, () -> cb.execute(() -> {
                throw new DownstreamException("503");
            }));
        }
        assertEquals(BreakerState.CLOSED, cb.state());

        // 1 call nhanh thành công, 1 call chậm (>= 200ms) -> 3/4 lỗi+slow = 75% >= 50% -> OPEN!
        assertEquals("ok", cb.execute(() -> "ok"));
        assertEquals("slow-ok", cb.execute(() -> {
            clock.addAndGet(250L);
            return "slow-ok";
        }));
        assertEquals(BreakerState.OPEN, cb.state());

        // Khi OPEN, fail-fast không hề gọi supplier
        AtomicInteger downstreamCalls = new AtomicInteger();
        assertThrows(CircuitOpenException.class, () -> cb.execute(() -> {
            downstreamCalls.incrementAndGet();
            return "should-not-run";
        }));
        assertEquals(0, downstreamCalls.get());

        // Qua 5_000ms -> HALF_OPEN; thử 1 call lỗi -> quay ngay về OPEN
        clock.addAndGet(5_000L);
        assertEquals(BreakerState.HALF_OPEN, cb.state());
        assertThrows(DownstreamException.class, () -> cb.execute(() -> {
            throw new DownstreamException("still-down");
        }));
        assertEquals(BreakerState.OPEN, cb.state());

        // Chờ thêm 5_000ms -> HALF_OPEN; 2 probe thành công -> CLOSED
        clock.addAndGet(5_000L);
        assertEquals("probe-1", cb.execute(() -> "probe-1"));
        assertEquals(BreakerState.HALF_OPEN, cb.state());
        assertEquals("probe-2", cb.execute(() -> "probe-2"));
        assertEquals(BreakerState.CLOSED, cb.state());
    }

    @Test
    @DisplayName("Q4: BusinessValidationException (4xx) bị bỏ qua không bao giờ làm mở mạch")
    void q04_business4xxExceptionsNeverTripCircuitBreaker() {
        assertFalse(Ex01_SlidingWindowCircuitBreaker.isCountedAsDownstreamFailure(
                new BusinessValidationException("invalid coupon")));
        assertTrue(Ex01_SlidingWindowCircuitBreaker.isCountedAsDownstreamFailure(
                new DownstreamException("502 bad gateway")));

        AtomicLong clock = new AtomicLong(0L);
        BreakerConfig cfg = new BreakerConfig(4, 4, 50, 5_000L, 1, 200L);
        SlidingWindowCircuitBreaker cb = new SlidingWindowCircuitBreaker(cfg, clock::get);

        assertEquals("ok", cb.execute(() -> "ok"));
        for (int i = 0; i < 10; i++) {
            assertThrows(BusinessValidationException.class, () -> cb.execute(() -> {
                throw new BusinessValidationException("bad-request");
            }));
        }
        assertEquals(BreakerState.CLOSED, cb.state(), "Lỗi 4xx từ client tuyệt đối không được mở mạch.");
        assertEquals("healthy", cb.execute(() -> "healthy"));
    }

    @Test
    @DisplayName("Q5 dự đoán: rủi ro khi tính lỗi 4xx vào failure rate của breaker")
    void q05_prediction() {
        assertPrediction(
                "Q5_COUNTING_4XX_RISK",
                Counting4xxRisk.CLIENT_ERRORS_FALSELY_TRIP_BREAKER_FOR_ALL_USERS,
                Ex01_SlidingWindowCircuitBreaker.Q5_COUNTING_4XX_RISK,
                "Lỗi nhập sai từ một client sẽ làm breaker mở nhầm cho toàn bộ hệ thống.");
    }
}
