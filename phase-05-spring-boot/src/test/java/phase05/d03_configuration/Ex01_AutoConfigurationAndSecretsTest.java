package phase05.d03_configuration;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase05.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_AutoConfigurationAndSecretsTest {

    private static final String HINT_Q1 =
            "@ConditionalOnMissingBean(GreetingPort.class) sẽ lùi lại khi context đã có GreetingPort từ UserGreetingConfiguration.";

    @Test
    @DisplayName("Q1 dự đoán: @ConditionalOnMissingBean lùi lại khi đã có custom bean")
    void q01_conditionalOnMissingBeanBacksOffForCustomBean() {
        try (var autoOnly = new AnnotationConfigApplicationContext(
                Ex01_AutoConfigurationAndSecrets.GreetingAutoConfiguration.class)) {
            assertEquals("auto-default",
                    autoOnly.getBean(Ex01_AutoConfigurationAndSecrets.GreetingPort.class).message());
        }

        try (var overridden = new AnnotationConfigApplicationContext(
                Ex01_AutoConfigurationAndSecrets.UserGreetingConfiguration.class,
                Ex01_AutoConfigurationAndSecrets.GreetingAutoConfiguration.class)) {
            String actual = overridden.getBean(Ex01_AutoConfigurationAndSecrets.GreetingPort.class).message();
            assertPrediction("Q1_WINNER_WHEN_CUSTOM_BEAN_REGISTERED", actual,
                    Ex01_AutoConfigurationAndSecrets.Q1_WINNER_WHEN_CUSTOM_BEAN_REGISTERED, HINT_Q1);
        }
    }

    @Test
    @DisplayName("B03: databaseUrl chọn URL theo profile local/test và từ chối profile lạ hoặc thiếu URL")
    void b03_databaseUrlSelectsLocalOrTestAndRejectsMissing() {
        Map<String, String> settings = Map.of(
                "db.local.url", "jdbc:postgresql://localhost/phase05_local_lab",
                "db.test.url", "jdbc:postgresql://localhost/phase05_test_lab");

        assertEquals("jdbc:postgresql://localhost/phase05_local_lab",
                Ex01_AutoConfigurationAndSecrets.databaseUrl("local", settings));
        assertEquals("jdbc:postgresql://localhost/phase05_test_lab",
                Ex01_AutoConfigurationAndSecrets.databaseUrl("test", settings));

        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.databaseUrl(null, settings));
        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.databaseUrl("production", settings));
        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.databaseUrl("test", Map.of()));
        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.databaseUrl("test", Map.of("db.test.url", "  ")));
        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.databaseUrl("local", null));
    }

    @Test
    @DisplayName("B03: productionSigningKey đòi hỏi tối thiểu 32 ký tự và không làm lộ secret trong lỗi")
    void b03_productionSigningKeyRequiresAtLeast32CharsAndNeverLeaksSecret() {
        String validKey = "test-only-signing-key-32-chars-minimum!";
        assertEquals(validKey, Ex01_AutoConfigurationAndSecrets.productionSigningKey(
                Map.of("app.signing-key", validKey)));

        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.productionSigningKey(null));
        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.productionSigningKey(Map.of()));
        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.productionSigningKey(Map.of("app.signing-key", " ")));

        String weakSecret = "weak-placeholder-12345";
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.productionSigningKey(
                        Map.of("app.signing-key", weakSecret)));
        assertFalse(failure.getMessage().contains(weakSecret),
                "Thông điệp exception không được echo giá trị secret yếu.");
    }

    @Test
    @DisplayName("Q5: validateStartupConfig fail-fast khi profile prod thiếu DB_PASSWORD hoặc JWT_SIGNING_KEY")
    void q05_validateStartupConfigFailsFastInProdWithoutSecrets() {
        assertDoesNotThrow(() -> Ex01_AutoConfigurationAndSecrets.validateStartupConfig(
                Map.of("SPRING_PROFILES_ACTIVE", "local")));
        assertDoesNotThrow(() -> Ex01_AutoConfigurationAndSecrets.validateStartupConfig(
                Map.of("SPRING_PROFILES_ACTIVE", "prod",
                        "DB_PASSWORD", "super-secret-db-pass",
                        "JWT_SIGNING_KEY", "super-secret-jwt-key-32-chars-minimum")));

        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.validateStartupConfig(null));
        assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.validateStartupConfig(
                        Map.of("SPRING_PROFILES_ACTIVE", "prod",
                                "JWT_SIGNING_KEY", "super-secret-jwt-key-32-chars-minimum")));
        IllegalStateException missingJwt = assertThrows(IllegalStateException.class,
                () -> Ex01_AutoConfigurationAndSecrets.validateStartupConfig(
                        Map.of("SPRING_PROFILES_ACTIVE", "test, prod",
                                "DB_PASSWORD", "super-secret-db-pass",
                                "JWT_SIGNING_KEY", "  ")));
        assertFalse(missingJwt.getMessage().contains("super-secret-db-pass"),
                "Thông điệp lỗi không được chứa secret của biến khác.");
    }
}
