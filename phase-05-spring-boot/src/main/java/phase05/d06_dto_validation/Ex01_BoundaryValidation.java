package phase05.d06_dto_validation;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * <h2>Chủ đề 6 — DTO, validation và invariant</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §6 DTO, entity và validation, Q1–Q5 và B06.</p>
 * <p>Tiên quyết: MVC binding, Jakarta Validation, SQL {@code CHECK}/{@code NOT NULL}, {@code BigDecimal}.</p>
 * <p>PostgreSQL thật bắt buộc qua {@code PostgresFixture.shared()}; đây là schema cục bộ theo chủ đề,
 * chưa phải migration Flyway của capstone.</p>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao không trả JPA entity từ controller?
 *   Bắt đầu   : đọc {@code ProductEntity} (có {@code internalNote} và {@code @ManyToOne related})
 *               và {@code ProductResponse}; điền {@code Q1_ENTITY_RESPONSE_RISK} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_entityResponseRiskPrediction}.
 *   Hoàn thành khi: test xanh và viết xong {@code ANSWER Q1}.
 * <p>
 * Q2 [CODE] {@code @Valid} kiểm tra loại quy tắc nào, và không thể thay thế quy tắc nào?
 *   Bắt đầu   : hoàn thiện {@code ProductController.create}, {@code invalidInput} và {@code conflict} (B06).
 *   Kiểm chứng: chạy {@code q02_requiredFieldsAndPositivePriceQuantityValidatedBeforeService},
 *               {@code q02_malformedJsonAndWrongMediaNeverInvokeService},
 *               {@code q02_extremePriceExponentIs400ProblemBeforeBusinessCall}, và
 *               {@code q02_businessInvariantIsNotDtoValidation}.
 *   Hoàn thành khi: mọi test Q2 xanh và viết xong {@code ANSWER Q2}.
 * <p>
 * Q3 [DỰ ĐOÁN] Validation DTO có thể ngăn race condition giữa hai transaction không?
 *   Bắt đầu   : dự đoán {@code Q3_DTO_VALIDATION_STOPS_CONCURRENT_RACE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_dtoValidationDoesNotStopConcurrentRace}.
 *   Hoàn thành khi: test xanh và viết xong {@code ANSWER Q3}.
 * <p>
 * Q4 [DỰ ĐOÁN + CODE] Vì sao cần cả check nghiệp vụ lẫn constraint DB?
 *   Bắt đầu   : dự đoán {@code SQLSTATE} PostgreSQL khi chèn {@code price = 0} vi phạm {@code CHECK}
 *               vào {@code Q4_DB_CONSTRAINT_SQLSTATE_ON_ZERO_PRICE} (thay {@code null}), rồi hoàn thiện
 *               {@code schemaSql()} (B06).
 *   Kiểm chứng: chạy {@code q04_postgresRejectsInvalidWritesEvenWithoutMvc}.
 *   Hoàn thành khi: test xanh (khớp {@code 23502}/{@code 23514}) và viết xong {@code ANSWER Q4}.
 * <p>
 * Q5 [CODE] Khi nào response DTO nên khác request DTO?
 *   Bắt đầu   : hoàn thiện mapper trong {@code ProductController.create} để server tự cấp {@code id},
 *               cố định {@code currency = "USD"}, chuẩn hóa {@code price} scale 2 và tính {@code total}.
 *   Kiểm chứng: chạy {@code q05_responseDtoMasksServerFieldsAndComputesUsdTotal}.
 *   Hoàn thành khi: test Q5 xanh và viết xong {@code ANSWER Q5}.
 */
public final class Ex01_BoundaryValidation {
    private Ex01_BoundaryValidation() {}

    /** Rủi ro khi trả trực tiếp JPA entity ra REST response. */
    public enum EntityLeakRisk {
        EXPOSES_INTERNAL_FIELDS_AND_PROXIES,
        FASTER_JSON_SERIALIZATION,
        PREVENTS_SQL_INJECTION
    }

    /** Q1 dự đoán: serialize entity làm lộ field nội bộ, lazy proxy hoặc vòng tham chiếu. */
    public static final EntityLeakRisk Q1_ENTITY_RESPONSE_RISK = EntityLeakRisk.EXPOSES_INTERNAL_FIELDS_AND_PROXIES; // SOLUTION-VALUE

    /** Q3 dự đoán: validation DTO chỉ kiểm tra từng request riêng lẻ, không ngăn race condition giữa hai transaction. */
    public static final Boolean Q3_DTO_VALIDATION_STOPS_CONCURRENT_RACE = false; // SOLUTION-VALUE

    /** Q4 dự đoán: mã SQLSTATE của PostgreSQL khi vi phạm constraint {@code CHECK (price > 0)}. */
    public static final String Q4_DB_CONSTRAINT_SQLSTATE_ON_ZERO_PRICE = "23514"; // SOLUTION-VALUE

    public record CreateProductRequest(@NotBlank String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal price,
            @NotNull @Min(1) @Max(1000) Integer quantity) {}

    public record ProductResponse(long id, String name, BigDecimal price, int quantity, String currency, BigDecimal total) {}

    @Entity(name = "BoundaryProduct")
    @Table(name = "products")
    public static class ProductEntity {
        @Id @GeneratedValue public Long id;
        public String name;
        public BigDecimal price;
        public Integer quantity;
        public String internalNote;
        @ManyToOne public ProductEntity related;
    }

    public interface Products {
        ProductEntity create(CreateProductRequest request);
    }

    public static class StockConflict extends RuntimeException {}

    /**
     * B06: REST boundary cho {@code POST /api/products}.
     *
     * <p>Hợp đồng HTTP & DTO:
     * <ul>
     *   <li>Kiểm tra {@code @Valid}: {@code name} non-blank, {@code price >= 0.01} tối đa 17 số nguyên và
     *       2 số thập phân, {@code quantity} trong {@code 1..1000}. Lỗi validation trả {@code 400 Bad Request}
     *       trước khi gọi {@code products.create}.</li>
     *   <li>Kiểm tra exponent cực lớn trước khi gọi {@code products.create}: nếu
     *       {@code (long) request.price().precision() - request.price().scale() > 17}, ném
     *       {@code ErrorResponseException} với HTTP {@code 400}, {@code Content-Type: application/problem+json},
     *       {@code type = "urn:phase05:problem:validation"}, {@code status = 400}, và {@code detail} non-blank.</li>
     *   <li>Chuẩn hóa {@code price.setScale(2, RoundingMode.UNNECESSARY)} khi gọi {@code products.create}.</li>
     *   <li>Server bỏ qua {@code id}, {@code currency}, {@code total} từ client (nếu có); trả về
     *       {@code ProductResponse} với {@code currency = "USD"}, {@code price} scale 2, và
     *       {@code total = price.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP)},
     *       không bao giờ lộ {@code internalNote} hay {@code related}.</li>
     *   <li>Trả {@code 201 Created} cùng header {@code Location: /api/products/{id}}.</li>
     *   <li>{@code StockConflict} được map sang {@code 409 Conflict}.</li>
     * </ul>
     */
    @RestController
    public static class ProductController {
        private final Products products;

        public ProductController(Products products) {
            this.products = products;
        }

        @PostMapping(path = "/api/products", consumes = MediaType.APPLICATION_JSON_VALUE,
                produces = MediaType.APPLICATION_JSON_VALUE)
        public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
            // SOLUTION-BEGIN throw B06
            if (request.price() == null || (long) request.price().precision() - request.price().scale() > 17) {
                var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Price exceeds supported precision.");
                problem.setType(URI.create("urn:phase05:problem:validation"));
                throw new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
            }
            var normalized = new CreateProductRequest(
                    request.name(),
                    request.price().setScale(2, RoundingMode.UNNECESSARY),
                    request.quantity());
            var entity = products.create(normalized);
            var price = entity.price.setScale(2, RoundingMode.UNNECESSARY);
            var total = price.multiply(BigDecimal.valueOf(entity.quantity)).setScale(2, RoundingMode.HALF_UP);
            var response = new ProductResponse(entity.id, entity.name, price, entity.quantity, "USD", total);
            return ResponseEntity.created(URI.create("/api/products/" + entity.id)).body(response);
            // SOLUTION-END
        }

        @ExceptionHandler(ErrorResponseException.class)
        public ProblemDetail invalidInput(ErrorResponseException failure) {
            // SOLUTION-BEGIN throw B06
            return failure.getBody();
            // SOLUTION-END
        }

        @ExceptionHandler(StockConflict.class)
        public ResponseEntity<Void> conflict() {
            // SOLUTION-BEGIN throw B06
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
            // SOLUTION-END
        }
    }

    public static ProductController controller(Products products) {
        // SOLUTION-BEGIN throw B06
        return new ProductController(products);
        // SOLUTION-END
    }

    /**
     * B06: DDL PostgreSQL cho bảng {@code products} bảo vệ invariant ở tầng DB.
     *
     * <p>Hợp đồng schema:
     * <pre>
     * CREATE TABLE products (
     *     id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
     *     name TEXT NOT NULL CHECK (length(btrim(name)) > 0),
     *     price NUMERIC(19,2) NOT NULL CHECK (price > 0),
     *     quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 1000),
     *     currency TEXT NOT NULL CHECK (currency = 'USD')
     * )
     * </pre>
     * PostgreSQL trả {@code SQLSTATE 23502} cho vi phạm {@code NOT NULL} và {@code 23514} cho vi phạm {@code CHECK}.
     */
    public static String schemaSql() {
        // SOLUTION-BEGIN throw B06
        return """
                CREATE TABLE products (
                    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                    name TEXT NOT NULL CHECK (length(btrim(name)) > 0),
                    price NUMERIC(19,2) NOT NULL CHECK (price > 0),
                    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 1000),
                    currency TEXT NOT NULL CHECK (currency = 'USD')
                )
                """;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Entity có thể lộ field nội bộ (internalNote), lazy proxy hoặc gây vòng lặp JSON qua relation (@ManyToOne);
 * Response DTO là contract allowlist độc lập với persistence model.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * @Valid kiểm tra cấu trúc và ràng buộc field của DTO (non-blank, khoảng số, độ chính xác);
 * không thay thế quyền truy cập, tồn kho thực tế, transaction atomicity hay constraint DB.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không; hai request cùng hợp lệ về DTO vẫn có thể chạy đồng thời và đụng tồn kho/trạng thái;
 * cần transaction kèm conditional update, row lock hoặc @Version ở DB.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Check nghiệp vụ ở app trả lỗi dễ hiểu và áp dụng policy; DB constraint (NOT NULL 23502, CHECK 23514)
 * chặn mọi đường ghi trực tiếp hoặc bug ứng dụng làm hỏng dữ liệu.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Request DTO chỉ nhận dữ liệu client được phép nhập; response DTO thêm id và trường do server tính
 * như currency ("USD") và total = price * quantity, bỏ qua mọi giá trị giả mạo từ client.
 * SOLUTION-END
 */
