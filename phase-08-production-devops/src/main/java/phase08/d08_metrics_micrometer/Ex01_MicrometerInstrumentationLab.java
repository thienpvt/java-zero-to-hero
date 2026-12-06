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
    static final Boolean Q1_HIGH_CARDINALITY_TAG_CAUSES_SERIES_EXPLOSION = true; // SOLUTION-VALUE

    // Q2 — Khi target object của Micrometer Gauge bị GC thu hồi, gauge.value() có trả về Double.NaN không?
    static final Boolean Q2_GC_COLLECTED_GAUGE_RETURNS_NAN = true; // SOLUTION-VALUE

    /** Bộ ghi nhận metrics HTTP chuẩn hóa tag cardinality bằng Micrometer. */
    public static final class HttpMetricsRecorder {

        private final MeterRegistry registry;
        private final AtomicInteger activeRequests = new AtomicInteger(0);

        public HttpMetricsRecorder(MeterRegistry registry, int maxUriTags) {
            // SOLUTION-BEGIN throw Q4
            if (registry == null || maxUriTags <= 0) {
                throw new IllegalArgumentException("registry không được null và maxUriTags phải > 0.");
            }
            this.registry = registry;
            this.registry.config().meterFilter(
                    MeterFilter.maximumAllowableTags("http.server.requests", "uri", maxUriTags, MeterFilter.deny()));
            Gauge.builder("http.server.active_requests", activeRequests, AtomicInteger::get)
                    .register(registry);
            // SOLUTION-END
        }

        public void recordRequest(String method, String routeTemplate, int statusCode, Runnable action) {
            // SOLUTION-BEGIN throw Q4
            if (method == null || method.isBlank()
                    || routeTemplate == null || routeTemplate.isBlank()
                    || routeTemplate.contains("?")
                    || action == null) {
                throw new IllegalArgumentException("Tham số HTTP metric không hợp lệ hoặc chứa query string.");
            }
            String outcome = outcomeOf(statusCode);
            Timer.Sample sample = Timer.start(registry);
            activeRequests.incrementAndGet();
            try {
                action.run();
            } finally {
                activeRequests.decrementAndGet();
                Timer timer = Timer.builder("http.server.requests")
                        .tags(
                                "method", method.strip().toUpperCase(),
                                "uri", routeTemplate.strip(),
                                "status", String.valueOf(statusCode),
                                "outcome", outcome)
                        .publishPercentileHistogram()
                        .register(registry);
                sample.stop(timer);
                Counter.builder("http.server.outcomes")
                        .tags("outcome", outcome)
                        .register(registry)
                        .increment();
            }
            // SOLUTION-END
        }

        public int activeRequests() {
            // SOLUTION-BEGIN throw Q4
            return activeRequests.get();
            // SOLUTION-END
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
        // SOLUTION-BEGIN throw Q3
        if (intervalSeconds <= 0 || counterEnd < counterStart) {
            throw new IllegalArgumentException("Tham số counter hoặc khoảng thời gian không hợp lệ.");
        }
        return (counterEnd - counterStart) / intervalSeconds;
        // SOLUTION-END
    }

    /** Không thể cộng trung bình các percentile độc lập; cần tổng hợp histogram buckets giữa các pod. */
    static boolean canAveragePercentilesAcrossPods(boolean usingPrecomputedP99Only) {
        // SOLUTION-BEGIN throw Q5
        return !usingPrecomputedP99Only;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Co. Moi gia tri uri khac nhau (/api/orders/1, /api/orders/2, ...) tao mot TimeSeries rieng
 * trong bo nho MeterRegistry va he thong Prometheus, dan den bung no cardinality (series explosion),
 * tang RAM nhanh chong va lam cham truy van. Phai dung route template /api/orders/{id}.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Micrometer Gauge giu WeakReference toi doi tuong duoc do de tranh memory leak. Neu doi tuong
 * khong duoc giu strong reference (nhu bien cuc bo het scope) va bi GC thu hoi, gauge.value()
 * se tra ve Double.NaN. Vi vay can gan Gauge vao field AtomicInteger hoac doi tuong song lau.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Counter chi tang don dieu (dem request/loi); Gauge do gia tri tuc thoi tang/giam (active requests);
 * Timer do so lan, tong thoi gian va histogram phan phoi do tre. Tinh rate() tu Counter cong don
 * chinh xac hon gui gauge rate vi khong bo sot cac dinh nhon giua hai lan scrape cua Prometheus.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Mean latency de bi lam mo boi 95% request nhanh, che giau 1-5% request cuc cham o tail (p95/p99).
 * Khong duoc lay trung binh cong p99 cua nhieu pod vi moi pod co luu luong va phan phoi khac nhau;
 * phai cong cac histogram buckets giua cac pod roi moi tinh p99 chung (histogram_quantile).
 * SOLUTION-END
 */
