package phase06.d06_time_random_determinism;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase06.support.Predictions.assertPrediction;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase06.d06_time_random_determinism.Ex01_EliminatingFlakiness.AsyncJobCoordinator;
import phase06.d06_time_random_determinism.Ex01_EliminatingFlakiness.DeterministicCouponValidator;
import phase06.d06_time_random_determinism.Ex01_EliminatingFlakiness.DeterministicIdempotencyKeyGenerator;
import phase06.d06_time_random_determinism.Ex01_EliminatingFlakiness.OrderIndependentRateLimiter;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_EliminatingFlakinessTest {

    private static final String HINT_Q1 =
            "2026-06-01T17:30:00Z + 7 giờ = 2026-06-02T00:30:00+07:00 (đã sang ngày hôm sau).";

    @Test
    @DisplayName("Q1 dự đoán: cùng Instant 17:30Z ở Asia/Ho_Chi_Minh nhảy sang ngày 2026-06-02")
    void q01_midnightTimezoneBoundaryPrediction() {
        Instant instant = Instant.parse("2026-06-01T17:30:00Z");
        LocalDate utcDate = instant.atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate hcmDate = instant.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        boolean crossesDay = hcmDate.isAfter(utcDate);

        assertPrediction("Q1_HCM_CROSSES_TO_NEXT_CALENDAR_DAY", crossesDay,
                Ex01_EliminatingFlakiness.Q1_HCM_CROSSES_TO_NEXT_CALENDAR_DAY, HINT_Q1);
    }

    @Test
    @DisplayName("Q2: Clock.fixed và ZoneId tường minh giữ test ổn định dù Surefire chạy ở Pacific/Chatham")
    void q02_deterministicCouponValidatorWithFixedClock() {
        Instant expiresAt = Instant.parse("2026-06-01T17:30:00Z");
        Clock atExpiry = Clock.fixed(expiresAt, ZoneOffset.UTC);
        Clock oneMsAfter = Clock.fixed(expiresAt.plusMillis(1), ZoneOffset.UTC);

        DeterministicCouponValidator hcmValidator =
                new DeterministicCouponValidator(atExpiry, ZoneId.of("Asia/Ho_Chi_Minh"));
        assertTrue(hcmValidator.isActive(expiresAt));
        assertTrue(hcmValidator.isExpiringOnLocalDate(expiresAt, LocalDate.of(2026, 6, 2)));
        assertFalse(hcmValidator.isExpiringOnLocalDate(expiresAt, LocalDate.of(2026, 6, 1)));

        DeterministicCouponValidator expiredValidator =
                new DeterministicCouponValidator(oneMsAfter, ZoneId.of("Asia/Ho_Chi_Minh"));
        assertFalse(expiredValidator.isActive(expiresAt));
        assertThrows(IllegalArgumentException.class, () -> expiredValidator.isActive(null));
    }

    @Test
    @DisplayName("Q3: inject UUID supplier và sequence supplier cho kết quả lặp lại 100%")
    void q03_deterministicIdempotencyKeyGenerator() {
        UUID fixedUuid1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID fixedUuid2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
        AtomicLong seq = new AtomicLong(10);
        AtomicBoolean toggle = new AtomicBoolean(false);

        DeterministicIdempotencyKeyGenerator gen = new DeterministicIdempotencyKeyGenerator(
                () -> toggle.getAndSet(true) ? fixedUuid2 : fixedUuid1,
                seq::incrementAndGet
        );

        assertEquals("req-11-00000000-0000-0000-0000-000000000001", gen.nextKey());
        assertEquals("req-12-00000000-0000-0000-0000-000000000002", gen.nextKey());
    }

    @Test
    @DisplayName("Q4: AsyncJobCoordinator dùng CountDownLatch thay cho Thread.sleep")
    void q04_asyncJobCoordinatorUsesLatchNotSleep() {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            AtomicBoolean executed = new AtomicBoolean(false);
            boolean completed = AsyncJobCoordinator.submitAndAwait(
                    pool, () -> executed.set(true), Duration.ofSeconds(2));
            assertTrue(completed);
            assertTrue(executed.get());

            CountDownLatch unblockSlowTask = new CountDownLatch(1);
            boolean timedOut = AsyncJobCoordinator.submitAndAwait(
                    pool,
                    () -> {
                        try {
                            unblockSlowTask.await(2, TimeUnit.SECONDS);
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                        }
                    },
                    Duration.ofMillis(40)
            );
            assertFalse(timedOut, "Task chưa xong trong 40ms phải trả false khi timeout.");
            unblockSlowTask.countDown();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Q5 (ca A): instance rate limiter độc lập không bị test khác làm bẩn state")
    void q05_orderIndependentRateLimiter_caseA() {
        Clock fixed = Clock.fixed(Instant.parse("2026-06-01T10:00:00Z"), ZoneOffset.UTC);
        OrderIndependentRateLimiter limiter = new OrderIndependentRateLimiter(fixed, 2);

        assertTrue(limiter.allowRequest("client-shared-name"));
        assertTrue(limiter.allowRequest("client-shared-name"));
        assertFalse(limiter.allowRequest("client-shared-name"));
    }

    @Test
    @DisplayName("Q5 (ca B): cùng clientId ở test khác vẫn có hạn mức sạch nhờ không dùng static state")
    void q05_orderIndependentRateLimiter_caseB() {
        Clock fixed = Clock.fixed(Instant.parse("2026-06-01T10:00:00Z"), ZoneOffset.UTC);
        OrderIndependentRateLimiter limiter = new OrderIndependentRateLimiter(fixed, 2);

        assertTrue(limiter.allowRequest("client-shared-name"));
        assertTrue(limiter.allowRequest("client-shared-name"));
        assertFalse(limiter.allowRequest("client-shared-name"));
    }
}
