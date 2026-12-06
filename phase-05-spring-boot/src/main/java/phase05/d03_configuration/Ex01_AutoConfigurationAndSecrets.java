package phase05.d03_configuration;

import java.util.Arrays;
import java.util.Map;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <h2>Chủ đề 3 — Auto-configuration, profile và secrets</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §3 Auto-configuration, profiles và cấu hình an toàn,
 * Q1–Q5 và B03.</p>
 * <p>Tiên quyết: bean condition, property và profile.</p>
 * <p>Cách làm: làm lần lượt từng câu; chạy test tương ứng trong
 * {@code Ex01_AutoConfigurationAndSecretsTest}. Không đọc secret của máy cá nhân.</p>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Điều kiện nào thường khiến auto-configuration tạo hoặc bỏ qua bean?
 *   Bắt đầu   : đọc {@code GreetingAutoConfiguration} ({@code @ConditionalOnMissingBean(GreetingPort.class)})
 *               và {@code UserGreetingConfiguration}; khi đăng ký cả {@code UserGreetingConfiguration}
 *               trước {@code GreetingAutoConfiguration} trong {@code AnnotationConfigApplicationContext},
 *               dự đoán {@code GreetingPort.message()} trả về giá trị nào qua
 *               {@code Q1_WINNER_WHEN_CUSTOM_BEAN_REGISTERED} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_conditionalOnMissingBeanBacksOffForCustomBean}.
 *   Hoàn thành khi: test {@code q01_conditionalOnMissingBeanBacksOffForCustomBean} xanh và viết xong {@code ANSWER Q1}.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Khi cấu hình không như mong đợi, tìm bằng chứng ở đâu trước khi thêm bean mới?
 *   Hoàn thành khi: viết xong {@code ANSWER Q2}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Profile khác secret management thế nào?
 *   Hoàn thành khi: viết xong {@code ANSWER Q3}.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Vì sao giá trị mặc định an toàn khác với hard-code credential?
 *   Hoàn thành khi: viết xong {@code ANSWER Q4}.
 * <p>
 * Q5 [CODE] Nên phản ứng thế nào khi thiếu signing key ở môi trường production?
 *   Bắt đầu   : hoàn thiện {@code databaseUrl}, {@code productionSigningKey} (B03) và
 *               {@code validateStartupConfig} (Q5) để fail-fast khi thiếu cấu hình bắt buộc mà
 *               không bao giờ làm lộ giá trị secret trong thông điệp lỗi.
 *   Kiểm chứng: chạy {@code b03_*} và {@code q05_*}.
 *   Hoàn thành khi: mọi test xanh và viết xong {@code ANSWER Q5}.
 */
public final class Ex01_AutoConfigurationAndSecrets {
    private Ex01_AutoConfigurationAndSecrets() {}

    /** Q1 dự đoán: khi user đã đăng ký {@code GreetingPort} bean, auto-configuration lùi lại (back off). */
    public static final String Q1_WINNER_WHEN_CUSTOM_BEAN_REGISTERED = "custom"; // SOLUTION-VALUE

    @FunctionalInterface
    public interface GreetingPort {
        String message();
    }

    @AutoConfiguration
    public static class GreetingAutoConfiguration {
        @Bean
        @ConditionalOnMissingBean(GreetingPort.class)
        public GreetingPort greetingPort() {
            return () -> "auto-default";
        }
    }

    @Configuration(proxyBeanMethods = false)
    public static class UserGreetingConfiguration {
        @Bean
        public GreetingPort customGreetingPort() {
            return () -> "custom";
        }
    }

    /**
     * B03: chọn URL database theo profile được phép.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Chỉ chấp nhận {@code profile} là {@code "local"} hoặc {@code "test"}; {@code null} hoặc
     *       profile khác (ví dụ {@code "production"}) phải ném {@code IllegalStateException}.</li>
     *   <li>Nếu {@code properties == null} hoặc key {@code "db." + profile + ".url"} thiếu/blank,
     *       ném {@code IllegalStateException}.</li>
     *   <li>Hợp lệ thì trả về giá trị đã {@code trim()}.</li>
     * </ul>
     */
    public static String databaseUrl(String profile, Map<String, String> properties) {
        // SOLUTION-BEGIN throw B03
        if (!"local".equals(profile) && !"test".equals(profile)) {
            throw new IllegalStateException("Expected local or test profile");
        }
        if (properties == null) {
            throw new IllegalStateException("Missing database properties");
        }
        String value = properties.get("db." + profile + ".url");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing database URL for profile " + profile);
        }
        return value.trim();
        // SOLUTION-END
    }

    /**
     * B03: đọc signing key tường minh; không chấp nhận giá trị yếu hoặc làm lộ secret trong exception.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Đọc key {@code "app.signing-key"} từ {@code properties}.</li>
     *   <li>Nếu {@code properties == null}, key thiếu, blank, hoặc độ dài {@code < 32} ký tự,
     *       ném {@code IllegalStateException}.</li>
     *   <li>Thông điệp của {@code IllegalStateException} tuyệt đối KHÔNG được chứa giá trị secret đầu vào.</li>
     * </ul>
     */
    public static String productionSigningKey(Map<String, String> properties) {
        // SOLUTION-BEGIN throw B03
        if (properties == null) {
            throw new IllegalStateException("Missing app.signing-key");
        }
        String value = properties.get("app.signing-key");
        if (value == null || value.isBlank() || value.length() < 32) {
            throw new IllegalStateException("Invalid or missing app.signing-key (minimum 32 characters)");
        }
        return value;
        // SOLUTION-END
    }

    /**
     * Q5: fail-fast khi khởi động ở profile {@code prod} nếu thiếu secret bắt buộc.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Nếu {@code env == null}, ném {@code IllegalStateException}.</li>
     *   <li>Kiểm tra {@code env.get("SPRING_PROFILES_ACTIVE")}: nếu chứa token {@code "prod"}
     *       (so khớp theo từng phần tử tách bởi dấu {@code ","} sau khi {@code trim()}), bắt buộc cả hai biến
     *       {@code "DB_PASSWORD"} và {@code "JWT_SIGNING_KEY"} phải non-null và non-blank;
     *       thiếu/blank biến nào thì ném {@code IllegalStateException} chỉ nêu tên biến thiếu,
     *       không chứa giá trị secret nào trong thông điệp lỗi.</li>
     *   <li>Nếu active profile không phải {@code "prod"} (hoặc không đặt), không ném lỗi.</li>
     * </ul>
     */
    public static void validateStartupConfig(Map<String, String> env) {
        // SOLUTION-BEGIN throw Q5
        if (env == null) {
            throw new IllegalStateException("Environment map must not be null");
        }
        String activeProfiles = env.get("SPRING_PROFILES_ACTIVE");
        boolean isProd = activeProfiles != null && Arrays.stream(activeProfiles.split(","))
                .map(String::trim)
                .anyMatch("prod"::equals);
        if (!isProd) {
            return;
        }
        String dbPassword = env.get("DB_PASSWORD");
        if (dbPassword == null || dbPassword.isBlank()) {
            throw new IllegalStateException("Missing required prod env: DB_PASSWORD");
        }
        String jwtSigningKey = env.get("JWT_SIGNING_KEY");
        if (jwtSigningKey == null || jwtSigningKey.isBlank()) {
            throw new IllegalStateException("Missing required prod env: JWT_SIGNING_KEY");
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Bean conditions dựa trên classpath, property và @ConditionalOnMissingBean quyết định tạo hoặc bỏ qua bean mặc định.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Kiểm tra condition evaluation report (--debug), PropertySources và cấu hình thực tế trước khi thêm bean đối kháng.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Profile tách biệt cấu hình theo môi trường (ví dụ URL local/test); secret management cung cấp và xoay vòng credential tách khỏi repo.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Giá trị mặc định an toàn chỉ dùng cho local/dev và không mang quyền thật; hard-code credential làm lộ khóa và khó xoay vòng.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Fail fast ngay khi khởi động bằng IllegalStateException nêu tên cấu hình thiếu, không rơi về key giả và không log giá trị secret.
 * SOLUTION-END
 */
