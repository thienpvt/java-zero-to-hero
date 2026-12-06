package phase05.d14_oauth_jwt;

import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * <h2>Chủ đề 14 — OAuth2, OIDC, JWT và ranh giới token</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §14, Q1–Q5, B14.
 * Tiên quyết: Java 21, HTTP, Spring Security/JUnit.</p>
 * <p>IntelliJ: mở {@code Ex01_TokenBoundaryTest}, điền các hằng số dự đoán {@code Q1_*}/{@code Q2_*},
 * hoàn thiện {@code decoder} (B14) và {@code jwtAuthenticationConverter} (Q3) rồi chạy test.
 * Chỉ cấu hình explicit của topic; không scan {@code phase05} hoặc dùng identity provider mạng.</p>
 *
 * <h3>Contract cần cài đặt (B14 &amp; Q3)</h3>
 * <ul>
 *   <li>{@code decoder(RSAPublicKey key, Clock clock, String issuer, String audience)}:
 *       từ chối {@code key == null} hoặc {@code clock == null} ({@code NullPointerException});
 *       từ chối {@code issuer}/{@code audience} null hoặc blank ({@code IllegalArgumentException});
 *       chỉ chấp nhận chữ ký {@code SignatureAlgorithm.RS256} (từ chối {@code RS384}/{@code RS512}/{@code HS256});
 *       dùng {@code JwtTimestampValidator(Duration.ofSeconds(60))} với {@code clock} được truyền vào;
 *       bắt buộc {@code exp != null}, {@code iss} khớp {@code issuer} ({@code JwtIssuerValidator}),
 *       và {@code aud != null && aud.contains(audience)}.</li>
 *   <li>{@code jwtAuthenticationConverter()} (Q3): map claim chuẩn {@code scope}/{@code scp} sang
 *       {@code SCOPE_<value>} qua {@code JwtGrantedAuthoritiesConverter}, đồng thời map claim
 *       tùy biến {@code "roles"} (nếu có) dạng {@code Collection<String>} sang
 *       {@code ROLE_<UPPERCASE>} theo {@code Locale.ROOT} (trim); từ chối {@code "roles"} không phải
 *       {@code Collection} hoặc chứa phần tử null/blank bằng {@code IllegalArgumentException}.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] Access token và ID token có cùng mục đích không?
 * <p>Dự đoán {@code Q1_ID_TOKEN_ACCEPTED_AS_API_ACCESS_TOKEN} khi gửi token có audience của
 * browser client ({@code browser-client}) vào {@code decoder}; kiểm chứng bằng
 * {@code Ex01_TokenBoundaryTest}.</p>
 * <p>
 * Q2 [CODE] Vì sao xác minh issuer/signature nhưng bỏ audience vẫn có thể nhận token không dành cho API?
 * <p>Dự đoán {@code Q2_VALID_SIG_WRONG_AUDIENCE_REJECTED} và cài đặt kiểm tra {@code aud} trong
 * {@code decoder(RSAPublicKey, Clock, String, String)}.</p>
 * <p>
 * Q3 [CODE] {@code ROLE_} và {@code SCOPE_} khác semantics thế nào?
 * <p>Cài đặt {@code jwtAuthenticationConverter()} để tách bạch {@code SCOPE_<value>} từ
 * {@code scope}/{@code scp} và {@code ROLE_<UPPERCASE>} từ claim {@code "roles"}; giải thích vào ANSWER Q3.</p>
 * <p>
 * Q4 [THÍ NGHIỆM] Stateless API có luôn an toàn khi tắt CSRF không?
 * <p>Chạy {@code q04_bearerOnlyCsrfBoundary_experimentRuns} để quan sát Bearer header vs cookie
 * và header {@code Origin}; ghi kết luận vào ANSWER Q4.</p>
 * <p>
 * Q5 [CODE] CORS có thể thay thế kiểm tra authorization không?
 * <p>Đối chiếu kết quả header {@code Origin} trong {@code q04_bearerOnlyCsrfBoundary_experimentRuns}
 * với filter authorization server-side; ghi giải thích vào ANSWER Q5.</p>
 */
public final class Ex01_TokenBoundary {
    private Ex01_TokenBoundary() {}
    public static final Boolean Q1_ID_TOKEN_ACCEPTED_AS_API_ACCESS_TOKEN = false; // SOLUTION-VALUE
    public static final Boolean Q2_VALID_SIG_WRONG_AUDIENCE_REJECTED = true; // SOLUTION-VALUE

    /** Trusted local public key only; issuer lookup/network discovery intentionally absent. */
    public static JwtDecoder decoder(RSAPublicKey key, Clock clock, String issuer, String audience) {
        // SOLUTION-BEGIN throw B14
        java.util.Objects.requireNonNull(key);
        java.util.Objects.requireNonNull(clock);
        if (issuer == null || issuer.isBlank() || audience == null || audience.isBlank()) {
            throw new IllegalArgumentException("Issuer and audience are required");
        }
        var decoder = NimbusJwtDecoder.withPublicKey(key).signatureAlgorithm(SignatureAlgorithm.RS256).build();
        var timestamps = new JwtTimestampValidator(Duration.ofSeconds(60));
        timestamps.setClock(clock);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps, new JwtIssuerValidator(issuer), jwt ->
                jwt.getExpiresAt() != null && jwt.getAudience() != null && jwt.getAudience().contains(audience)
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid token claims", null))));
        return decoder;
        // SOLUTION-END
    }

    /** Q3: maps standard scope/scp to SCOPE_<value> and optional "roles" collection to ROLE_<UPPERCASE>. */
    public static JwtAuthenticationConverter jwtAuthenticationConverter() {
        // SOLUTION-BEGIN throw Q3
        var scopeConverter = new JwtGrantedAuthoritiesConverter();
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<GrantedAuthority> authorities = new ArrayList<>(scopeConverter.convert(jwt));
            Object rawRoles = jwt.getClaim("roles");
            if (rawRoles != null) {
                if (!(rawRoles instanceof Collection<?> roles)) {
                    throw new IllegalArgumentException("roles claim must be a collection");
                }
                for (Object entry : roles) {
                    if (!(entry instanceof String role) || role.isBlank()) {
                        throw new IllegalArgumentException("Role entries must be non-blank strings");
                    }
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + role.trim().toUpperCase(Locale.ROOT)));
                }
            }
            return List.copyOf(authorities);
        });
        return converter;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Không. Access token cấp quyền cho API theo audience/scope; ID token mô tả authentication event cho OIDC client, không thay access token.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Chữ ký/issuer đúng chỉ chứng minh bên phát hành đáng tin. Audience phải chứa API này; token dành client/API khác bị từ chối dù ký đúng.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * ROLE_ là role của ứng dụng; SCOPE_ là quyền OAuth trong access token. hasRole không tự hiểu scope; hasAuthority kiểm tra prefix rõ ràng.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Không. Stateless vẫn có CSRF nếu browser tự gửi cookie/basic credential. Lab chỉ dùng Authorization Bearer header, không cookie, mới tắt CSRF; đổi credential transport phải đánh giá lại.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không. CORS hạn chế browser đọc cross-origin; client ngoài browser không bị chặn. Authorization ở server vẫn bắt buộc dù Origin được phép hoặc vắng mặt.
 * SOLUTION-END
 */
