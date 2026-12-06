package phase08.d09_monitoring_alerting_tracing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase08.d09_monitoring_alerting_tracing.Ex01_BurnRateAlertAndTraceContext.BurnRateAlertEvaluator;
import phase08.d09_monitoring_alerting_tracing.Ex01_BurnRateAlertAndTraceContext.TraceParent;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_BurnRateAlertAndTraceContextTest {

    @Test
    @DisplayName("Q1 dự đoán: SLO 99.9% trên 43,200 phút có 43.2 phút error budget")
    void q01_errorBudgetMinutesPrediction() {
        assertPrediction(
                "Q1_MONTHLY_ERROR_BUDGET_MINUTES",
                43.2d,
                Ex01_BurnRateAlertAndTraceContext.Q1_MONTHLY_ERROR_BUDGET_MINUTES,
                "0.1% của 43,200 phút = 43.2 phút.");
    }

    @Test
    @DisplayName("Q2 dự đoán: trace-id toàn số 0 vi phạm đặc tả W3C Trace Context")
    void q02_w3cAllZeroTraceIdPrediction() {
        assertPrediction(
                "Q2_ALL_ZERO_TRACE_ID_VALID",
                false,
                Ex01_BurnRateAlertAndTraceContext.Q2_ALL_ZERO_TRACE_ID_VALID,
                "W3C Trace Context coi all-zero trace-id và parent-id là không hợp lệ.");
    }

    @Test
    @DisplayName("Q3: RED cho request service và USE cho tài nguyên")
    void q03_redVsUseClassificationCheck() {
        assertEquals("RED", Ex01_BurnRateAlertAndTraceContext.methodForTarget("service"));
        assertEquals("USE", Ex01_BurnRateAlertAndTraceContext.methodForTarget("resource"));
    }

    @Test
    @DisplayName("Q4: TraceParent parse hợp lệ, tạo child span giữ traceId và từ chối header sai chuẩn W3C")
    void q04_traceParentParsesChildSpanAndRejectsInvalid() {
        String raw = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
        TraceParent parent = TraceParent.parse(raw);
        assertEquals("00", parent.version());
        assertEquals("4bf92f3577b34da6a3ce929d0e0e4736", parent.traceId());
        assertEquals("00f067aa0ba902b7", parent.parentId());
        assertEquals("01", parent.flags());

        TraceParent child = parent.nextChildSpan("1122334455667788");
        assertEquals("00-4bf92f3577b34da6a3ce929d0e0e4736-1122334455667788-01", child.toHeaderValue());

        assertThrows(IllegalArgumentException.class,
                () -> TraceParent.parse("00-00000000000000000000000000000000-00f067aa0ba902b7-01"));
        assertThrows(IllegalArgumentException.class,
                () -> TraceParent.parse("ff-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01"));
        assertThrows(IllegalArgumentException.class,
                () -> TraceParent.parse("00-4BF92F3577B34DA6A3CE929D0E0E4736-00f067aa0ba902b7-01"));
        assertThrows(IllegalArgumentException.class,
                () -> parent.nextChildSpan("0000000000000000"));
    }

    @Test
    @DisplayName("Q4: BurnRateAlertEvaluator chỉ page khi cả hai cửa sổ ngắn và dài đều vượt ngưỡng")
    void q04_burnRateMultiWindowPreventsSingleSpikeFalsePage() {
        // SLO 99.9% -> errorBudget = 0.001. Threshold = 14.4 -> cần errorRate >= 0.0144
        assertTrue(BurnRateAlertEvaluator.shouldPage(0.999d, 0.02d, 0.015d, 14.4d));
        // Spike ngắn (0.02) nhưng cửa sổ dài chưa vượt (0.002) -> không page
        assertFalse(BurnRateAlertEvaluator.shouldPage(0.999d, 0.02d, 0.002d, 14.4d));
        // Đuôi lỗi cũ còn trong cửa sổ dài nhưng hiện tại đã hết lỗi -> không page
        assertFalse(BurnRateAlertEvaluator.shouldPage(0.999d, 0.0005d, 0.02d, 14.4d));

        assertThrows(IllegalArgumentException.class,
                () -> BurnRateAlertEvaluator.shouldPage(1.0d, 0.01d, 0.01d, 14.4d));
    }

    @Test
    @DisplayName("Q5: child span giữ nguyên traceId qua hop nhưng đổi spanId mới")
    void q05_traceCorrelationCheck() {
        TraceParent upstream = TraceParent.parse("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
        TraceParent downstream = upstream.nextChildSpan("aabbccddeeff0011");
        assertTrue(Ex01_BurnRateAlertAndTraceContext.preservesTraceIdAcrossServiceHop(upstream, downstream));
        assertFalse(Ex01_BurnRateAlertAndTraceContext.preservesTraceIdAcrossServiceHop(upstream, upstream));
    }
}
