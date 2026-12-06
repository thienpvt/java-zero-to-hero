package phase05.d16_actuator;

import java.util.Map;
import java.util.logging.Logger;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.server.resource.BearerTokenError;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;

/**
 * <h2>Chủ đề 16 — Actuator, health và logging tối thiểu</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §16, Q1–Q5, B16.
 * Tiên quyết: Java 21, HTTP, Spring Security/JUnit, PostgreSQL thật.</p>
 * <p>IntelliJ: mở {@code Ex01_HealthAndLoggingTest}, điền {@code Q1_*}/{@code Q4_*} và hoàn thiện
 * {@code properties} và {@code security} rồi chạy test. Chỉ cấu hình explicit của topic;
 * không scan {@code phase05} hoặc dùng identity provider mạng.</p>
 *
 * <h3>Contract cần cài đặt (B16)</h3>
 * <ul>
 *   <li>{@code properties(boolean localLab)}:
 *       {@code management.endpoints.web.exposure.include} = {@code "health,metrics"} khi {@code localLab == true}
 *       và {@code "health"} khi {@code localLab == false};
 *       {@code management.endpoint.health.show-details} = {@code "never"};
 *       {@code management.endpoint.health.probes.enabled} = {@code true};
 *       {@code server.address} = {@code "127.0.0.1"}.</li>
 *   <li>{@code security(HttpSecurity, JwtDecoder)}: stateless ({@code SessionCreationPolicy.STATELESS}),
 *       tắt CSRF cho API Bearer-only; phân quyền route:
 *       {@code /actuator/health}, {@code /actuator/health/**} và {@code DispatcherType.ERROR} -&gt; {@code permitAll()};
 *       {@code GET /actuator/metrics}, {@code GET /actuator/metrics/**} và {@code /actuator/**} -&gt; {@code SCOPE_metrics.read};
 *       {@code GET /api/products} -&gt; {@code SCOPE_products.read};
 *       {@code anyRequest().denyAll()}.</li>
 *   <li>Contract lỗi &amp; logging:
 *       trên {@code 401} (both {@code exceptionHandling} và {@code oauth2ResourceServer}), loại bỏ
 *       {@code error_description} khỏi {@code BearerTokenError}/{@code OAuth2Error} (giữ nguyên
 *       {@code error="invalid_token"}/errorCode, status, uri, scope), ủy quyền cho
 *       {@code BearerTokenAuthenticationEntryPoint}; nếu lỗi không phải {@code OAuth2AuthenticationException}
 *       (thiếu header hoặc dùng {@code Basic}) thì đặt {@code WWW-Authenticate: Bearer};
 *       trả {@code Content-Type: application/problem+json} body {@code 401} và ghi log
 *       {@code "security.authentication_failed"} qua {@code java.util.logging.Logger} không chứa token/secret.
 *       Trên {@code 403}, ủy quyền {@code BearerTokenAccessDeniedHandler}, trả {@code application/problem+json}
 *       body {@code 403} và ghi log {@code "security.access_denied"} không lộ token/secret.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] Liveness khác readiness thế nào?
 * <p>Dự đoán {@code Q1_TRANSIENT_DOWNSTREAM_FLAP_SHOULD_FAIL_LIVENESS} (dependency chập chờn tạm thời
 * có nên làm fail liveness probe không); kiểm chứng khi {@code ReadinessState.REFUSING_TRAFFIC} làm
 * {@code /actuator/health/readiness} trả 503 trong khi {@code /actuator/health/liveness} vẫn 200.</p>
 * <p>
 * Q2 [CODE] Vì sao không expose mọi actuator endpoint ra internet?
 * <p>Cài đặt {@code properties(boolean)} và {@code security(HttpSecurity, JwtDecoder)} sao cho
 * chỉ {@code health} (hoặc {@code health,metrics} ở {@code localLab}) được expose và yêu cầu
 * {@code SCOPE_metrics.read} cho metrics.</p>
 * <p>
 * Q3 [TỰ TRẢ LỜI] Vì sao dependency failure không phải lúc nào cũng nên làm liveness fail?
 * <p>Đối chiếu kết quả probe Q1 với rủi ro restart storm và ghi vào ANSWER Q3.</p>
 * <p>
 * Q4 [THÍ NGHIỆM] Label metric theo user ID gây vấn đề gì?
 * <p>Dự đoán {@code Q4_USER_ID_METRIC_TAG_BOUNDED_CARDINALITY}; quan sát timer
 * {@code hikaricp.connections.acquire} chỉ gắn tag {@code pool} cố định thay vì user ID.</p>
 * <p>
 * Q5 [CODE] Dữ liệu nào không được ghi vào log?
 * <p>Cài đặt entry point / access denied handler trong {@code security} loại {@code error_description}
 * và chỉ log event code an toàn ({@code security.authentication_failed}, {@code security.access_denied}).</p>
 */
public final class Ex01_HealthAndLogging {
    private Ex01_HealthAndLogging() {}
    public static final Boolean Q1_TRANSIENT_DOWNSTREAM_FLAP_SHOULD_FAIL_LIVENESS = false; // SOLUTION-VALUE
    public static final Boolean Q4_USER_ID_METRIC_TAG_BOUNDED_CARDINALITY = false; // SOLUTION-VALUE

    public static Map<String, Object> properties(boolean localLab) {
        // SOLUTION-BEGIN throw B16
        return Map.of("management.endpoints.web.exposure.include", localLab ? "health,metrics" : "health",
                "management.endpoint.health.show-details", "never",
                "management.endpoint.health.probes.enabled", true,
                "server.address", "127.0.0.1");
        // SOLUTION-END
    }

    public static SecurityFilterChain security(HttpSecurity http, JwtDecoder decoder) throws Exception {
        // SOLUTION-BEGIN throw B16
        var bearer401 = new BearerTokenAuthenticationEntryPoint();
        var bearer403 = new BearerTokenAccessDeniedHandler();
        org.springframework.security.web.AuthenticationEntryPoint unauthorized = (request, response, failure) -> {
            var safeFailure = failure;
            if (failure instanceof OAuth2AuthenticationException oauth) {
                var error = oauth.getError();
                OAuth2Error safeError = error instanceof BearerTokenError bearer
                        ? new BearerTokenError(error.getErrorCode(), bearer.getHttpStatus(), null, error.getUri(), bearer.getScope())
                        : new OAuth2Error(error.getErrorCode(), null, error.getUri());
                safeFailure = new OAuth2AuthenticationException(safeError);
            }
            bearer401.commence(request, response, safeFailure);
            // No OAuth2 failure means no Bearer credential, not an invalid token; lab has no metadata endpoint.
            if (!(failure instanceof OAuth2AuthenticationException)) response.setHeader("WWW-Authenticate", "Bearer");
            response.setContentType("application/problem+json");
            response.getWriter().write("{\"type\":\"urn:phase05:authentication\",\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Authentication is required.\"}");
            Logger.getLogger(Ex01_HealthAndLogging.class.getName()).warning("security.authentication_failed");
        };
        org.springframework.security.web.access.AccessDeniedHandler forbidden = (request, response, failure) -> {
            bearer403.handle(request, response, failure);
            response.setContentType("application/problem+json");
            response.getWriter().write("{\"type\":\"urn:phase05:forbidden\",\"title\":\"Forbidden\",\"status\":403,\"detail\":\"Permission is required.\"}");
            Logger.getLogger(Ex01_HealthAndLogging.class.getName()).warning("security.access_denied");
        };
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/metrics", "/actuator/metrics/**").hasAuthority("SCOPE_metrics.read")
                        .requestMatchers(HttpMethod.GET, "/api/products").hasAuthority("SCOPE_products.read")
                        .requestMatchers("/actuator/**").hasAuthority("SCOPE_metrics.read")
                        .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
                .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.decoder(decoder))
                        .authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden)).build();
        // SOLUTION-END
    }

    @RestController
    public static class Products {
        @GetMapping("/api/products")
        public Map<String, String> products() { return Map.of("name", "test-product"); }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Liveness hỏi process còn sống/cần restart; readiness hỏi có nhận traffic không. ACCEPTING_TRAFFIC và REFUSING_TRAFFIC thay readiness, không tự đổi liveness.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Management có dữ liệu vận hành nhạy cảm. Default chỉ health; local-lab mới metrics ở loopback/test scope và cần SCOPE_metrics.read, không expose wildcard.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Dependency chập chờn không nhất thiết process hỏng. Gắn dependency vào liveness có thể gây restart storm; readiness có thể từ chối traffic độc lập.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * User ID tạo cardinality không bị chặn, tốn bộ nhớ/storage và lộ PII. Dùng bounded pool tag; acquisition timer COUNT/TOTAL_TIME seconds, không usage hoặc HTTP latency.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không log password, credential, Bearer token, signing key, secret, payload/PII nhạy cảm hoặc response body. Log event code/status an toàn, không echo exception/request values.
 * SOLUTION-END
 */
