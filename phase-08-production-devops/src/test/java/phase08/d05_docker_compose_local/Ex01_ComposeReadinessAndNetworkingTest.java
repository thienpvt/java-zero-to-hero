package phase08.d05_docker_compose_local;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase08.d05_docker_compose_local.Ex01_ComposeReadinessAndNetworking.ComposeConfigValidator;
import phase08.d05_docker_compose_local.Ex01_ComposeReadinessAndNetworking.ComposeFinding;
import phase08.d05_docker_compose_local.Ex01_ComposeReadinessAndNetworking.DependencyCondition;
import phase08.d05_docker_compose_local.Ex01_ComposeReadinessAndNetworking.Rule;
import phase08.d05_docker_compose_local.Ex01_ComposeReadinessAndNetworking.ServiceSpec;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ComposeReadinessAndNetworkingTest {

    @Test
    @DisplayName("Q1 dự đoán: depends_on dạng ngắn không đợi DB sẵn sàng nhận query")
    void q01_shortDependsOnPrediction() {
        assertPrediction(
                "Q1_SHORT_DEPENDS_ON_WAITS_READY",
                false,
                Ex01_ComposeReadinessAndNetworking.Q1_SHORT_DEPENDS_ON_WAITS_READY,
                "Chỉ condition: service_healthy mới đợi healthcheck pass.");
    }

    @Test
    @DisplayName("Q2 dự đoán: localhost bên trong container app không chạm tới container postgres")
    void q02_containerLocalhostTrapPrediction() {
        assertPrediction(
                "Q2_LOCALHOST_REACHES_SIBLING_CONTAINER",
                false,
                Ex01_ComposeReadinessAndNetworking.Q2_LOCALHOST_REACHES_SIBLING_CONTAINER,
                "Mỗi container có loopback riêng; phải dùng service DNS postgres:5432.");
    }

    @Test
    @DisplayName("Q3: named volume giữ dữ liệu qua docker compose down")
    void q03_volumePersistenceCheck() {
        assertTrue(Ex01_ComposeReadinessAndNetworking.survivesComposeDownWithoutVolumeFlag(true));
        assertFalse(Ex01_ComposeReadinessAndNetworking.survivesComposeDownWithoutVolumeFlag(false));
    }

    @Test
    @DisplayName("Q4: ComposeConfigValidator cho qua stack chuẩn và phát hiện đúng 4 lỗi")
    void q04_validatorAcceptsCleanStackAndFlagsTraps() {
        ServiceSpec cleanPostgres = new ServiceSpec(
                "postgres",
                Map.of("POSTGRES_DB", "orders"),
                List.of("127.0.0.1:5432:5432"),
                Map.of(),
                true,
                List.of("pgdata:/var/lib/postgresql/data"));
        ServiceSpec cleanApp = new ServiceSpec(
                "app",
                Map.of("DB_URL", "jdbc:postgresql://postgres:5432/orders"),
                List.of("8080:8080"),
                Map.of("postgres", DependencyCondition.SERVICE_HEALTHY),
                true,
                List.of());
        assertEquals(List.of(), ComposeConfigValidator.validate(List.of(cleanPostgres, cleanApp)));

        ServiceSpec brokenPostgres = new ServiceSpec(
                "postgres",
                Map.of(),
                List.of("5432:5432"),
                Map.of(),
                false,
                List.of());
        ServiceSpec brokenApp = new ServiceSpec(
                "app",
                Map.of("DB_URL", "jdbc:postgresql://localhost:5432/orders"),
                List.of(),
                Map.of("postgres", DependencyCondition.SERVICE_STARTED),
                false,
                List.of());
        List<ComposeFinding> expected = List.of(
                new ComposeFinding(Rule.PUBLIC_BIND_INTERNAL_PORT, "postgres:5432:5432"),
                new ComposeFinding(Rule.STATEFUL_WITHOUT_VOLUME, "postgres"),
                new ComposeFinding(Rule.LOCALHOST_DB_URL, "app.DB_URL"),
                new ComposeFinding(Rule.DEPENDS_WITHOUT_HEALTHCHECK, "app->postgres"));
        assertEquals(expected, ComposeConfigValidator.validate(List.of(brokenPostgres, brokenApp)));
    }

    @Test
    @DisplayName("Q4: ComposeConfigValidator từ chối danh sách rỗng hoặc null")
    void q04_validatorRejectsInvalidInput() {
        ServiceSpec valid = new ServiceSpec("api", Map.of(), List.of("8080:8080"), Map.of(), true, List.of());
        assertEquals(List.of(), ComposeConfigValidator.validate(List.of(valid)));

        assertThrows(IllegalArgumentException.class, () -> ComposeConfigValidator.validate(List.of()));
        assertThrows(IllegalArgumentException.class, () -> ComposeConfigValidator.validate(null));
    }

    @Test
    @DisplayName("Q5: Compose không thay thế production multi-node orchestrator")
    void q05_localVsProductionBoundaryCheck() {
        assertFalse(Ex01_ComposeReadinessAndNetworking.supportsMultiNodeProductionScheduling(true));
        assertTrue(Ex01_ComposeReadinessAndNetworking.supportsMultiNodeProductionScheduling(false));
    }
}
