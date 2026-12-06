package phase08.d10_config_probes_shutdown;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase08.d10_config_probes_shutdown.Ex01_ProbesConfigAndGracefulDrain.GracefulLifecycleCoordinator;
import phase08.d10_config_probes_shutdown.Ex01_ProbesConfigAndGracefulDrain.ShutdownReport;
import phase08.d10_config_probes_shutdown.Ex01_ProbesConfigAndGracefulDrain.StartupConfigValidator;
import phase08.d10_config_probes_shutdown.Ex01_ProbesConfigAndGracefulDrain.State;
import phase08.d10_config_probes_shutdown.Ex01_ProbesConfigAndGracefulDrain.ValidatedConfig;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ProbesConfigAndGracefulDrainTest {

    @Test
    @DisplayName("Q1 dự đoán: Readiness 503 chỉ rút pod khỏi load balancer, không restart pod")
    void q01_readinessVsLivenessPrediction() {
        assertPrediction(
                "Q1_READINESS_FAILURE_RESTARTS_POD",
                false,
                Ex01_ProbesConfigAndGracefulDrain.Q1_READINESS_FAILURE_RESTARTS_POD,
                "Readiness fail chỉ ngưng nhận traffic mới; chỉ Liveness fail mới restart container.");
    }

    @Test
    @DisplayName("Q2 dự đoán: kiểm tra DB trong Liveness gây restart storm khi DB chậm")
    void q02_dbInLivenessTrapPrediction() {
        assertPrediction(
                "Q2_DB_IN_LIVENESS_CAUSES_RESTART_STORM",
                true,
                Ex01_ProbesConfigAndGracefulDrain.Q2_DB_IN_LIVENESS_CAUSES_RESTART_STORM,
                "DB lag làm hàng loạt pod cùng fail liveness và restart đồng thời.");
    }

    @Test
    @DisplayName("Q3: chỉ Readiness được kiểm tra dependency DB, không đặt trong Liveness")
    void q03_probeResponsibilityCheck() {
        assertTrue(Ex01_ProbesConfigAndGracefulDrain.shouldCheckDatabaseInProbe("readiness"));
        assertFalse(Ex01_ProbesConfigAndGracefulDrain.shouldCheckDatabaseInProbe("liveness"));
    }

    @Test
    @DisplayName("Q4: StartupConfigValidator kiểm tra fail-fast env hợp lệ và từ chối secret yếu ở prod")
    void q04_startupConfigValidatorFailsFast() {
        ValidatedConfig ok = StartupConfigValidator.validate(Map.of(
                "APP_ENV", "prod",
                "DB_URL", "jdbc:postgresql://postgres:5432/orders",
                "SHUTDOWN_TIMEOUT_MS", "15000",
                "ADMIN_TOKEN", "prod-99a8b7c6d5e4f3a2"));
        assertEquals("prod", ok.appEnv());
        assertEquals(Duration.ofSeconds(15), ok.shutdownTimeout());

        assertThrows(IllegalArgumentException.class, () -> StartupConfigValidator.validate(Map.of(
                "APP_ENV", "prod",
                "DB_URL", "postgres://bad-scheme",
                "SHUTDOWN_TIMEOUT_MS", "500",
                "ADMIN_TOKEN", "changeme-dev-token")));
    }

    @Test
    @DisplayName("Q4: GracefulLifecycleCoordinator chặn traffic mới khi drain, chờ in-flight xong rồi mới đóng resource")
    void q04_gracefulCoordinatorDrainsInFlightBeforeClosing() throws Exception {
        GracefulLifecycleCoordinator coordinator = new GracefulLifecycleCoordinator();
        assertTrue(coordinator.isLive());
        assertFalse(coordinator.isReady(), "STARTING chưa sẵn sàng nhận traffic.");

        coordinator.markReady();
        assertTrue(coordinator.isReady());
        assertTrue(coordinator.tryEnterRequest(), "Request 1 vào lúc READY phải được chấp nhận.");

        coordinator.setDependencyHealthy(false);
        assertFalse(coordinator.isReady(), "Dependency lỗi phải chuyển readiness thành false.");
        assertFalse(coordinator.tryEnterRequest());
        coordinator.setDependencyHealthy(true);
        assertTrue(coordinator.isReady());

        AtomicInteger closedCount = new AtomicInteger(0);
        CountDownLatch shutdownStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<ShutdownReport> reportFuture = executor.submit(() -> {
                shutdownStarted.countDown();
                return coordinator.initiateShutdown(Duration.ofSeconds(2), closedCount::incrementAndGet);
            });
            assertTrue(shutdownStarted.await(1, TimeUnit.SECONDS));
            // Chờ tới khi coordinator chuyển sang DRAINING (hoặc STOPPED)
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
            while (coordinator.currentState() == State.READY && System.nanoTime() < deadline) {
                Thread.onSpinWait();
            }

            assertFalse(coordinator.isReady(), "Đang DRAINING thì isReady phải false ngay.");
            assertFalse(coordinator.tryEnterRequest(), "Không được nhận request mới khi DRAINING.");
            assertEquals(0, closedCount.get(), "Chưa được đóng resource khi vẫn còn in-flight request.");

            coordinator.leaveRequest();
            ShutdownReport report = reportFuture.get(2, TimeUnit.SECONDS);
            assertEquals(new ShutdownReport(true, 0), report);
            assertEquals(1, closedCount.get());
            assertFalse(coordinator.isLive());
            assertEquals(State.STOPPED, coordinator.currentState());

            // Idempotent shutdown lần 2 không đóng lại resources
            ShutdownReport second = coordinator.initiateShutdown(Duration.ofSeconds(1), closedCount::incrementAndGet);
            assertEquals(new ShutdownReport(true, 0), second);
            assertEquals(1, closedCount.get());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("Q4: initiateShutdown báo timeout khi in-flight không kết thúc kịp nhưng vẫn đóng resource")
    void q04_gracefulCoordinatorReportsTimeoutWhenRequestStuck() {
        GracefulLifecycleCoordinator coordinator = new GracefulLifecycleCoordinator();
        coordinator.markReady();
        assertTrue(coordinator.tryEnterRequest());

        AtomicInteger closedCount = new AtomicInteger(0);
        ShutdownReport report = coordinator.initiateShutdown(Duration.ofMillis(30), closedCount::incrementAndGet);
        assertFalse(report.drainedCleanly());
        assertEquals(1, report.remainingInFlight());
        assertEquals(1, closedCount.get(), "Resource vẫn phải được đóng kể cả khi hết drainTimeout.");
    }

    @Test
    @DisplayName("Q5: Blue-Green yêu cầu gấp đôi hạ tầng trong lúc chuyển traffic")
    void q05_releaseStrategyCheck() {
        assertTrue(Ex01_ProbesConfigAndGracefulDrain.requiresDoubleComputeDuringDeploy("blue-green"));
        assertFalse(Ex01_ProbesConfigAndGracefulDrain.requiresDoubleComputeDuringDeploy("rolling"));
    }
}
