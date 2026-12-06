package phase06.d09_http_contract_testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase06.support.Predictions.assertPrediction;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase06.d09_http_contract_testing.Ex01_HttpApiBoundaryTestLab.ApiTimeoutException;
import phase06.d09_http_contract_testing.Ex01_HttpApiBoundaryTestLab.OrderApiClient;
import phase06.d09_http_contract_testing.Ex01_HttpApiBoundaryTestLab.OrderHttpServer;
import phase06.d09_http_contract_testing.Ex01_HttpApiBoundaryTestLab.OrderSummary;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_HttpApiBoundaryTestLabTest {

    private static final String HINT_Q1 =
            "Port 0 bảo hệ điều hành cấp một ephemeral port rảnh trên loopback, tránh đụng độ port 8080 cố định.";
    private static final String HINT_Q5 =
            "Thêm optional field vào response không phải breaking change nếu client dùng tolerant reader (bỏ qua unknown fields).";

    @Test
    @DisplayName("Q1 dự đoán: ephemeral port (0) trên loopback tránh đụng độ port")
    void q01_ephemeralPortPrediction() {
        assertPrediction("Q1_EPHEMERAL_PORT_AVOIDS_PORT_CONFLICT", true,
                Ex01_HttpApiBoundaryTestLab.Q1_EPHEMERAL_PORT_AVOIDS_PORT_CONFLICT, HINT_Q1);
    }

    @Test
    @DisplayName("Q2: HttpClient kiểm chứng 201+Location, 200, 400, 401, 404, 409 và application/problem+json")
    void q02_httpServerContractStatusAndHeaders() throws Exception {
        try (OrderHttpServer server = OrderHttpServer.startLoopback()) {
            assertTrue(server.baseUri().getPort() > 0);
            HttpClient client = HttpClient.newHttpClient();

            // 201 Created + Location
            HttpResponse<String> created = client.send(
                    HttpRequest.newBuilder(server.baseUri().resolve("/api/orders"))
                            .header("Authorization", "Bearer valid-token")
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"sku\":\"BOOK-1\",\"quantity\":2}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(201, created.statusCode());
            assertEquals("/api/orders/1", created.headers().firstValue("Location").orElseThrow());

            // 200 OK
            HttpResponse<String> fetched = client.send(
                    HttpRequest.newBuilder(server.baseUri().resolve("/api/orders/1")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, fetched.statusCode());

            // 401 Unauthorized
            HttpResponse<String> unauth = client.send(
                    HttpRequest.newBuilder(server.baseUri().resolve("/api/orders"))
                            .POST(HttpRequest.BodyPublishers.ofString("{\"sku\":\"BOOK-2\",\"quantity\":1}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(401, unauth.statusCode());
            assertEquals("application/problem+json", unauth.headers().firstValue("Content-Type").orElse(""));

            // 400 Bad Request
            HttpResponse<String> badReq = client.send(
                    HttpRequest.newBuilder(server.baseUri().resolve("/api/orders"))
                            .header("Authorization", "Bearer valid-token")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"sku\":\"BOOK-2\",\"quantity\":0}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(400, badReq.statusCode());
            assertEquals("application/problem+json", badReq.headers().firstValue("Content-Type").orElse(""));

            // 409 Conflict
            HttpResponse<String> conflict = client.send(
                    HttpRequest.newBuilder(server.baseUri().resolve("/api/orders"))
                            .header("Authorization", "Bearer valid-token")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"sku\":\"BOOK-1\",\"quantity\":1}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(409, conflict.statusCode());
            assertEquals("application/problem+json", conflict.headers().firstValue("Content-Type").orElse(""));

            // 404 Not Found
            HttpResponse<String> notFound = client.send(
                    HttpRequest.newBuilder(server.baseUri().resolve("/api/orders/999")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(404, notFound.statusCode());
            assertEquals("application/problem+json", notFound.headers().firstValue("Content-Type").orElse(""));
        }
    }

    @Test
    @DisplayName("Q3: OrderApiClient bắt HttpTimeoutException khi server chậm vượt requestTimeout")
    void q03_httpClientEnforcesRequestTimeout() throws Exception {
        try (OrderHttpServer server = OrderHttpServer.startLoopback()) {
            OrderApiClient client = new OrderApiClient(server.baseUri(), Duration.ofMillis(120));

            // Positive control chạy trước assertThrows.
            String fastBody = client.getSlowStatus(10);
            assertEquals("{\"status\":\"OK\"}", fastBody);

            assertThrows(ApiTimeoutException.class, () -> client.getSlowStatus(400));
        }
    }

    @Test
    @DisplayName("Q4: parseOrderResponseCompatibly bỏ qua unknown additive fields nhưng chặn thiếu field bắt buộc")
    void q04_tolerantJsonReaderIgnoresAdditiveFields() {
        String evolvedJson = "{\"id\":7,\"sku\":\"PEN-9\",\"quantity\":4,\"status\":\"CREATED\",\"loyaltyPoints\":50,\"promoTag\":\"VIP\"}";
        OrderSummary parsed = Ex01_HttpApiBoundaryTestLab.parseOrderResponseCompatibly(evolvedJson);
        assertEquals(new OrderSummary(7L, "PEN-9", 4, "CREATED"), parsed);

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_HttpApiBoundaryTestLab.parseOrderResponseCompatibly("{\"id\":7,\"sku\":\"PEN-9\"}"));
    }

    @Test
    @DisplayName("Q5 dự đoán: thêm optional field ở response không phải breaking change với consumer tolerant")
    void q05_additiveOptionalFieldCompatibilityPrediction() {
        assertPrediction("Q5_ADDING_OPTIONAL_RESPONSE_FIELD_IS_BREAKING", false,
                Ex01_HttpApiBoundaryTestLab.Q5_ADDING_OPTIONAL_RESPONSE_FIELD_IS_BREAKING, HINT_Q5);
    }
}
