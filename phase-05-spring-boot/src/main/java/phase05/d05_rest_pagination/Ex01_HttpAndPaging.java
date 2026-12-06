package phase05.d05_rest_pagination;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * <h2>Chủ đề 5 — REST, HTTP status và pagination</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §5 REST semantics, status code và pagination, Q1–Q5 và B05.</p>
 * <p>Tiên quyết: Spring MVC, DTO và HTTP semantics.</p>
 * <p>Boundary {@code Products} dùng fake in-memory; chưa kiểm chứng SQL {@code LIMIT/ORDER BY} hay JWT.</p>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] {@code 401} và {@code 403} khác nhau thế nào?
 *   Bắt đầu   : điền hằng số {@code Q1_UNAUTHENTICATED_VS_FORBIDDEN} bằng giá trị của
 *               {@code AuthStatusPair} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_unauthenticatedVsForbiddenPrediction}.
 *   Hoàn thành khi: test xanh và viết xong {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Khi nào trả {@code 201} thay vì {@code 200}?
 *   Bắt đầu   : điền {@code Q2_CREATE_RESOURCE_STATUS} (thay {@code null}) và hoàn thiện
 *               {@code ProductController.create} (B05) theo hợp đồng REST bên dưới.
 *   Kiểm chứng: chạy {@code q02_createReturns201LocationAndJson}.
 *   Hoàn thành khi: test xanh (201 + header {@code Location} + JSON) và viết xong {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE] Vì sao pagination cần sort ổn định?
 *   Bắt đầu   : hoàn thiện {@code ProductController.page} (B05) với tie-breaker {@code id ASC}.
 *   Kiểm chứng: chạy {@code q03_getIsReadOnlyAndPagesWithStableNameIdOrder} và
 *               {@code q03_priceSortAlsoBreaksTiesByIdAndIdIsAllowed}.
 *   Hoàn thành khi: mọi test Q3 xanh và viết xong {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Rủi ro của page size không giới hạn là gì?
 *   Bắt đầu   : giới hạn {@code page >= 0}, {@code 1 <= size <= 100}, {@code sort} trong allowlist
 *               {@code {"id", "name", "price"}} và tính offset an toàn kiểu {@code long} trong {@code page}.
 *   Kiểm chứng: chạy {@code q04_rejectsUnboundedSizesNegativePagesAndUnknownSortBeforeReading} và
 *               {@code q04_largePageDoesNotOverflowOffset}.
 *   Hoàn thành khi: mọi test Q4 xanh và viết xong {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] {@code 409} phù hợp với xung đột nào trong đặt hàng?
 *   Bắt đầu   : điền {@code Q5_STOCK_CONFLICT_STATUS} (thay {@code null}) và hoàn thiện
 *               {@code ProductController.conflict} (B05) cho {@code StockConflict}.
 *   Kiểm chứng: chạy {@code q05_stockConflictIs409NotSuccessfulCreation}.
 *   Hoàn thành khi: test Q5 xanh (409 không có {@code Location}) và viết xong {@code ANSWER Q5}.
 */
public final class Ex01_HttpAndPaging {
    private Ex01_HttpAndPaging() {}

    /** Phân biệt HTTP status cho chưa xác thực (401) và thiếu quyền (403). */
    public enum AuthStatusPair {
        UNAUTHENTICATED_401_FORBIDDEN_403,
        UNAUTHENTICATED_403_FORBIDDEN_401,
        BOTH_RETURN_401
    }

    /** Q1 dự đoán: 401 cho chưa xác thực; 403 cho đã xác thực nhưng không đủ quyền. */
    public static final AuthStatusPair Q1_UNAUTHENTICATED_VS_FORBIDDEN = AuthStatusPair.UNAUTHENTICATED_401_FORBIDDEN_403; // SOLUTION-VALUE

    /** Q2 dự đoán: HTTP status khi tạo resource mới thành công qua {@code POST /api/products}. */
    public static final Integer Q2_CREATE_RESOURCE_STATUS = 201; // SOLUTION-VALUE

    /** Q5 dự đoán: HTTP status khi nghiệp vụ gặp xung đột trạng thái/tồn kho ({@code StockConflict}). */
    public static final Integer Q5_STOCK_CONFLICT_STATUS = 409; // SOLUTION-VALUE

    public record CreateProductRequest(@NotBlank String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal price) {}

    public record ProductResponse(long id, String name, BigDecimal price) {}

    public record PageResponse(List<ProductResponse> items, int page, int size, long totalItems, int totalPages) {}

    public interface Products {
        List<ProductResponse> all();

        ProductResponse create(CreateProductRequest request);
    }

    public static class StockConflict extends RuntimeException {}

    /**
     * B05: REST controller minh họa pagination an toàn và HTTP semantics cho {@code /api/products}.
     *
     * <p>Hợp đồng {@code GET /api/products}:
     * <ul>
     *   <li>Query params mặc định: {@code page = 0}, {@code size = 20}, {@code sort = "id"}.</li>
     *   <li>Kiểm tra trước khi gọi {@code products.all()}: nếu {@code page < 0},
     *       {@code size < 1 || size > 100}, hoặc {@code sort} không thuộc {@code {"id", "name", "price"}},
     *       ném {@code ResponseStatusException(HttpStatus.BAD_REQUEST)} (HTTP 400) và không đọc boundary.</li>
     *   <li>Sắp xếp tăng dần theo trường chọn, luôn thêm tie-breaker {@code id ASC} khi giá trị trùng.</li>
     *   <li>Phân trang bằng offset kiểu {@code long}: {@code (long) page * size} để không tràn {@code int}.</li>
     *   <li>{@code totalPages = (int) ((all.size() + (long) size - 1) / size)}.</li>
     * </ul>
     *
     * <p>Hợp đồng {@code POST /api/products}:
     * <ul>
     *   <li>Kiểm tra trước khi gọi {@code products.create(...)}: nếu {@code name} blank, {@code price == null},
     *       {@code price < 0.01}, {@code (long) price.precision() - price.scale() > 17}, hoặc
     *       {@code Math.abs((long) price.scale()) > 2}, ném {@code ErrorResponseException} với HTTP 400,
     *       {@code Content-Type: application/problem+json}, {@code type = "urn:phase05:problem:validation"},
     *       {@code status = 400}, và {@code detail} non-blank.</li>
     *   <li>Chuẩn hóa {@code price.setScale(2, RoundingMode.UNNECESSARY)}, gọi {@code products.create(...)},
     *       trả {@code 201 Created} cùng header {@code Location: /api/products/{id}} và JSON {@code ProductResponse}.</li>
     *   <li>{@code invalidInput(ErrorResponseException)}: trả về {@code failure.getBody()}.</li>
     *   <li>{@code conflict()} cho {@code StockConflict}: trả {@code 409 Conflict} không có header {@code Location}.</li>
     * </ul>
     */
    @RestController
    public static class ProductController {
        private final Products products;

        public ProductController(Products products) {
            this.products = products;
        }

        @GetMapping(path = "/api/products", produces = MediaType.APPLICATION_JSON_VALUE)
        public PageResponse page(@RequestParam(defaultValue = "0") int page,
                @RequestParam(defaultValue = "20") int size,
                @RequestParam(defaultValue = "id") String sort) {
            // SOLUTION-BEGIN throw B05
            if (page < 0 || size < 1 || size > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            Comparator<ProductResponse> order = switch (sort) {
                case "id" -> Comparator.comparingLong(ProductResponse::id);
                case "name" -> Comparator.comparing(ProductResponse::name).thenComparingLong(ProductResponse::id);
                case "price" -> Comparator.comparing(ProductResponse::price).thenComparingLong(ProductResponse::id);
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            };
            // ponytail: small fake boundary only; move LIMIT/ORDER BY into repository for real datasets.
            List<ProductResponse> all = products.all();
            var items = all.stream().sorted(order).skip((long) page * size).limit(size).toList();
            return new PageResponse(items, page, size, all.size(), (int) ((all.size() + (long) size - 1) / size));
            // SOLUTION-END
        }

        @PostMapping(path = "/api/products", consumes = MediaType.APPLICATION_JSON_VALUE,
                produces = MediaType.APPLICATION_JSON_VALUE)
        public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
            // SOLUTION-BEGIN throw B05
            BigDecimal price = request.price();
            if (request.name() == null || request.name().isBlank()
                    || price == null
                    || price.compareTo(new BigDecimal("0.01")) < 0
                    || (long) price.precision() - price.scale() > 17
                    || Math.abs((long) price.scale()) > 2) {
                var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Price exceeds supported precision or range.");
                problem.setType(URI.create("urn:phase05:problem:validation"));
                throw new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
            }
            var created = products.create(new CreateProductRequest(request.name(), price.setScale(2, RoundingMode.UNNECESSARY)));
            return ResponseEntity.created(URI.create("/api/products/" + created.id())).body(created);
            // SOLUTION-END
        }

        @ExceptionHandler(ErrorResponseException.class)
        public ProblemDetail invalidInput(ErrorResponseException failure) {
            // SOLUTION-BEGIN throw B05
            return failure.getBody();
            // SOLUTION-END
        }

        @ExceptionHandler(StockConflict.class)
        public ResponseEntity<Void> conflict() {
            // SOLUTION-BEGIN throw B05
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
            // SOLUTION-END
        }
    }

    public static ProductController controller(Products products) {
        // SOLUTION-BEGIN throw B05
        return new ProductController(products);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * 401 Unauthorized: chưa xác thực hoặc credential không hợp lệ (kèm WWW-Authenticate challenge).
 * 403 Forbidden: đã xác thực danh tính nhưng thiếu quyền/role/scope trên tài nguyên.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Trả 201 Created kèm header Location trỏ tới URI tài nguyên mới khi POST tạo resource thành công;
 * trả 200 OK cho đọc dữ liệu hoặc xử lý không sinh resource mới.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Khi field sort (name/price) trùng nhau, tie-breaker duy nhất như id ASC giữ thứ tự trang tất định;
 * lưu ý tie-breaker vẫn có thể dịch offset nếu dữ liệu chèn/xóa đồng thời (cân nhắc keyset/cursor khi cần).
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Page size không giới hạn gây đọc toàn bộ bảng, tốn RAM serialization và nghẽn I/O/CPU;
 * B05 chặn size ngoài 1..100, page âm và sort ngoài allowlist trước khi chạm persistence boundary.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * 409 Conflict dùng cho xung đột trạng thái/nghiệp vụ như hết tồn kho khi đặt hàng, stale @Version hoặc hủy đơn đã hủy;
 * không dùng 409 cho JSON lỗi (400) hay thiếu quyền (403).
 * SOLUTION-END
 */
