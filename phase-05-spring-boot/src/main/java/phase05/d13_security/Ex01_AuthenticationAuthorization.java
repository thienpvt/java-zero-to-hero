package phase05.d13_security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/**
 * <h2>Chủ đề 13 — Spring Security: xác thực và phân quyền</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §13, Q1–Q5, B13.
 * Tiên quyết: Java 21, HTTP, Spring Security/JUnit.</p>
 * <p>IntelliJ: mở {@code Ex01_AuthenticationAuthorizationTest}, điền các hằng số dự đoán
 * {@code Q1_*}/{@code Q2_*} và hoàn thiện {@code orders}, {@code security}, {@code Orders},
 * {@code Controller} rồi chạy test. Chỉ cấu hình explicit của topic; không scan {@code phase05}
 * hoặc dùng identity provider mạng.</p>
 *
 * <h3>Contract cần cài đặt (B13)</h3>
 * <ul>
 *   <li>{@code security(HttpSecurity, JwtDecoder)}: stateless ({@code SessionCreationPolicy.STATELESS}),
 *       tắt CSRF vì API chỉ nhận {@code Authorization: Bearer} (không dùng cookie/form/Basic),
 *       kích hoạt {@code oauth2ResourceServer().jwt(...)}. Quy tắc route/method/scope:
 *       {@code GET /api/products} -&gt; {@code SCOPE_products.read};
 *       {@code GET /api/orders} và {@code GET /api/orders/**} -&gt; {@code SCOPE_orders.read};
 *       {@code POST /api/orders} và {@code POST /api/orders/{id}/cancel} -&gt; {@code SCOPE_orders.write};
 *       {@code PATCH /api/orders/*} -&gt; {@code SCOPE_orders.write};
 *       {@code anyRequest().denyAll()} (deny-by-default).</li>
 *   <li>{@code Orders}: owner luôn lấy từ {@code Jwt.getSubject()} (không tin {@code customerId} trong body/query);
 *       {@code read}/{@code changeQuantity}/{@code cancel} trả {@code ResponseStatusException(HttpStatus.NOT_FOUND)}
 *       (404 chống dò ID) khi {@code subject} null/blank, đơn không tồn tại hoặc thuộc owner khác;
 *       {@code changeQuantity} kiểm {@code quantity} trong {@code 1..1000} (ngoài phạm vi ném
 *       {@code IllegalArgumentException}); {@code changeQuantity} hoặc {@code cancel} trên đơn đã hủy trả
 *       {@code ResponseStatusException(HttpStatus.CONFLICT)} (409).</li>
 *   <li>{@code Controller}: truyền {@code jwt.getSubject()} vào {@code Orders} cho các endpoint
 *       {@code GET /api/orders/{id}}, {@code PATCH /api/orders/{id}}, {@code POST /api/orders/{id}/cancel};
 *       {@code GET /api/products} trả {@code Map.of("name", "local-product")}.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] Authentication khác authorization thế nào?
 * <p>Dự đoán {@code Q1_MISSING_CREDENTIALS_STATUS} (thiếu credentials) và
 * {@code Q1_AUTHENTICATED_MISSING_SCOPE_STATUS} (token hợp lệ nhưng thiếu scope);
 * kiểm chứng qua {@code security} và header {@code WWW-Authenticate} trong
 * {@code Ex01_AuthenticationAuthorizationTest}.</p>
 * <p>
 * Q2 [CODE] Vì sao role ở endpoint chưa đủ để bảo vệ order của khách hàng khác?
 * <p>Dự đoán {@code Q2_OTHER_USER_ORDER_STATUS} khi user A gọi {@code read}/{@code changeQuantity}/{@code cancel}
 * trên order của user B; cài đặt kiểm tra ownership trong {@code Orders} trả 404 chống enumeration.</p>
 * <p>
 * Q3 [TỰ TRẢ LỜI] Ai là nguồn sự thật của current user ID?
 * <p>Kiểm tra {@code @AuthenticationPrincipal Jwt jwt} trong {@code Controller} và ghi vào ANSWER Q3.</p>
 * <p>
 * Q4 [THÍ NGHIỆM] {@code 401} và {@code 403} nên được phát ra ở điều kiện nào?
 * <p>Chạy {@code q04_statusBoundary_experimentRuns} để quan sát 401 vs 403 trên {@code /api/products},
 * ghi điều kiện và challenge header vào ANSWER Q4.</p>
 * <p>
 * Q5 [CODE] Vì sao nên ưu tiên security filter/config chuẩn thay vì JWT filter tự viết?
 * <p>Cài đặt {@code security(HttpSecurity, JwtDecoder)} dùng {@code oauth2ResourceServer} chuẩn
 * với deny-by-default và ghi giải thích vào ANSWER Q5.</p>
 */
public final class Ex01_AuthenticationAuthorization {
    private Ex01_AuthenticationAuthorization() {}
    public static final Integer Q1_MISSING_CREDENTIALS_STATUS = null;
    public static final Integer Q1_AUTHENTICATED_MISSING_SCOPE_STATUS = null;
    public static final Integer Q2_OTHER_USER_ORDER_STATUS = null;

    public record Order(long id, String owner, int quantity, boolean cancelled) {}
    public record ChangeQuantity(@Min(1) @Max(1000) int quantity) {}

    public static Orders orders(Map<Long, Order> records) {
        throw new UnsupportedOperationException("TODO B13");
    }

    public static SecurityFilterChain security(HttpSecurity http, JwtDecoder decoder) throws Exception {
        throw new UnsupportedOperationException("TODO B13");
    }

    // ponytail: single-thread topic fake; capstone replaces records with transactional PostgreSQL ownership checks.
    public static final class Orders {
        private final Map<Long, Order> records;
        public Orders(Map<Long, Order> records) { this.records = new java.util.HashMap<>(records); }
        public Order read(String subject, long id) {
            throw new UnsupportedOperationException("TODO B13");
        }
        public Order changeQuantity(String subject, long id, int quantity) {
            throw new UnsupportedOperationException("TODO B13");
        }
        public Order cancel(String subject, long id) {
            throw new UnsupportedOperationException("TODO B13");
        }
    }

    @RestController
    public static class Controller {
        private final Orders orders;
        public Controller(Orders orders) { this.orders = orders; }
        @GetMapping("/api/orders/{id}")
        public Order read(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
            throw new UnsupportedOperationException("TODO B13");
        }
        @PatchMapping("/api/orders/{id}")
        public Order change(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
                            @Valid @RequestBody ChangeQuantity request) {
            throw new UnsupportedOperationException("TODO B13");
        }
        @PostMapping("/api/orders/{id}/cancel")
        public Order cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
            throw new UnsupportedOperationException("TODO B13");
        }
        @GetMapping("/api/products")
        public Map<String, String> products() { return Map.of("name", "local-product"); }
        @GetMapping("/unlisted")
        public String unlisted() { return "must remain denied"; }
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
