package phase05.d05_rest_pagination;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;
import static phase05.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_HttpAndPagingTest {

    private static final String HINT_Q1 =
            "401 dành cho caller chưa xác thực (hoặc credential sai); 403 dành cho caller đã xác thực nhưng không đủ quyền.";
    private static final String HINT_Q2 =
            "Tạo resource mới qua POST trả về 201 Created kèm header Location tới URI của resource mới.";
    private static final String HINT_Q5 =
            "Xung đột trạng thái nghiệp vụ như thiếu tồn kho trả về 409 Conflict.";

    private final FakeProducts products = new FakeProducts();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = standaloneSetup(Ex01_HttpAndPaging.controller(products)).build();
    }

    @Test
    @DisplayName("Q1 dự đoán: phân biệt 401 Unauthorized và 403 Forbidden")
    void q01_unauthenticatedVsForbiddenPrediction() {
        assertPrediction("Q1_UNAUTHENTICATED_VS_FORBIDDEN",
                Ex01_HttpAndPaging.AuthStatusPair.UNAUTHENTICATED_401_FORBIDDEN_403,
                Ex01_HttpAndPaging.Q1_UNAUTHENTICATED_VS_FORBIDDEN, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán + B05: POST /api/products trả 201, Location và JSON")
    void q02_createReturns201LocationAndJson() throws Exception {
        MvcResult result = mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tea\",\"price\":\"2.00\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/products/41"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.name").value("Tea"))
                .andExpect(jsonPath("$.price").value(2.00))
                .andReturn();

        assertPrediction("Q2_CREATE_RESOURCE_STATUS", result.getResponse().getStatus(),
                Ex01_HttpAndPaging.Q2_CREATE_RESOURCE_STATUS, HINT_Q2);
        assertEquals(new Ex01_HttpAndPaging.CreateProductRequest("Tea", new BigDecimal("2.00")), products.created);
    }

    @Test
    @DisplayName("Q3/B05: GET chỉ đọc và phân trang ổn định theo name rồi id")
    void q03_getIsReadOnlyAndPagesWithStableNameIdOrder() throws Exception {
        mvc.perform(get("/api/products").param("page", "0").param("size", "2").param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(2))
                .andExpect(jsonPath("$.items[1].id").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalItems").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/products").param("page", "1").param("size", "2").param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(8))
                .andExpect(jsonPath("$.items[1].id").value(9));
        assertEquals(0, products.writes);
    }

    @Test
    @DisplayName("Q3/B05: sort theo price phá hòa bằng id và cho phép sort theo id")
    void q03_priceSortAlsoBreaksTiesByIdAndIdIsAllowed() throws Exception {
        mvc.perform(get("/api/products").param("sort", "price"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(2))
                .andExpect(jsonPath("$.items[1].id").value(8))
                .andExpect(jsonPath("$.items[2].id").value(3))
                .andExpect(jsonPath("$.items[3].id").value(9));
        mvc.perform(get("/api/products").param("sort", "id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(2))
                .andExpect(jsonPath("$.items[1].id").value(3))
                .andExpect(jsonPath("$.items[2].id").value(8))
                .andExpect(jsonPath("$.items[3].id").value(9));
    }

    @Test
    @DisplayName("Q4/B05: từ chối size > 100, page âm và sort ngoài allowlist trước khi đọc dữ liệu")
    void q04_rejectsUnboundedSizesNegativePagesAndUnknownSortBeforeReading() throws Exception {
        mvc.perform(get("/api/products").param("size", "100")).andExpect(status().isOk());
        int reads = products.reads;
        for (String size : List.of("0", "-1", "101", "2147483647")) {
            mvc.perform(get("/api/products").param("size", size)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/products").param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products").param("sort", "privateCost")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products").param("sort", "name desc; drop table products"))
                .andExpect(status().isBadRequest());
        assertEquals(reads, products.reads);
    }

    @Test
    @DisplayName("Q4/B05: page lớn không tràn int khi tính offset")
    void q04_largePageDoesNotOverflowOffset() throws Exception {
        mvc.perform(get("/api/products").param("page", "2147483647").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        assertEquals(0, products.writes);
    }

    @Test
    @DisplayName("B05: exponent cực lớn bị từ chối 400 problem+json trước khi gọi boundary")
    void b05_extremePriceExponentIs400ProblemBeforeBusinessCall() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"control\",\"price\":\"2.00\"}"))
                .andExpect(status().isCreated());
        products.writes = 0;
        products.created = null;

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tea\",\"price\":\"1e2147483647\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.type").value("urn:phase05:problem:validation"))
                .andExpect(jsonPath("$.detail").isNotEmpty());
        assertEquals(0, products.writes);
        assertNull(products.created);
    }

    @Test
    @DisplayName("Q5 dự đoán + B05: StockConflict trả 409 không có Location")
    void q05_stockConflictIs409NotSuccessfulCreation() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"control\",\"price\":\"2.00\"}"))
                .andExpect(status().isCreated());
        products.conflict = true;
        MvcResult result = mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tea\",\"price\":\"2.00\"}"))
                .andExpect(status().isConflict())
                .andExpect(header().doesNotExist("Location"))
                .andReturn();

        assertPrediction("Q5_STOCK_CONFLICT_STATUS", result.getResponse().getStatus(),
                Ex01_HttpAndPaging.Q5_STOCK_CONFLICT_STATUS, HINT_Q5);
    }

    private static class FakeProducts implements Ex01_HttpAndPaging.Products {
        int reads;
        int writes;
        boolean conflict;
        Ex01_HttpAndPaging.CreateProductRequest created;

        @Override
        public List<Ex01_HttpAndPaging.ProductResponse> all() {
            reads++;
            return List.of(
                    product(9, "Tea", "4.00"),
                    product(8, "Tea", "2.00"),
                    product(3, "Coffee", "4.00"),
                    product(2, "Coffee", "2.00"));
        }

        @Override
        public Ex01_HttpAndPaging.ProductResponse create(Ex01_HttpAndPaging.CreateProductRequest request) {
            if (conflict) {
                throw new Ex01_HttpAndPaging.StockConflict();
            }
            writes++;
            created = request;
            return new Ex01_HttpAndPaging.ProductResponse(41, request.name(), request.price());
        }

        private static Ex01_HttpAndPaging.ProductResponse product(long id, String name, String price) {
            return new Ex01_HttpAndPaging.ProductResponse(id, name, new BigDecimal(price));
        }
    }
}
