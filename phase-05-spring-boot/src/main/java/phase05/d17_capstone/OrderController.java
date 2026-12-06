package phase05.d17_capstone;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

/**
 * <h2>B6 — REST controller cho {@code /api/orders}</h2>
 * <p>Chỉ lấy danh tính chủ đơn từ {@code principal.getToken().getSubject()} của {@link JwtAuthenticationToken}
 * đã được filter chain xác thực; mọi field {@code customerId}/{@code subject}/{@code price}/{@code currency}
 * trong JSON request đều bị bỏ qua. Xác thực token và scope thuộc về {@link CapstoneSecurity}.</p>
 * <ul>
 *   <li>{@code POST /api/orders} ({@code application/json}, {@code @Valid CreateOrderRequest}) -&gt;
 *       {@code 201 Created}, header {@code Location: /api/orders/{id}}, body {@link OrderResponse}.</li>
 *   <li>{@code GET /api/orders/{id}} -&gt; {@code 200 OK} {@link OrderResponse} (404 nếu thiếu/của người khác).</li>
 *   <li>{@code POST /api/orders/{id}/cancel} -&gt; {@code 200 OK} {@link OrderResponse} (404 thiếu/của người khác, 409 nếu đã hủy).</li>
 *   <li>{@code GET /api/orders} ({@code page=0}, {@code size=20}) -&gt; {@code 200 OK} {@link PageResponse} gồm danh sách {@link OrderResponse} thuộc principal.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders = orders; }
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OrderResponse> create(JwtAuthenticationToken principal, @Valid @RequestBody CreateOrderRequest request) {
        throw new UnsupportedOperationException("TODO B6");
    }
    @GetMapping("/{id}") public OrderResponse get(JwtAuthenticationToken principal, @PathVariable long id) {
        throw new UnsupportedOperationException("TODO B6");
    }
    @PostMapping("/{id}/cancel") public OrderResponse cancel(JwtAuthenticationToken principal, @PathVariable long id) {
        throw new UnsupportedOperationException("TODO B6");
    }
    @GetMapping public PageResponse<OrderResponse> list(JwtAuthenticationToken principal,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        throw new UnsupportedOperationException("TODO B6");
    }
}
