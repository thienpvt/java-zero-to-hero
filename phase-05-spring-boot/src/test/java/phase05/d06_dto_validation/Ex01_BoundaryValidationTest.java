package phase05.d06_dto_validation;

import java.math.BigDecimal;
import java.sql.SQLException;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import phase05.support.PostgresFixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;
import static phase05.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_BoundaryValidationTest {

    private static final String HINT_Q1 =
            "Trả JPA entity trực tiếp có thể làm lộ internalNote, lazy proxy hoặc lỗi vòng tham chiếu JSON.";
    private static final String HINT_Q3 =
            "@Valid chỉ kiểm tra một DTO tại thời điểm binding; hai transaction đồng thời vẫn cần lock/conditional update ở DB.";
    private static final String HINT_Q4 =
            "PostgreSQL chuẩn dùng SQLSTATE 23514 cho vi phạm CHECK constraint (và 23502 cho NOT NULL).";

    private static PostgresFixture postgres;
    private final FakeProducts products = new FakeProducts();
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mvc;

    @BeforeAll
    static void startPostgres() {
        postgres = PostgresFixture.shared();
    }

    @BeforeEach
    void setUp() throws SQLException {
        var controller = Ex01_BoundaryValidation.controller(products);
        postgres.reset(Ex01_BoundaryValidation.schemaSql(), "");
        validator.afterPropertiesSet();
        mvc = standaloneSetup(controller).setValidator(validator).build();
    }

    @AfterEach
    void closeValidator() {
        validator.close();
    }

    @Test
    @DisplayName("Q1 dự đoán: response trả DTO độc lập, không lộ field nội bộ hay relation của entity")
    void q01_entityResponseRiskPrediction() throws Exception {
        assertPrediction("Q1_ENTITY_RESPONSE_RISK",
                Ex01_BoundaryValidation.EntityLeakRisk.EXPOSES_INTERNAL_FIELDS_AND_PROXIES,
                Ex01_BoundaryValidation.Q1_ENTITY_RESPONSE_RISK, HINT_Q1);

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tea\",\"price\":\"2\",\"quantity\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.related").doesNotExist())
                .andExpect(jsonPath("$.internalNote").doesNotExist())
                .andExpect(content().string(Matchers.not(Matchers.containsString("private-owner"))));
    }

    @Test
    @DisplayName("Q2/B06: @Valid kiểm tra trường bắt buộc, price dương và quantity 1..1000 trước service")
    void q02_requiredFieldsAndPositivePriceQuantityValidatedBeforeService() throws Exception {
        validControl();
        for (String input : new String[] {
                "{}",
                "{\"name\":\" \",\"price\":2,\"quantity\":1}",
                "{\"name\":\"Tea\",\"price\":0,\"quantity\":1}",
                "{\"name\":\"Tea\",\"price\":-1,\"quantity\":1}",
                "{\"name\":\"Tea\",\"price\":2,\"quantity\":0}",
                "{\"name\":\"Tea\",\"price\":2,\"quantity\":-1}",
                "{\"name\":\"Tea\",\"price\":2,\"quantity\":1001}",
                "{\"name\":\"Tea\",\"price\":1.001,\"quantity\":1}"}) {
            mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(input))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(0, products.calls);
    }

    @Test
    @DisplayName("Q2/B06: JSON sai cú pháp (400) và media type sai (415) không bao giờ gọi service")
    void q02_malformedJsonAndWrongMediaNeverInvokeService() throws Exception {
        validControl();
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/products").contentType(MediaType.TEXT_PLAIN).content("Tea"))
                .andExpect(status().isUnsupportedMediaType());
        assertEquals(0, products.calls);
    }

    @Test
    @DisplayName("Q2/B06: exponent cực lớn trả 400 problem+json trước khi gọi service")
    void q02_extremePriceExponentIs400ProblemBeforeBusinessCall() throws Exception {
        validControl();
        products.request = null;

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tea\",\"price\":\"1e2147483647\",\"quantity\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.type").value("urn:phase05:problem:validation"))
                .andExpect(jsonPath("$.detail").isNotEmpty());
        assertEquals(0, products.calls);
        assertNull(products.request);
    }

    @Test
    @DisplayName("Q2/B06: StockConflict là invariant nghiệp vụ (409), không phải lỗi validation DTO")
    void q02_businessInvariantIsNotDtoValidation() throws Exception {
        validControl();
        products.stockAvailable = false;
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tea\",\"price\":2,\"quantity\":1}"))
                .andExpect(status().isConflict());
        assertEquals(1, products.calls);
    }

    @Test
    @DisplayName("Q3 dự đoán: validation DTO không tự ngăn race condition giữa hai transaction")
    void q03_dtoValidationDoesNotStopConcurrentRace() {
        assertPrediction("Q3_DTO_VALIDATION_STOPS_CONCURRENT_RACE", false,
                Ex01_BoundaryValidation.Q3_DTO_VALIDATION_STOPS_CONCURRENT_RACE, HINT_Q3);
    }

    @Test
    @DisplayName("Q4 dự đoán + B06: PostgreSQL từ chối dữ liệu sai dù ghi trực tiếp bỏ qua MVC")
    void q04_postgresRejectsInvalidWritesEvenWithoutMvc() throws SQLException {
        try (var connection = postgres.dataSource().getConnection(); var statement = connection.createStatement()) {
            assertEquals(1, statement.executeUpdate(
                    "insert into products(name,price,quantity,currency) values ('Tea',2.00,1,'USD')"));

            SQLException zeroPriceFailure = assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "insert into products(name,price,quantity,currency) values ('Tea',0,1,'USD')"));
            assertPrediction("Q4_DB_CONSTRAINT_SQLSTATE_ON_ZERO_PRICE", zeroPriceFailure.getSQLState(),
                    Ex01_BoundaryValidation.Q4_DB_CONSTRAINT_SQLSTATE_ON_ZERO_PRICE, HINT_Q4);

            for (String sql : new String[] {
                    "insert into products(name,price,quantity,currency) values (null,2.00,1,'USD')",
                    "insert into products(name,price,quantity,currency) values (' ',2.00,1,'USD')",
                    "insert into products(name,price,quantity,currency) values ('Tea',null,1,'USD')",
                    "insert into products(name,price,quantity,currency) values ('Tea',-1,1,'USD')",
                    "insert into products(name,price,quantity,currency) values ('Tea',2.00,null,'USD')",
                    "insert into products(name,price,quantity,currency) values ('Tea',2.00,0,'USD')",
                    "insert into products(name,price,quantity,currency) values ('Tea',2.00,1001,'USD')",
                    "insert into products(name,price,quantity,currency) values ('Tea',2.00,1,'EUR')",
                    "insert into products(name,price,quantity,currency) values ('Tea',2.00,1,null)"}) {
                SQLException failure = assertThrows(SQLException.class, () -> statement.executeUpdate(sql));
                assertTrue("23514".equals(failure.getSQLState()) || "23502".equals(failure.getSQLState()));
            }
        }
        try (var connection = postgres.dataSource().getConnection(); var statement = connection.createStatement();
             var rows = statement.executeQuery("select count(*), min(price) from products")) {
            rows.next();
            assertEquals(1, rows.getInt(1));
            assertEquals(new BigDecimal("2.00"), rows.getBigDecimal(2));
        }
    }

    @Test
    @DisplayName("Q5/B06: server tự cấp id, cố định USD, scale 2 và tính total bỏ qua giá trị giả mạo")
    void q05_responseDtoMasksServerFieldsAndComputesUsdTotal() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tea\",\"price\":\"2\",\"quantity\":3,\"total\":0.01,\"currency\":\"EUR\",\"id\":999}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/products/42"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.name").value("Tea"))
                .andExpect(jsonPath("$.price").value(2.00))
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.total").value(6.00))
                .andExpect(jsonPath("$.related").doesNotExist())
                .andExpect(jsonPath("$.internalNote").doesNotExist())
                .andExpect(content().string(Matchers.not(Matchers.containsString("private-owner"))))
                .andExpect(content().string(Matchers.containsString("2.00")));
        assertEquals(new BigDecimal("2.00"), products.request.price());
        assertEquals(1, products.calls);
    }

    private void validControl() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"control\",\"price\":2,\"quantity\":1}"))
                .andExpect(status().isCreated());
        products.calls = 0;
    }

    private static class FakeProducts implements Ex01_BoundaryValidation.Products {
        int calls;
        boolean stockAvailable = true;
        Ex01_BoundaryValidation.CreateProductRequest request;

        @Override
        public Ex01_BoundaryValidation.ProductEntity create(Ex01_BoundaryValidation.CreateProductRequest input) {
            calls++;
            request = input;
            if (!stockAvailable) {
                throw new Ex01_BoundaryValidation.StockConflict();
            }
            var entity = new Ex01_BoundaryValidation.ProductEntity();
            entity.id = 42L;
            entity.name = input.name();
            entity.price = input.price();
            entity.quantity = input.quantity();
            entity.internalNote = "private-owner";
            entity.related = entity;
            return entity;
        }
    }
}
