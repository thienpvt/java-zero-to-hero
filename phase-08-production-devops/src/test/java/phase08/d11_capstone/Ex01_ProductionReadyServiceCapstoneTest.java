package phase08.d11_capstone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import phase08.d11_capstone.Ex01_ProductionReadyServiceCapstone.LifecycleState;
import phase08.d11_capstone.Ex01_ProductionReadyServiceCapstone.ProductionHttpService;
import phase08.d11_capstone.Ex01_ProductionReadyServiceCapstone.ServiceConfig;
import phase08.d11_capstone.Ex01_ProductionReadyServiceCapstone.ShutdownSummary;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ProductionReadyServiceCapstoneTest {

    private SimpleMeterRegistry registry;
    private Logger serviceLogger;
    private ListAppender<ILoggingEvent> logAppender;
    private HttpClient httpClient;

    @BeforeEach
    void setUp() {
        MDC.clear();
        registry = new SimpleMeterRegistry();
        serviceLogger = (Logger) LoggerFactory.getLogger(ProductionHttpService.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        serviceLogger.addAppender(logAppender);
        httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
        if (serviceLogger != null && logAppender != null) {
            serviceLogger.detachAppender(logAppender);
            logAppender.stop();
        }
        if (registry != null) {
            registry.close();
        }
    }

    @Test
    @DisplayName("B1: start() validate fail-fast config và mở HTTP server thật trên 127.0.0.1:0")
    void b01_startValidatesFailFastAndBindsHttpServer() throws Exception {
        ProductionHttpService valid = new ProductionHttpService(
                new ServiceConfig("prod", "prod-secret-key-998877", Duration.ofSeconds(2)),
                registry,
                () -> true,
                id -> "{\"orderId\":\"" + id + "\"}");
        URI base = valid.start();
        try {
            assertEquals("127.0.0.1", base.getHost());
            assertTrue(base.getPort() > 0);
            assertEquals(LifecycleState.READY, valid.currentState());
        } finally {
            valid.shutdown();
        }

        ProductionHttpService weakProd = new ProductionHttpService(
                new ServiceConfig("prod", "changeme", Duration.ofSeconds(2)),
                registry,
                () -> true,
                id -> "{}");
        assertThrows(IllegalArgumentException.class, weakProd::start);
    }

    @Test
    @DisplayName("B2: traceparent truyền traceId vào MDC, tạo child span, redact header và dọn MDC sau request")
    void b02_traceparentMdcRedactionAndCleanup() throws Exception {
        ProductionHttpService service = new ProductionHttpService(
                new ServiceConfig("dev", "dev-secret", Duration.ofSeconds(2)),
                registry,
                () -> true,
                id -> "{\"orderId\":\"" + id + "\"}");
        URI base = service.start();
        try {
            String incomingTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";
            String incomingParentId = "00f067aa0ba902b7";
            HttpRequest validReq = HttpRequest.newBuilder(base.resolve("/api/orders/101"))
                    .header("traceparent", "00-" + incomingTraceId + "-" + incomingParentId + "-01")
                    .header("Authorization", "Bearer super-secret-jwt")
                    .header("X-Api-Key", "ak_live_secret")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(validReq, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, resp.statusCode());
            String respTraceParent = resp.headers().firstValue("traceparent").orElse("");
            assertTrue(respTraceParent.startsWith("00-" + incomingTraceId + "-"));
            assertNotEquals("00-" + incomingTraceId + "-" + incomingParentId + "-01", respTraceParent);

            assertFalse(logAppender.list.isEmpty());
            ILoggingEvent lastLog = logAppender.list.get(logAppender.list.size() - 1);
            assertEquals(incomingTraceId, lastLog.getMDCPropertyMap().get("traceId"));
            String msg = lastLog.getFormattedMessage();
            assertFalse(msg.contains("super-secret-jwt"));
            assertFalse(msg.contains("ak_live_secret"));
            assertTrue(msg.contains("[REDACTED]"));
            assertNull(MDC.get("traceId"));

            HttpRequest badTraceReq = HttpRequest.newBuilder(base.resolve("/api/orders/102"))
                    .header("traceparent", "00-00000000000000000000000000000000-00f067aa0ba902b7-01")
                    .GET()
                    .build();
            HttpResponse<String> badResp = httpClient.send(badTraceReq, HttpResponse.BodyHandlers.ofString());
            assertEquals(400, badResp.statusCode());
        } finally {
            service.shutdown();
        }
    }

    @Test
    @DisplayName("B3: nhiều orderId khác nhau gom chung vào đúng 1 Timer với route template /api/orders/{id}")
    void b03_micrometerLowCardinalityRouteTemplate() throws Exception {
        ProductionHttpService service = new ProductionHttpService(
                new ServiceConfig("dev", "dev-secret", Duration.ofSeconds(2)),
                registry,
                () -> true,
                id -> "{\"orderId\":\"" + id + "\"}");
        URI base = service.start();
        try {
            for (int i = 1; i <= 5; i++) {
                HttpRequest req = HttpRequest.newBuilder(base.resolve("/api/orders/" + (1000 + i))).GET().build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, resp.statusCode());
            }
            Collection<Timer> timers = registry.find("http.server.requests").timers();
            assertEquals(1, timers.size(), "Mọi ID động phải gom vào đúng một time series uri=/api/orders/{id}.");
            Timer timer = timers.iterator().next();
            assertEquals("/api/orders/{id}", timer.getId().getTag("uri"));
            assertEquals(5L, timer.count());
            assertEquals(0.0d, registry.find("http.server.active_requests").gauge().value(), 0.0001d);
        } finally {
            service.shutdown();
        }
    }

    @Test
    @DisplayName("B4: /health/live, /health/ready (DB down -> 503) và graceful shutdown drain sạch in-flight")
    void b04_probesAndGracefulShutdownDrain() throws Exception {
        AtomicBoolean dbUp = new AtomicBoolean(true);
        CountDownLatch requestEntered = new CountDownLatch(1);
        CountDownLatch releaseInFlight = new CountDownLatch(1);

        ProductionHttpService service = new ProductionHttpService(
                new ServiceConfig("dev", "dev-secret", Duration.ofSeconds(3)),
                registry,
                dbUp::get,
                id -> {
                    if ("42".equals(id)) {
                        requestEntered.countDown();
                        try {
                            releaseInFlight.await(3, TimeUnit.SECONDS);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                    return "{\"orderId\":\"" + id + "\"}";
                });
        URI base = service.start();
        ExecutorService clientPool = Executors.newFixedThreadPool(2);
        try {
            assertEquals(200, httpClient.send(HttpRequest.newBuilder(base.resolve("/health/live")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(200, httpClient.send(HttpRequest.newBuilder(base.resolve("/health/ready")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());

            dbUp.set(false);
            assertEquals(503, httpClient.send(HttpRequest.newBuilder(base.resolve("/health/ready")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            dbUp.set(true);

            Future<HttpResponse<String>> slowOrderFuture = clientPool.submit(() ->
                    httpClient.send(HttpRequest.newBuilder(base.resolve("/api/orders/42")).GET().build(),
                            HttpResponse.BodyHandlers.ofString()));
            assertTrue(requestEntered.await(2, TimeUnit.SECONDS));

            Future<ShutdownSummary> shutdownFuture = clientPool.submit(service::shutdown);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (service.currentState() == LifecycleState.READY && System.nanoTime() < deadline) {
                Thread.onSpinWait();
            }

            // Khi đang DRAINING: /health/ready và request mới đều phải trả 503
            assertEquals(503, httpClient.send(HttpRequest.newBuilder(base.resolve("/health/ready")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(503, httpClient.send(HttpRequest.newBuilder(base.resolve("/api/orders/99")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());

            // Cho phép request đang chạy hoàn thành
            releaseInFlight.countDown();
            HttpResponse<String> slowResp = slowOrderFuture.get(2, TimeUnit.SECONDS);
            assertEquals(200, slowResp.statusCode());

            ShutdownSummary summary = shutdownFuture.get(2, TimeUnit.SECONDS);
            assertEquals(new ShutdownSummary(true, 0), summary);
            assertEquals(LifecycleState.STOPPED, service.currentState());
        } finally {
            releaseInFlight.countDown();
            clientPool.shutdownNow();
            service.shutdown();
        }
    }

    @Test
    @DisplayName("B5 dự đoán: /health/ready trả 503 ngay khi shutdown() bắt đầu drain")
    void b05_readinessDuringDrainPrediction() {
        assertPrediction(
                "B5_READINESS_DURING_DRAIN_STATUS",
                503,
                Ex01_ProductionReadyServiceCapstone.B5_READINESS_DURING_DRAIN_STATUS,
                "Ngay khi vào DRAINING, readiness chuyển 503 để load balancer ngưng chuyển request mới.");
    }
}
