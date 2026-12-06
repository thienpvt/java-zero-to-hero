package phase06.d09_http_contract_testing;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * HTTP và API Contract Testing — Bài 9: JDK HttpServer Ephemeral Port, Status Codes, Timeout và JSON Evolution
 *
 * <p>Nguồn: 06-testing.md, mục 9 (HTTP và API Contract Testing), câu 1–5.
 * Cần làm trước: d08_testcontainers_postgres.
 * Cách làm: điền dự đoán Q1, Q5; cài đặt {@code OrderHttpServer}, {@code OrderApiClient} và
 * {@code parseOrderResponseCompatibly} cho Q2–Q4, hoàn thành ANSWER Q1–Q5; chạy {@code Ex01_HttpApiBoundaryTestLabTest}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code OrderHttpServer}: bind trên {@code InetSocketAddress("127.0.0.1", 0)} (ephemeral loopback port), {@code AutoCloseable}.
 *       <ul>
 *         <li>{@code POST /api/orders}:
 *             <ul>
 *               <li>Yêu cầu header {@code Authorization: Bearer valid-token}; thiếu hoặc sai -> {@code 401}
 *                   với {@code Content-Type: application/problem+json}.</li>
 *               <li>Body JSON phẳng chứa {@code "sku"} (chuỗi không rỗng) và {@code "quantity"} (số nguyên {@code > 0});
 *                   thiếu/sai -> {@code 400} với {@code Content-Type: application/problem+json}.</li>
 *               <li>Nếu {@code sku} là {@code "DUP-SKU"} hoặc đã tồn tại trong store -> {@code 409}
 *                   với {@code Content-Type: application/problem+json}.</li>
 *               <li>Hợp lệ -> lưu đơn mới với ID tự tăng, trả {@code 201}, header {@code Location: /api/orders/{id}},
 *                   {@code Content-Type: application/json}, body {@code {"id":<id>,"sku":"<sku>","quantity":<qty>,"status":"CREATED"}}.</li>
 *             </ul>
 *         </li>
 *         <li>{@code GET /api/orders/{id}}: trả {@code 200} JSON nếu tồn tại, ngược lại {@code 404} với {@code application/problem+json}.</li>
 *         <li>{@code GET /api/slow?delayMs=...}: trì hoãn phản hồi đúng {@code delayMs} rồi trả {@code 200} {@code {"status":"OK"}} (dùng {@link ScheduledExecutorService}, không block thread pool chính bằng sleep).</li>
 *       </ul>
 *   </li>
 *   <li>{@code OrderApiClient(URI baseUri, Duration requestTimeout)}:
 *       <ul>
 *         <li>{@code getSlowStatus(long delayMs)}: gửi {@code GET /api/slow?delayMs=...} với {@code timeout(requestTimeout)};
 *             nếu hết thời gian ({@link HttpTimeoutException}) ném {@link ApiTimeoutException}.</li>
 *       </ul>
 *   </li>
 *   <li>{@code parseOrderResponseCompatibly(String json)}:
 *       <ul>
 *         <li>Parse JSON object phẳng thành {@link OrderSummary(long id, String sku, int quantity, String status)};
 *             PHẢI bỏ qua các field mới lạ (tolerant reader, ví dụ {@code "loyaltyPoints": 50} hoặc {@code "promoTag": "VIP"})
 *             và chỉ ném {@link IllegalArgumentException} nếu thiếu các field bắt buộc ({@code id}, {@code sku}, {@code quantity}, {@code status}).</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao HTTP test nên bind địa chỉ {@code 127.0.0.1} với port {@code 0} thay vì hard-code port {@code 8080}?
 *   Bắt đầu   : điền {@code Q1_EPHEMERAL_PORT_AVOIDS_PORT_CONFLICT}.
 *   Kiểm chứng: chạy {@code q01_ephemeralPortPrediction} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [CODE] Kiểm chứng đầy đủ các status {@code 201 + Location}, {@code 400}, {@code 401}, {@code 404}, {@code 409}
 * và {@code Content-Type: application/problem+json} qua {@code HttpClient}.
 *   Bắt đầu   : cài đặt {@code OrderHttpServer.startLoopback()} và các route {@code /api/orders}.
 *   Kiểm chứng: chạy {@code q02_httpServerContractStatusAndHeaders} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE] Cách kiểm thử client HTTP xử lý timeout hữu hạn khi server phản hồi chậm là gì?
 *   Bắt đầu   : cài đặt {@code OrderApiClient.getSlowStatus(long)} bắt {@link HttpTimeoutException} và ném {@link ApiTimeoutException}.
 *   Kiểm chứng: chạy {@code q03_httpClientEnforcesRequestTimeout} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Viết parser JSON tolerant bỏ qua unknown fields để bảo toàn tương thích khi schema tiến hóa.
 *   Bắt đầu   : cài đặt {@code parseOrderResponseCompatibly(String)}.
 *   Kiểm chứng: chạy {@code q04_tolerantJsonReaderIgnoresAdditiveFields} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Thêm một optional field mới vào response JSON (với consumer tolerant) có phải là breaking change không?
 *   Bắt đầu   : điền {@code Q5_ADDING_OPTIONAL_RESPONSE_FIELD_IS_BREAKING}.
 *   Kiểm chứng: chạy {@code q05_additiveOptionalFieldCompatibilityPrediction} và viết {@code ANSWER Q5}.
 */
public final class Ex01_HttpApiBoundaryTestLab {

    private Ex01_HttpApiBoundaryTestLab() {
    }

    // Q1 — Bind port 0 trên 127.0.0.1 giúp OS cấp port rảnh và tránh đụng độ port 8080?
    static final Boolean Q1_EPHEMERAL_PORT_AVOIDS_PORT_CONFLICT = true; // SOLUTION-VALUE

    // Q5 — Thêm optional field mới vào response JSON khi client bỏ qua unknown fields có phải breaking change không?
    static final Boolean Q5_ADDING_OPTIONAL_RESPONSE_FIELD_IS_BREAKING = false; // SOLUTION-VALUE

    public record OrderSummary(long id, String sku, int quantity, String status) {
    }

    public static final class ApiTimeoutException extends RuntimeException {
        public ApiTimeoutException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static final class OrderHttpServer implements AutoCloseable {
        private static final Pattern SKU_PATTERN = Pattern.compile("\"sku\"\\s*:\\s*\"([^\"]*)\"");
        private static final Pattern QTY_PATTERN = Pattern.compile("\"quantity\"\\s*:\\s*(-?\\d+)");

        private final HttpServer server;
        private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
        private final AtomicLong seq = new AtomicLong(0);
        private final Map<Long, OrderSummary> byId = new ConcurrentHashMap<>();
        private final Map<String, Long> idBySku = new ConcurrentHashMap<>();

        private OrderHttpServer(HttpServer server) {
            this.server = server;
        }

        public static OrderHttpServer startLoopback() throws IOException {
            // SOLUTION-BEGIN throw Q2
            HttpServer httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            OrderHttpServer lab = new OrderHttpServer(httpServer);
            httpServer.createContext("/api/orders", lab::handleOrders);
            httpServer.createContext("/api/slow", lab::handleSlow);
            httpServer.setExecutor(Executors.newCachedThreadPool());
            httpServer.start();
            return lab;
            // SOLUTION-END
        }

        public URI baseUri() {
            return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        }

        private void handleOrders(HttpExchange ex) throws IOException {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            if ("POST".equals(method) && "/api/orders".equals(path)) {
                String auth = ex.getRequestHeaders().getFirst("Authorization");
                if (!"Bearer valid-token".equals(auth)) {
                    sendJson(ex, 401, "application/problem+json",
                            "{\"title\":\"Unauthorized\",\"status\":401}", null);
                    return;
                }
                String body;
                try (InputStream is = ex.getRequestBody()) {
                    body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                }
                Matcher skuMatcher = SKU_PATTERN.matcher(body);
                Matcher qtyMatcher = QTY_PATTERN.matcher(body);
                if (!skuMatcher.find() || !qtyMatcher.find()) {
                    sendJson(ex, 400, "application/problem+json",
                            "{\"title\":\"Bad Request\",\"status\":400}", null);
                    return;
                }
                String sku = skuMatcher.group(1).trim();
                int qty = Integer.parseInt(qtyMatcher.group(1));
                if (sku.isEmpty() || qty <= 0) {
                    sendJson(ex, 400, "application/problem+json",
                            "{\"title\":\"Invalid Order\",\"status\":400}", null);
                    return;
                }
                if ("DUP-SKU".equals(sku) || idBySku.containsKey(sku)) {
                    sendJson(ex, 409, "application/problem+json",
                            "{\"title\":\"Conflict\",\"status\":409}", null);
                    return;
                }
                long id = seq.incrementAndGet();
                OrderSummary created = new OrderSummary(id, sku, qty, "CREATED");
                byId.put(id, created);
                idBySku.put(sku, id);
                String responseBody = "{\"id\":" + id + ",\"sku\":\"" + sku
                        + "\",\"quantity\":" + qty + ",\"status\":\"CREATED\"}";
                sendJson(ex, 201, "application/json", responseBody, "/api/orders/" + id);
                return;
            }
            if ("GET".equals(method) && path.startsWith("/api/orders/")) {
                String idPart = path.substring("/api/orders/".length());
                try {
                    long id = Long.parseLong(idPart);
                    OrderSummary found = byId.get(id);
                    if (found == null) {
                        sendJson(ex, 404, "application/problem+json",
                                "{\"title\":\"Not Found\",\"status\":404}", null);
                        return;
                    }
                    String responseBody = "{\"id\":" + found.id() + ",\"sku\":\"" + found.sku()
                            + "\",\"quantity\":" + found.quantity() + ",\"status\":\"" + found.status() + "\"}";
                    sendJson(ex, 200, "application/json", responseBody, null);
                } catch (NumberFormatException nfe) {
                    sendJson(ex, 404, "application/problem+json",
                            "{\"title\":\"Not Found\",\"status\":404}", null);
                }
                return;
            }
            sendJson(ex, 404, "application/problem+json",
                    "{\"title\":\"Not Found\",\"status\":404}", null);
        }

        private void handleSlow(HttpExchange ex) {
            long delayMs = 0L;
            String query = ex.getRequestURI().getRawQuery();
            if (query != null && query.startsWith("delayMs=")) {
                delayMs = Long.parseLong(query.substring("delayMs=".length()));
            }
            scheduler.schedule(() -> {
                try {
                    sendJson(ex, 200, "application/json", "{\"status\":\"OK\"}", null);
                } catch (IOException ignored) {
                    ex.close();
                }
            }, delayMs, TimeUnit.MILLISECONDS);
        }

        private static void sendJson(HttpExchange ex, int status, String contentType, String body, String location)
                throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", contentType);
            if (location != null) {
                ex.getResponseHeaders().set("Location", location);
            }
            ex.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        }

        @Override
        public void close() {
            server.stop(0);
            scheduler.shutdownNow();
        }
    }

    public static final class OrderApiClient {
        private final URI baseUri;
        private final Duration requestTimeout;
        private final HttpClient client;

        public OrderApiClient(URI baseUri, Duration requestTimeout) {
            this.baseUri = Objects.requireNonNull(baseUri, "baseUri");
            this.requestTimeout = Objects.requireNonNull(requestTimeout, "requestTimeout");
            this.client = HttpClient.newBuilder().connectTimeout(requestTimeout).build();
        }

        public String getSlowStatus(long delayMs) {
            // SOLUTION-BEGIN throw Q3
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(baseUri.resolve("/api/slow?delayMs=" + delayMs))
                    .timeout(requestTimeout)
                    .GET()
                    .build();
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                return response.body();
            } catch (HttpTimeoutException timeoutEx) {
                throw new ApiTimeoutException("HTTP request timed out after " + requestTimeout, timeoutEx);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted during HTTP call", ie);
            } catch (IOException ioEx) {
                throw new IllegalStateException("HTTP I/O error", ioEx);
            }
            // SOLUTION-END
        }
    }

    private static final Pattern JSON_STRING_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern JSON_NUMBER_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(-?\\d+)");

    public static OrderSummary parseOrderResponseCompatibly(String json) {
        // SOLUTION-BEGIN throw Q4
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("JSON payload must not be blank");
        }
        Map<String, String> strings = new HashMap<>();
        Matcher sm = JSON_STRING_FIELD.matcher(json);
        while (sm.find()) {
            strings.put(sm.group(1), sm.group(2));
        }
        Map<String, Long> numbers = new HashMap<>();
        Matcher nm = JSON_NUMBER_FIELD.matcher(json);
        while (nm.find()) {
            numbers.put(nm.group(1), Long.parseLong(nm.group(2)));
        }
        if (!numbers.containsKey("id") || !numbers.containsKey("quantity")
                || !strings.containsKey("sku") || !strings.containsKey("status")) {
            throw new IllegalArgumentException("Missing required contract field in JSON: " + json);
        }
        return new OrderSummary(
                numbers.get("id"),
                strings.get("sku"),
                Math.toIntExact(numbers.get("quantity")),
                strings.get("status"));
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Truyền port 0 cho InetSocketAddress("127.0.0.1", 0) nhờ OS cấp một ephemeral port đang rảnh, tránh lỗi Address already in use khi chạy nhiều test song song hoặc trên CI.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Kiểm thử qua HttpClient thật xác nhận đồng thời status code (201/400/401/404/409), header Location của tài nguyên mới tạo, Content-Type application/problem+json cho lỗi và body JSON trả về.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Gắn .timeout(requestTimeout) vào HttpRequest và bắt HttpTimeoutException để ánh xạ sang lỗi timeout rõ ràng thay vì để caller treo vô hạn khi upstream phản hồi chậm.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Áp dụng mẫu tolerant reader: chỉ trích xuất và validate các trường mình cần, bỏ qua mọi trường mới bổ sung từ server (unknown fields) để tiến hóa schema mà không phá consumer cũ.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không. Thêm một field tùy chọn mới ở response không phá consumer tolerant; ngược lại, xóa/đổi tên field bắt buộc hoặc đổi kiểu dữ liệu của field hiện có mới là breaking change.
 * SOLUTION-END
 */
