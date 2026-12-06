package phase05.d17_capstone;

import org.springframework.web.bind.annotation.*;

/**
 * <h2>B6 — REST controller cho {@code /api/products}</h2>
 * <p>Trả {@link PageResponse} chứa {@link ProductResponse} DTO (không bao giờ trả JPA entity);
 * kiểm tra scope {@code SCOPE_products.read} thuộc về {@link CapstoneSecurity}.</p>
 * <ul>
 *   <li>{@code GET /api/products} ({@code page=0}, {@code size=20}, {@code sort="id"}) -&gt;
 *       ủy quyền {@link OrderService#productPage(int, int, String)} kiểm tra {@code page >= 0},
 *       {@code size} {@code 1..100} và allowlist {@code sort} ({@code id}, {@code name}, {@code price}).</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final OrderService orders;
    public ProductController(OrderService orders) { this.orders = orders; }
    @GetMapping public PageResponse<ProductResponse> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(defaultValue = "id") String sort) {
        // SOLUTION-BEGIN throw B6
        return orders.productPage(page, size, sort);
        // SOLUTION-END
    }
}
