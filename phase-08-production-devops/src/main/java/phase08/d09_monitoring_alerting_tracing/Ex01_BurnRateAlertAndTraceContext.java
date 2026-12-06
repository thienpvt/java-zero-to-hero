package phase08.d09_monitoring_alerting_tracing;

import java.util.regex.Pattern;

/**
 * Monitoring (RED/USE), Error-Budget Burn-Rate Alerting và W3C Trace Context ({@code traceparent}).
 * <p>
 * Nguồn: 08-production-devops.md, mục 9 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code TraceParent} và {@code BurnRateAlertEvaluator},
 * và viết giải thích vào các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Với SLO availability {@code 99.9%} trong 30 ngày ({@code 43,200} phút), tổng ngân sách lỗi (error budget) là bao nhiêu phút?
 *   Bắt đầu   : điền {@code Q1_MONTHLY_ERROR_BUDGET_MINUTES} ({@code Double}, ví dụ {@code 43.2}).
 *   Kiểm chứng: chạy {@code q01_errorBudgetMinutesPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Theo chuẩn W3C Trace Context, header {@code traceparent} có {@code trace-id} toàn số {@code 0} có hợp lệ không?
 *   Bắt đầu   : điền {@code Q2_ALL_ZERO_TRACE_ID_VALID} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q02_w3cAllZeroTraceIdPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Phân biệt RED method với USE method, và vì sao nên alert theo symptom/burn-rate thay vì ngưỡng CPU tĩnh?
 *   Kiểm chứng: chạy {@code q03_redVsUseClassificationCheck} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Làm sao parse, kiểm tra hợp lệ {@code traceparent}, tạo child span header và đánh giá điều kiện multi-window burn-rate alert?
 *   Hợp đồng API:
 *   <ul>
 *     <li>{@code TraceParent.parse(String header)}:
 *       <ul>
 *         <li>Định dạng W3C: {@code <version>-<traceId>-<parentId>-<flags>} (đúng 4 phần phân cách bởi {@code -}, trim khoảng trắng đầu/cuối).</li>
 *         <li>{@code version}: đúng 2 ký tự hex thường ({@code [0-9a-f]{2}}) và KHÁC {@code "ff"}.</li>
 *         <li>{@code traceId}: đúng 32 ký tự hex thường ({@code [0-9a-f]{32}}) và KHÔNG được toàn số {@code '0'}.</li>
 *         <li>{@code parentId}: đúng 16 ký tự hex thường ({@code [0-9a-f]{16}}) và KHÔNG được toàn số {@code '0'}.</li>
 *         <li>{@code flags}: đúng 2 ký tự hex thường ({@code [0-9a-f]{2}}).</li>
 *         <li>Vi phạm bất kỳ điều kiện nào ném {@link IllegalArgumentException}.</li>
 *       </ul>
 *     </li>
 *     <li>{@code TraceParent.nextChildSpan(String newSpanId)}:
 *       <ul>
 *         <li>Validate {@code newSpanId} là 16 ký tự hex thường không toàn số {@code '0'} (ném {@link IllegalArgumentException} nếu sai).</li>
 *         <li>Trả về {@code TraceParent} mới giữ nguyên {@code version}, {@code traceId}, {@code flags} và thay {@code parentId = newSpanId}.</li>
 *         <li>{@code toHeaderValue()} trả về {@code version + "-" + traceId + "-" + parentId + "-" + flags}.</li>
 *       </ul>
 *     </li>
 *     <li>{@code BurnRateAlertEvaluator.shouldPage(double sloTarget, double shortWindowErrorRate, double longWindowErrorRate, double burnRateThreshold)}:
 *       <ul>
 *         <li>Validate: {@code sloTarget > 0.0 && sloTarget < 1.0}, {@code burnRateThreshold > 0.0},
 *             {@code shortWindowErrorRate >= 0.0 && shortWindowErrorRate <= 1.0},
 *             {@code longWindowErrorRate >= 0.0 && longWindowErrorRate <= 1.0}; sai ném {@link IllegalArgumentException}.</li>
 *         <li>{@code errorBudget = 1.0 - sloTarget}.</li>
 *         <li>Trả về {@code true} CHỈ KHI cả {@code (shortWindowErrorRate / errorBudget) >= burnRateThreshold}
 *             VÀ {@code (longWindowErrorRate / errorBudget) >= burnRateThreshold}.</li>
 *       </ul>
 *     </li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Distributed tracing kết hợp với log và metric như thế nào để tìm điểm nghẽn qua nhiều service?
 *   Kiểm chứng: chạy {@code q05_traceCorrelationCheck} và trả lời trong {@code ANSWER Q5}.
 */
public final class Ex01_BurnRateAlertAndTraceContext {

    private Ex01_BurnRateAlertAndTraceContext() {
    }

    // Q1 — SLO 99.9% trên 30 ngày (43,200 phút) cho bao nhiêu phút error budget?
    static final Double Q1_MONTHLY_ERROR_BUDGET_MINUTES = null;

    // Q2 — Trong W3C Trace Context, trace-id toàn số 0 (`0000...0000`) có hợp lệ không?
    static final Boolean Q2_ALL_ZERO_TRACE_ID_VALID = null;

    /** Đại diện giá trị W3C {@code traceparent} đã parse và kiểm chứng hợp lệ. */
    public record TraceParent(String version, String traceId, String parentId, String flags) {

        private static final Pattern HEX_2 = Pattern.compile("^[0-9a-f]{2}$");
        private static final Pattern HEX_16 = Pattern.compile("^[0-9a-f]{16}$");
        private static final Pattern HEX_32 = Pattern.compile("^[0-9a-f]{32}$");
        private static final String ZERO_TRACE_ID = "0".repeat(32);
        private static final String ZERO_SPAN_ID = "0".repeat(16);

        public static TraceParent parse(String header) {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public TraceParent nextChildSpan(String newSpanId) {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public String toHeaderValue() {
            return version + "-" + traceId + "-" + parentId + "-" + flags;
        }
    }

    /** Đánh giá cảnh báo đốt ngân sách lỗi theo nhiều cửa sổ thời gian (multi-window burn rate). */
    public static final class BurnRateAlertEvaluator {

        private BurnRateAlertEvaluator() {
        }

        public static boolean shouldPage(
                double sloTarget,
                double shortWindowErrorRate,
                double longWindowErrorRate,
                double burnRateThreshold) {
            throw new UnsupportedOperationException("TODO Q4");
        }
    }

    /** Phân loại cặp (Rate/Errors/Duration) vs (Utilization/Saturation/Errors). */
    static String methodForTarget(String targetKind) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    /** Khi gọi sang service B, traceId giữ nguyên còn spanId tạo mới. */
    static boolean preservesTraceIdAcrossServiceHop(TraceParent upstream, TraceParent downstream) {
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
