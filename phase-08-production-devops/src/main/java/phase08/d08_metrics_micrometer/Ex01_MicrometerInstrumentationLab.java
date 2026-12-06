package phase08.d08_metrics_micrometer;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.config.MeterFilter;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Metrics với Micrometer: {@code Timer}, {@code Counter}, {@code Gauge} và kiểm soát tag cardinality.
 * <p>
 * Nguồn: 08-production-devops.md, mục 8 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code HttpMetricsRecorder} dùng Micrometer thật
 * và viết câu trả lời vào các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Đưa ID động ({@code /api/orders/98123}) vào tag {@code uri} của {@code Timer} gây ra hậu quả gì cho {@code MeterRegistry} và hệ thống metrics?
 *   Bắt đầu   : điền {@code Q1_HIGH_CARDINALITY_TAG_CAUSES_SERIES_EXPLOSION} ({@code Boolean}) và giải thích trong {@code ANSWER Q1}.
 *   Kiểm chứng: chạy {@code q01_highCardinalityPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Khi {@code Gauge} trỏ tới một object cục bộ và object đó bị GC thu hồi, {@code gauge.value()} trả về gì?
 *   Bắt đầu   : điền {@code Q2_GC_COLLECTED_GAUGE_RETURNS_NAN} ({@code Boolean}) và giải thích cơ chế {@code WeakReference} của Micrometer trong {@code ANSWER Q2}.
 *   Kiểm chứng: chạy {@code q02_weakGaugeGcPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Phân biệt Counter, Gauge và Timer; vì sao nên dùng Counter cộng dồn rồi tính {@code rate()} ở backend thay vì tự gửi gauge rate từ JVM?
 *   Kiểm chứng: chạy {@code q03_counterRateCalculationCheck} và trả lời trong {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Cài đặt {@code HttpMetricsRecorder} với {@code SimpleMeterRegistry} thật, route template, {@code MeterFilter.maximumAllowableTags} và {@code AtomicInteger} Gauge.
 *   Hợp đồng API của {@code HttpMetricsRecorder}:
 *   <ul>
 *     <li>Constructor {@code HttpMetricsRecorder(MeterRegistry registry, int maxUriTags)}:
 *       <ul>
 *         <li>Ném {@link IllegalArgumentException} nếu {@code registry == null || maxUriTags <= 0}.</li>
 *         <li>Gắn {@code MeterFilter.maximumAllowableTags("http.server.requests", "uri", maxUriTags, MeterFilter.deny())}
 *             lên {@code registry.config()}.</li>
 *         <li>Giữ field {@code AtomicInteger activeRequests = new AtomicInteger(0)} (strong reference) và đăng ký
 *             {@code Gauge.builder("http.server.active_requests", activeRequests, AtomicInteger::get).register(registry)}.</li>
 *       </ul>
 *     </li>
 *     <li>{@code recordRequest(String method, String routeTemplate, int statusCode, Runnable action)}:
 *       <ul>
 *         <li>Ném {@link IllegalArgumentException} nếu {@code method == null || method.isBlank()
 *             || routeTemplate == null || routeTemplate.isBlank() || routeTemplate.contains("?") || action == null}.</li>
 *         <li>Tăng {@code activeRequests} trước khi chạy {@code action.run()} và luôn giảm trong {@code finally}.</li>
 *         <li>Dùng {@code Timer.start(registry)} đo thời gian thực thi {@code action.run()}, và trong {@code finally} dừng sample
 *             vào {@code Timer.builder("http.server.requests").tags("method", method.toUpperCase(), "uri", routeTemplate,
 *             "status", String.valueOf(statusCode), "outcome", outcomeOf(statusCode)).publishPercentileHistogram().register(registry)}.</li>
 *         <li>Tăng {@code Counter.builder("http.server.outcomes").tags("outcome", outcomeOf(statusCode)).register(registry).increment()}
 *             trong {@code finally}.</li>
 *         <li>Quy tắc {@code outcomeOf(int statusCode)}: {@code 2xx -> "SUCCESS"}, {@code 4xx -> "CLIENT_ERROR"},
 *             {@code 5xx -> "SERVER_ERROR"}, còn lại {@code "OTHER"}.</li>
 *       </ul>
 *     </li>
 *     <li>{@code int activeRequests()} trả về giá trị hiện tại của {@code activeRequests}.</li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao {@code mean} latency không phản ánh hết trải nghiệm tệ ở tail ({@code p95}/{@code p99}), và vì sao không được lấy trung bình cộng của {@code p99} giữa nhiều pod?
 *   Kiểm chứng: chạy {@code q05_tailLatencyPercentileCheck} và viết {@code ANSWER Q5}.
 */
public final class Ex01_MicrometerInstrumentationLab {

    private Ex01_MicrometerInstrumentationLab() {
    }

    // Q1 — Đưa ID động vào tag `uri` có gây bùng nổ time series (series explosion / OOM) không?
    static final Boolean Q1_HIGH_CARDINALITY_TAG_CAUSES_SERIES_EXPLOSION = null;

    // Q2 — Khi target object của Micrometer Gauge bị GC thu hồi, gauge.value() có trả về Double.NaN không?
    static final Boolean Q2_GC_COLLECTED_GAUGE_RETURNS_NAN = null;

    /** Bộ ghi nhận metrics HTTP chuẩn hóa tag cardinality bằng Micrometer. */
    public static final class HttpMetricsRecorder {

        private final MeterRegistry registry;
        private final AtomicInteger activeRequests = new AtomicInteger(0);

        public HttpMetricsRecorder(MeterRegistry registry, int maxUriTags) {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public void recordRequest(String method, String routeTemplate, int statusCode, Runnable action) {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public int activeRequests() {
            throw new UnsupportedOperationException("TODO Q4");
        }

        private static String outcomeOf(int statusCode) {
            if (statusCode >= 200 && statusCode < 300) {
                return "SUCCESS";
            }
            if (statusCode >= 400 && statusCode < 500) {
                return "CLIENT_ERROR";
            }
            if (statusCode >= 500 && statusCode < 600) {
                return "SERVER_ERROR";
            }
            return "OTHER";
        }
    }

    /** Tính throughput (req/s) từ chênh lệch Counter cộng dồn qua khoảng thời gian quan sát. */
    static double ratePerSecond(double counterStart, double counterEnd, double intervalSeconds) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    /** Không thể cộng trung bình các percentile độc lập; cần tổng hợp histogram buckets giữa các pod. */
    static boolean canAveragePercentilesAcrossPods(boolean usingPrecomputedP99Only) {
        throw new UnsupportedOperationException("TODO Q5");
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q5:
 *
 */
