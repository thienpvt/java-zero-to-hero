package phase08.d11_capstone;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.config.MeterFilter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/**
 * Capstone Giai đoạn 8 — Production-Ready HTTP Service ({@code B1}–{@code B5}).
 * <p>
 * Nguồn: 08-production-devops.md, mục 11 (Capstone).
 * Cách làm: hoàn thành từng bước {@code B1}–{@code B4} trong {@code ProductionHttpService},
 * điền hằng số dự đoán {@code B5_READINESS_DURING_DRAIN_STATUS} và giải thích trong {@code ANSWER B5}.
 *
 * <p>
 * B1 [CODE] Fail-fast startup config & vòng đời HTTP server ({@link HttpServer} trên {@code 127.0.0.1:0}).
 *   Bắt đầu   : cài đặt {@code ProductionHttpService.start()}:
 *               <ul>
 *                 <li>Validate {@code config}: {@code appEnv} thuộc {@code dev/staging/prod}, {@code drainTimeout}
 *                     không null và {@code > 0}, {@code apiSecret} không blank (nếu {@code prod}, dài {@code >= 16}
 *                     và không chứa {@code "changeme"} / {@code "dev"}). Sai ném {@link IllegalArgumentException}
 *                     TRƯỚC KHI bind socket.</li>
 *                 <li>Tạo {@code HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0)}, gắn executor đa luồng
 *                     ({@code Executors.newFixedThreadPool(4)}), đăng ký {@code /health/live}, {@code /health/ready},
 *                     {@code /api/orders/}, gọi {@code server.start()}, đặt trạng thái {@code READY} và trả về {@code baseUri()}.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code b01_*}.
 * <p>
 * B2 [CODE] W3C {@code traceparent} + {@link MDC} + Structured Logging & Header Redaction.
 *   Bắt đầu   : trong handler {@code /api/orders/{id}}:
 *               <ul>
 *                 <li>Đọc header {@code traceparent}: nếu có, validate theo chuẩn W3C
 *                     ({@code ^[0-9a-f]{2}-[0-9a-f]{32}-[0-9a-f]{16}-[0-9a-f]{2}$}, version != {@code ff},
 *                     traceId không all-zero, parentId không all-zero). Nếu sai định dạng -> trả {@code 400 Bad Request}.</li>
 *                 <li>Nếu thiếu header {@code traceparent}, sinh traceId 32-hex và spanId 16-hex ngẫu nhiên hợp lệ (non-zero).</li>
 *                 <li>Tạo {@code childSpanId} 16-hex mới (khác parentId và khác all-zero), trả response header
 *                     {@code traceparent} dạng {@code 00-<traceId>-<childSpanId>-01}.</li>
 *                 <li>Đặt {@code traceId} và {@code spanId} vào {@link MDC}, redact các header nhạy cảm
 *                     ({@code authorization}, {@code x-api-key}, {@code cookie}, {@code set-cookie}, {@code x-auth-token})
 *                     thành {@code "[REDACTED]"} và sanitize CRLF trước khi ghi log SLF4J {@code order_request_handled}.</li>
 *                 <li>Bắt buộc xóa/khôi phục {@link MDC} trong {@code finally}.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code b02_*}.
 * <p>
 * B3 [CODE] Micrometer instrumentation ít cardinality với route template {@code /api/orders/{id}}.
 *   Bắt đầu   : cấu hình {@code MeterFilter.maximumAllowableTags("http.server.requests", "uri", 16, MeterFilter.deny())}
 *               và đăng ký {@code Gauge.builder("http.server.active_requests", activeRequests, AtomicInteger::get)}.
 *               Mọi request {@code /api/orders/{id}} (kể cả khi trả 200 hoặc 503 khi drain) phải tăng/giảm
 *               {@code activeRequests}, đo bằng {@code Timer} {@code "http.server.requests"} với tag
 *               {@code uri="/api/orders/{id}"} (KHÔNG bao giờ đưa ID thật vào tag!), {@code method}, {@code status},
 *               {@code outcome}, và tăng {@code Counter} {@code "http.server.outcomes"}.
 *   Kiểm chứng: chạy {@code b03_*}.
 * <p>
 * B4 [CODE] Health Probes ({@code /health/live}, {@code /health/ready}) & Graceful Shutdown Drain.
 *   Bắt đầu   :
 *               <ul>
 *                 <li>{@code GET /health/live}: trả {@code 200} ({@code {"status":"LIVE"}}) khi server chưa {@code STOPPED}.</li>
 *                 <li>{@code GET /health/ready}: trả {@code 200} ({@code {"status":"READY"}}) CHỈ KHI ở trạng thái
 *                     {@code READY} và {@code dbHealthy.getAsBoolean() == true}; ngược lại trả {@code 503} ({@code {"status":"NOT_READY"}}).</li>
 *                 <li>{@code /api/orders/<id>}: nếu không ở {@code READY} hoặc {@code !dbHealthy.getAsBoolean()}, từ chối ngay
 *                     với {@code 503}; ngược lại tăng {@code inFlight}, gọi {@code orderProcessor.apply(orderId)} và trả {@code 200}.</li>
 *                 <li>{@code shutdown()}: lập tức chuyển sang {@code DRAINING} ({@code /health/ready} -> {@code 503}),
 *                     chờ toàn bộ {@code inFlight == 0} tối đa {@code config.drainTimeout()} bằng {@link Condition#awaitNanos(long)},
 *                     rồi mới gọi {@code server.stop(0)} và đóng executor; trả {@code ShutdownSummary(drainedCleanly, remainingInFlight)}.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code b04_*}.
 * <p>
 * B5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Dự đoán HTTP status của {@code /health/ready} ngay khi {@code shutdown()} bắt đầu trong lúc có request đang chạy.
 *   Bắt đầu   : điền {@code B5_READINESS_DURING_DRAIN_STATUS} và giải thích phối hợp 4 lớp production-ready trong {@code ANSWER B5}.
 *   Kiểm chứng: chạy {@code b05_readinessDuringDrainPrediction}.
 */
public final class Ex01_ProductionReadyServiceCapstone {

    private Ex01_ProductionReadyServiceCapstone() {
    }

    // B5 — HTTP status của GET /health/ready ngay khi shutdown() bắt đầu trong lúc request đang chạy?
    static final Integer B5_READINESS_DURING_DRAIN_STATUS = 503; // SOLUTION-VALUE

    /** Cấu hình khởi động dịch vụ HTTP. */
    public record ServiceConfig(String appEnv, String apiSecret, Duration drainTimeout) {
    }

    /** Kết quả quá trình graceful shutdown. */
    public record ShutdownSummary(boolean drainedCleanly, int remainingInFlight) {
    }

    /** Trạng thái vòng đời nội bộ của service. */
    public enum LifecycleState {
        NEW,
        READY,
        DRAINING,
        STOPPED
    }

    /** Dịch vụ HTTP hoàn chỉnh kết hợp fail-fast config, MDC/redaction, Micrometer, probes và graceful drain. */
    public static final class ProductionHttpService {

        static final Logger LOG = LoggerFactory.getLogger(ProductionHttpService.class);

        private static final Pattern TRACEPARENT_PATTERN =
                Pattern.compile("^([0-9a-f]{2})-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})$");
        private static final String ZERO_TRACE = "0".repeat(32);
        private static final String ZERO_SPAN = "0".repeat(16);
        private static final Set<String> SENSITIVE_HEADERS = Set.of(
                "authorization", "x-api-key", "cookie", "set-cookie", "x-auth-token");

        private final ServiceConfig config;
        private final MeterRegistry registry;
        private final BooleanSupplier dbHealthy;
        private final Function<String, String> orderProcessor;
        private final AtomicInteger activeRequests = new AtomicInteger(0);

        private final ReentrantLock lock = new ReentrantLock();
        private final Condition inFlightZero = lock.newCondition();
        private LifecycleState state = LifecycleState.NEW;
        private int inFlight;

        private HttpServer server;
        private ExecutorService executor;
        private URI baseUri;

        public ProductionHttpService(
                ServiceConfig config,
                MeterRegistry registry,
                BooleanSupplier dbHealthy,
                Function<String, String> orderProcessor) {
            if (config == null || registry == null || dbHealthy == null || orderProcessor == null) {
                throw new IllegalArgumentException("Tham số khởi tạo ProductionHttpService không được null.");
            }
            this.config = config;
            this.registry = registry;
            this.dbHealthy = dbHealthy;
            this.orderProcessor = orderProcessor;
        }

        public URI start() {
            // SOLUTION-BEGIN throw B1
            validateConfig(config);
            registerMetrics();
            try {
                this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException cause) {
                throw new IllegalStateException("Không thể bind HTTP server trên 127.0.0.1:0", cause);
            }
            this.executor = Executors.newFixedThreadPool(4);
            this.server.setExecutor(this.executor);
            this.server.createContext("/health/live", this::handleLive);
            this.server.createContext("/health/ready", this::handleReady);
            this.server.createContext("/api/orders/", this::handleOrder);
            this.server.start();
            int port = this.server.getAddress().getPort();
            this.baseUri = URI.create("http://127.0.0.1:" + port);
            lock.lock();
            try {
                this.state = LifecycleState.READY;
            } finally {
                lock.unlock();
            }
            return this.baseUri;
            // SOLUTION-END
        }

        public URI baseUri() {
            return baseUri;
        }

        public LifecycleState currentState() {
            lock.lock();
            try {
                return state;
            } finally {
                lock.unlock();
            }
        }

        public ShutdownSummary shutdown() {
            // SOLUTION-BEGIN throw B4
            if (server == null) {
                return new ShutdownSummary(true, 0);
            }
            long remainingNanos = config.drainTimeout().toNanos();
            boolean shouldStop = false;
            int remaining;
            lock.lock();
            try {
                if (state == LifecycleState.STOPPED) {
                    return new ShutdownSummary(inFlight == 0, inFlight);
                }
                if (state != LifecycleState.DRAINING) {
                    state = LifecycleState.DRAINING;
                    shouldStop = true;
                }
                while (inFlight > 0 && remainingNanos > 0L) {
                    try {
                        remainingNanos = inFlightZero.awaitNanos(remainingNanos);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                remaining = inFlight;
            } finally {
                lock.unlock();
            }

            try {
                if (shouldStop) {
                    server.stop(0);
                    if (executor != null) {
                        executor.shutdown();
                        try {
                            if (!executor.awaitTermination(500, TimeUnit.MILLISECONDS)) {
                                executor.shutdownNow();
                            }
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            executor.shutdownNow();
                        }
                    }
                }
            } finally {
                lock.lock();
                try {
                    state = LifecycleState.STOPPED;
                } finally {
                    lock.unlock();
                }
            }
            return new ShutdownSummary(remaining == 0, remaining);
            // SOLUTION-END
        }

        private void registerMetrics() {
            // SOLUTION-BEGIN throw B3
            registry.config().meterFilter(
                    MeterFilter.maximumAllowableTags("http.server.requests", "uri", 16, MeterFilter.deny()));
            Gauge.builder("http.server.active_requests", activeRequests, AtomicInteger::get)
                    .register(registry);
            // SOLUTION-END
        }

        private void handleLive(HttpExchange exchange) throws IOException {
            // SOLUTION-BEGIN throw B4
            boolean live;
            lock.lock();
            try {
                live = state != LifecycleState.STOPPED;
            } finally {
                lock.unlock();
            }
            if (live) {
                writeJson(exchange, 200, "{\"status\":\"LIVE\"}");
            } else {
                writeJson(exchange, 503, "{\"status\":\"STOPPED\"}");
            }
            // SOLUTION-END
        }

        private void handleReady(HttpExchange exchange) throws IOException {
            // SOLUTION-BEGIN throw B4
            boolean ready;
            lock.lock();
            try {
                ready = state == LifecycleState.READY && dbHealthy.getAsBoolean();
            } finally {
                lock.unlock();
            }
            if (ready) {
                writeJson(exchange, 200, "{\"status\":\"READY\"}");
            } else {
                writeJson(exchange, 503, "{\"status\":\"NOT_READY\"}");
            }
            // SOLUTION-END
        }

        private void handleOrder(HttpExchange exchange) throws IOException {
            // SOLUTION-BEGIN throw B2
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();
            String orderId = path.startsWith("/api/orders/") ? path.substring("/api/orders/".length()) : "";
            if (orderId.isBlank() || orderId.contains("/")) {
                writeJson(exchange, 404, "{\"error\":\"NOT_FOUND\"}");
                return;
            }

            String incomingTraceParent = exchange.getRequestHeaders().getFirst("traceparent");
            String traceId;
            String childSpanId = randomNonZeroHex(16);
            if (incomingTraceParent == null || incomingTraceParent.isBlank()) {
                traceId = randomNonZeroHex(32);
            } else {
                var matcher = TRACEPARENT_PATTERN.matcher(incomingTraceParent.strip());
                if (!matcher.matches()
                        || "ff".equals(matcher.group(1))
                        || ZERO_TRACE.equals(matcher.group(2))
                        || ZERO_SPAN.equals(matcher.group(3))) {
                    writeJson(exchange, 400, "{\"error\":\"INVALID_TRACEPARENT\"}");
                    return;
                }
                traceId = matcher.group(2);
                if (childSpanId.equals(matcher.group(3))) {
                    childSpanId = randomNonZeroHex(16);
                }
            }
            String responseTraceParent = "00-" + traceId + "-" + childSpanId + "-01";
            exchange.getResponseHeaders().set("traceparent", responseTraceParent);

            Map<String, String> previousMdc = MDC.getCopyOfContextMap();
            Timer.Sample sample = Timer.start(registry);
            activeRequests.incrementAndGet();
            int statusCode = 500;
            boolean entered = false;
            try {
                MDC.put("traceId", traceId);
                MDC.put("spanId", childSpanId);

                if (!tryEnterInFlight()) {
                    statusCode = 503;
                    writeJson(exchange, statusCode, "{\"error\":\"SERVICE_DRAINING_OR_UNHEALTHY\"}");
                } else {
                    entered = true;
                    String payload = orderProcessor.apply(sanitize(orderId));
                    statusCode = 200;
                    writeJson(exchange, statusCode, payload);
                }

                Map<String, String> redactedHeaders = redactHeaders(exchange.getRequestHeaders());
                LOG.info("order_request_handled method={} orderId={} status={} headers={}",
                        method, sanitize(orderId), statusCode, redactedHeaders);
            } finally {
                if (entered) {
                    leaveInFlight();
                }
                activeRequests.decrementAndGet();
                recordOrderMetrics(sample, method, statusCode);
                if (previousMdc == null) {
                    MDC.clear();
                } else {
                    MDC.setContextMap(previousMdc);
                }
            }
            // SOLUTION-END
        }

        private void recordOrderMetrics(Timer.Sample sample, String method, int statusCode) {
            // SOLUTION-BEGIN throw B3
            String outcome = statusCode >= 200 && statusCode < 300
                    ? "SUCCESS"
                    : (statusCode >= 500 ? "SERVER_ERROR" : "CLIENT_ERROR");
            Timer timer = Timer.builder("http.server.requests")
                    .tags(
                            "method", method,
                            "uri", "/api/orders/{id}",
                            "status", String.valueOf(statusCode),
                            "outcome", outcome)
                    .publishPercentileHistogram()
                    .register(registry);
            sample.stop(timer);
            Counter.builder("http.server.outcomes")
                    .tags("outcome", outcome)
                    .register(registry)
                    .increment();
            // SOLUTION-END
        }

        private boolean tryEnterInFlight() {
            lock.lock();
            try {
                if (state != LifecycleState.READY || !dbHealthy.getAsBoolean()) {
                    return false;
                }
                inFlight++;
                return true;
            } finally {
                lock.unlock();
            }
        }

        private void leaveInFlight() {
            lock.lock();
            try {
                if (inFlight > 0) {
                    inFlight--;
                }
                if (inFlight == 0) {
                    inFlightZero.signalAll();
                }
            } finally {
                lock.unlock();
            }
        }

        private static void validateConfig(ServiceConfig cfg) {
            String env = cfg.appEnv() == null ? "" : cfg.appEnv().strip().toLowerCase(Locale.ROOT);
            if (!"dev".equals(env) && !"staging".equals(env) && !"prod".equals(env)) {
                throw new IllegalArgumentException("appEnv phải là dev, staging hoặc prod.");
            }
            if (cfg.drainTimeout() == null || cfg.drainTimeout().isNegative() || cfg.drainTimeout().isZero()) {
                throw new IllegalArgumentException("drainTimeout phải > 0.");
            }
            String secret = cfg.apiSecret() == null ? "" : cfg.apiSecret().strip();
            if (secret.isEmpty()) {
                throw new IllegalArgumentException("apiSecret không được rỗng.");
            }
            if ("prod".equals(env)) {
                String lower = secret.toLowerCase(Locale.ROOT);
                if (secret.length() < 16 || lower.contains("changeme") || lower.contains("dev")) {
                    throw new IllegalArgumentException("apiSecret trong prod quá yếu.");
                }
            }
        }

        private static Map<String, String> redactHeaders(Headers headers) {
            Map<String, String> out = new LinkedHashMap<>();
            for (var entry : headers.entrySet()) {
                String key = entry.getKey();
                if (key == null) {
                    continue;
                }
                String lower = key.toLowerCase(Locale.ROOT);
                if (SENSITIVE_HEADERS.contains(lower)) {
                    out.put(key, "[REDACTED]");
                } else {
                    String value = entry.getValue() == null || entry.getValue().isEmpty()
                            ? ""
                            : sanitize(entry.getValue().get(0));
                    out.put(key, value);
                }
            }
            return out;
        }

        private static String sanitize(String raw) {
            return raw == null ? "" : raw.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
        }

        private static String randomNonZeroHex(int length) {
            char[] hex = new char[length];
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            boolean allZero = true;
            for (int i = 0; i < length; i++) {
                int v = rnd.nextInt(16);
                if (v != 0) {
                    allZero = false;
                }
                hex[i] = Character.forDigit(v, 16);
            }
            if (allZero) {
                hex[length - 1] = '1';
            }
            return new String(hex);
        }

        private static void writeJson(HttpExchange exchange, int status, String body) throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }
}

/* ANSWER B5:
 * SOLUTION-BEGIN
 * Ngay khi shutdown() bắt đầu, service chuyển sang DRAINING nên GET /health/ready lập tức trả 503
 * để load balancer ngừng gửi traffic mới, trong khi vẫn giữ các in-flight request hoàn tất trước khi
 * đóng HttpServer. Kết hợp với fail-fast config (chặn lỗi ngay lúc khởi động), MDC/traceparent + redaction
 * (truy vết xuyên suốt mà không lộ secret/CRLF) và Micrometer low-cardinality (/api/orders/{id}),
 * hệ thống có thể rolling deploy không rớt request và điều tra sự cố nhanh chóng trên production.
 * SOLUTION-END
 */
