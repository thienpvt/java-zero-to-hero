package phase08.d08_metrics_micrometer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Collection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase08.d08_metrics_micrometer.Ex01_MicrometerInstrumentationLab.HttpMetricsRecorder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_MicrometerInstrumentationLabTest {

    private SimpleMeterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
    }

    @AfterEach
    void tearDown() {
        if (registry != null) {
            registry.close();
        }
    }

    @Test
    @DisplayName("Q1 dự đoán: ID động trong tag gây series explosion")
    void q01_highCardinalityPrediction() {
        assertPrediction(
                "Q1_HIGH_CARDINALITY_TAG_CAUSES_SERIES_EXPLOSION",
                true,
                Ex01_MicrometerInstrumentationLab.Q1_HIGH_CARDINALITY_TAG_CAUSES_SERIES_EXPLOSION,
                "Mỗi giá trị ID mới tạo thêm một time series trong registry.");
    }

    @Test
    @DisplayName("Q2 dự đoán: Gauge có WeakReference trả về Double.NaN sau khi target bị GC")
    void q02_weakGaugeGcPrediction() {
        assertPrediction(
                "Q2_GC_COLLECTED_GAUGE_RETURNS_NAN",
                true,
                Ex01_MicrometerInstrumentationLab.Q2_GC_COLLECTED_GAUGE_RETURNS_NAN,
                "Micrometer giữ WeakReference tới object của Gauge nên trả về Double.NaN khi mất đối tượng.");
    }

    @Test
    @DisplayName("Q3: tính rate() từ chênh lệch Counter cộng dồn")
    void q03_counterRateCalculationCheck() {
        assertEquals(20.0d, Ex01_MicrometerInstrumentationLab.ratePerSecond(100.0, 400.0, 15.0), 0.0001d);
    }

    @Test
    @DisplayName("Q4: HttpMetricsRecorder ghi nhận Timer, Counter, active Gauge và giữ cardinality thấp")
    void q04_recorderRecordsTimerCounterGaugeAndCapsUriCardinality() {
        HttpMetricsRecorder recorder = new HttpMetricsRecorder(registry, 2);

        recorder.recordRequest("get", "/api/orders/{id}", 200, () -> assertEquals(1, recorder.activeRequests()));
        recorder.recordRequest("GET", "/api/orders/{id}", 200, () -> {});
        recorder.recordRequest("POST", "/api/orders", 500, () -> {});
        // URI thứ 3 vượt ngưỡng maxUriTags = 2 sẽ bị MeterFilter.deny() loại bỏ
        recorder.recordRequest("GET", "/api/overflow", 200, () -> {});

        assertEquals(0, recorder.activeRequests());
        Gauge activeGauge = registry.find("http.server.active_requests").gauge();
        assertEquals(0.0d, activeGauge.value(), 0.0001d);

        Timer orderGetTimer = registry.find("http.server.requests")
                .tag("uri", "/api/orders/{id}")
                .tag("outcome", "SUCCESS")
                .timer();
        assertEquals(2L, orderGetTimer.count());

        Collection<Timer> allTimers = registry.find("http.server.requests").timers();
        assertEquals(2, allTimers.size(), "MeterFilter.maximumAllowableTags(2) phải chặn tag uri thứ 3.");

        Counter serverErrorCounter = registry.find("http.server.outcomes")
                .tag("outcome", "SERVER_ERROR")
                .counter();
        assertEquals(1.0d, serverErrorCounter.count(), 0.0001d);
    }

    @Test
    @DisplayName("Q4: HttpMetricsRecorder từ chối query string trong routeTemplate và vẫn giảm Gauge khi action ném lỗi")
    void q04_recorderRejectsQueryStringAndDecrementsOnFailure() {
        HttpMetricsRecorder recorder = new HttpMetricsRecorder(registry, 5);
        assertThrows(IllegalStateException.class, () -> recorder.recordRequest("POST", "/api/orders", 500, () -> {
            throw new IllegalStateException("downstream failure");
        }));
        assertEquals(0, recorder.activeRequests());

        assertThrows(IllegalArgumentException.class,
                () -> recorder.recordRequest("GET", "/api/orders?userId=42", 200, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> new HttpMetricsRecorder(null, 5));
    }

    @Test
    @DisplayName("Q5: không thể cộng trung bình các percentile độc lập giữa nhiều pod")
    void q05_tailLatencyPercentileCheck() {
        assertFalse(Ex01_MicrometerInstrumentationLab.canAveragePercentilesAcrossPods(true));
        assertTrue(Ex01_MicrometerInstrumentationLab.canAveragePercentilesAcrossPods(false));
    }
}
