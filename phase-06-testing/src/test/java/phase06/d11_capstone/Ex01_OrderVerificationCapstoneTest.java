package phase06.d11_capstone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.ArgumentCaptor;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.ConcurrencyOutcome;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.Coupon;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.CouponMinimumNotMetException;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.ExpiredCouponException;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.InMemoryReservationStore;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.InsufficientStockException;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.NotificationPort;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.PostgresReservationRepository;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.PricingPolicy;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.ReservationApplicationService;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.ReservationRecord;
import phase06.d11_capstone.Ex01_OrderVerificationCapstone.ReserveCommand;
import phase06.support.PostgresFixture;

@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
@Timeout(60)
class Ex01_OrderVerificationCapstoneTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    static PostgresFixture fixture;
    static DataSource ds;

    @BeforeAll
    static void startPostgres() {
        fixture = PostgresFixture.shared();
        ds = fixture.dataSource();
    }

    @BeforeEach
    void resetCleanPublicSchema() throws SQLException {
        fixture.reset("", "");
    }

    @Test
    @DisplayName("B1: PricingPolicy unit & BVA (quantity 1..100, hạn coupon theo Clock, ngưỡng tối thiểu)")
    void b01_pricingPolicyUnitAndBoundaries() {
        Coupon validAtBoundary = new Coupon("SAVE20", 20, 1000L, NOW);
        assertEquals(200L, PricingPolicy.calculateDiscountedTotal(200L, 1, null, FIXED_CLOCK));
        assertEquals(800L, PricingPolicy.calculateDiscountedTotal(500L, 2, validAtBoundary, FIXED_CLOCK));
        assertEquals(16000L, PricingPolicy.calculateDiscountedTotal(200L, 100, validAtBoundary, FIXED_CLOCK));

        Coupon expiredOneMsAgo = new Coupon("OLD10", 10, 0L, NOW.minusMillis(1));
        assertThrows(ExpiredCouponException.class,
                () -> PricingPolicy.calculateDiscountedTotal(500L, 2, expiredOneMsAgo, FIXED_CLOCK));

        Coupon highMin = new Coupon("BIG50", 50, 5000L, NOW.plusSeconds(60));
        assertThrows(CouponMinimumNotMetException.class,
                () -> PricingPolicy.calculateDiscountedTotal(500L, 2, highMin, FIXED_CLOCK));

        assertThrows(IllegalArgumentException.class,
                () -> PricingPolicy.calculateDiscountedTotal(500L, 0, null, FIXED_CLOCK));
        assertThrows(IllegalArgumentException.class,
                () -> PricingPolicy.calculateDiscountedTotal(500L, 101, null, FIXED_CLOCK));
    }

    @Test
    @DisplayName("B2: ReservationApplicationService idempotent (không notify trùng) và cô lập lỗi NotificationPort")
    void b02_applicationServiceIdempotencyAndNotificationIsolation() {
        InMemoryReservationStore store = new InMemoryReservationStore();
        store.seedProduct(1L, 1000L, 10);
        NotificationPort notifier = mock(NotificationPort.class);

        ReservationApplicationService service =
                new ReservationApplicationService(store, notifier, FIXED_CLOCK);
        Coupon coupon = new Coupon("VIP10", 10, 1000L, NOW.plusSeconds(300));

        ReservationRecord first = service.reserve(new ReserveCommand("idem-1", 1L, 2, coupon));
        assertFalse(first.alreadyProcessed());
        assertTrue(first.notificationDelivered());
        assertEquals(1800L, first.totalCents());
        assertEquals(8, store.stockOf(1L));

        // Lặp lại cùng idempotencyKey -> không trừ thêm kho và không gọi notifyReserved lần 2.
        ReservationRecord duplicate = service.reserve(new ReserveCommand("idem-1", 1L, 2, coupon));
        assertTrue(duplicate.alreadyProcessed());
        assertEquals(8, store.stockOf(1L));

        ArgumentCaptor<Long> totalCaptor = ArgumentCaptor.forClass(Long.class);
        verify(notifier, times(1)).notifyReserved(anyLong(), anyLong(), anyInt(), totalCaptor.capture());
        assertEquals(1800L, totalCaptor.getValue());

        // Khi notifier ném lỗi ở đơn mới -> reservation vẫn giữ, notificationDelivered = false.
        doThrow(new IllegalStateException("webhook timeout"))
                .when(notifier)
                .notifyReserved(anyLong(), anyLong(), anyInt(), anyLong());
        ReservationRecord isolated = service.reserve(new ReserveCommand("idem-2", 1L, 1, null));
        assertFalse(isolated.alreadyProcessed());
        assertFalse(isolated.notificationDelivered());
        assertEquals(7, store.stockOf(1L));
    }

    @Test
    @DisplayName("B3: Flyway + PostgresReservationRepository ghi bền vững, idempotent và kiểm chứng trên connection độc lập")
    void b03_postgresRepositoryPersistsAndIsIdempotent() throws SQLException {
        MigrateResult migrate1 = Ex01_OrderVerificationCapstone.migrateCapstoneSchema(ds);
        assertEquals(1, migrate1.migrationsExecuted);
        MigrateResult migrate2 = Ex01_OrderVerificationCapstone.migrateCapstoneSchema(ds);
        assertEquals(0, migrate2.migrationsExecuted);

        long productId;
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO products(sku, price_cents, stock) VALUES ('CAP-SKU', 2500, 5) RETURNING id")) {
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                productId = rs.getLong(1);
            }
        }

        PostgresReservationRepository repo = new PostgresReservationRepository(ds, FIXED_CLOCK);
        ReservationRecord created = repo.reserve(productId, 2, "pg-idem-1", null);
        assertFalse(created.alreadyProcessed());
        assertEquals(5000L, created.totalCents());

        ReservationRecord replay = repo.reserve(productId, 2, "pg-idem-1", null);
        assertTrue(replay.alreadyProcessed());
        assertEquals(created.reservationId(), replay.reservationId());

        // Đọc kiểm chứng từ connection độc lập: stock phải còn đúng 3 (chỉ trừ 1 lần).
        try (Connection observer = ds.getConnection();
             PreparedStatement ps = observer.prepareStatement("SELECT stock FROM products WHERE id = ?")) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(3, rs.getInt("stock"));
            }
        }

        assertThrows(InsufficientStockException.class,
                () -> repo.reserve(productId, 4, "pg-idem-too-many", null));
    }

    @Test
    @DisplayName("B4: 2 connection đồng thời tranh tồn kho bằng CyclicBarrier không bao giờ oversell")
    void b04_concurrentConnectionsNeverOversellStock() throws Exception {
        Ex01_OrderVerificationCapstone.migrateCapstoneSchema(ds);
        long productId;
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO products(sku, price_cents, stock) VALUES ('RACE-SKU', 1000, 5) RETURNING id")) {
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                productId = rs.getLong(1);
            }
        }

        PostgresReservationRepository repo = new PostgresReservationRepository(ds, FIXED_CLOCK);
        CyclicBarrier barrier = new CyclicBarrier(2);
        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger stockFailures = new AtomicInteger(0);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Void> w1 = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                try {
                    repo.reserve(productId, 3, "race-key-1", null);
                    successes.incrementAndGet();
                } catch (InsufficientStockException expected) {
                    stockFailures.incrementAndGet();
                }
                return null;
            };
            Callable<Void> w2 = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                try {
                    repo.reserve(productId, 3, "race-key-2", null);
                    successes.incrementAndGet();
                } catch (InsufficientStockException expected) {
                    stockFailures.incrementAndGet();
                }
                return null;
            };

            List<Future<Void>> futures = pool.invokeAll(List.of(w1, w2), 20, TimeUnit.SECONDS);
            for (Future<Void> f : futures) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }

        ConcurrencyOutcome outcome =
                Ex01_OrderVerificationCapstone.summarizeRaceResults(successes.get(), stockFailures.get());
        assertEquals(1, outcome.successCount());
        assertEquals(1, outcome.insufficientStockCount());

        // Conservation invariant trên connection độc lập: initialStock(5) == finalStock(2) + reservedSum(3).
        try (Connection observer = ds.getConnection();
             PreparedStatement pPs = observer.prepareStatement("SELECT stock FROM products WHERE id = ?");
             PreparedStatement rPs = observer.prepareStatement(
                     "SELECT COALESCE(SUM(quantity), 0) FROM reservations WHERE product_id = ?")) {
            pPs.setLong(1, productId);
            rPs.setLong(1, productId);
            try (ResultSet pRs = pPs.executeQuery(); ResultSet rRs = rPs.executeQuery()) {
                pRs.next();
                rRs.next();
                int finalStock = pRs.getInt(1);
                int reservedSum = rRs.getInt(1);
                assertEquals(2, finalStock);
                assertEquals(3, reservedSum);
                assertEquals(5, finalStock + reservedSum);
            }
        }
    }

    @Test
    @DisplayName("B5: resetCapstoneData và seedProduct cho phép chạy lại độc lập với ID = 1")
    void b05_resetCapstoneDataAllowsOrderIndependentRerun() throws SQLException {
        Ex01_OrderVerificationCapstone.migrateCapstoneSchema(ds);
        long firstId = Ex01_OrderVerificationCapstone.seedProduct(ds, "RESET-SKU", 1500L, 4);
        assertEquals(1L, firstId);

        PostgresReservationRepository repo = new PostgresReservationRepository(ds, FIXED_CLOCK);
        repo.reserve(firstId, 1, "before-reset-key", null);

        Ex01_OrderVerificationCapstone.resetCapstoneData(ds);
        long afterResetId = Ex01_OrderVerificationCapstone.seedProduct(ds, "RESET-SKU", 1500L, 4);
        assertEquals(1L, afterResetId, "Sau TRUNCATE ... RESTART IDENTITY, ID và UNIQUE key phải dùng lại sạch sẽ.");
    }
}
