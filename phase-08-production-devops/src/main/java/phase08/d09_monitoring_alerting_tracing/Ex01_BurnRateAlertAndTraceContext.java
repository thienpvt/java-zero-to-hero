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
    static final Double Q1_MONTHLY_ERROR_BUDGET_MINUTES = 43.2d; // SOLUTION-VALUE

    // Q2 — Trong W3C Trace Context, trace-id toàn số 0 (`0000...0000`) có hợp lệ không?
    static final Boolean Q2_ALL_ZERO_TRACE_ID_VALID = false; // SOLUTION-VALUE

    /** Đại diện giá trị W3C {@code traceparent} đã parse và kiểm chứng hợp lệ. */
    public record TraceParent(String version, String traceId, String parentId, String flags) {

        private static final Pattern HEX_2 = Pattern.compile("^[0-9a-f]{2}$");
        private static final Pattern HEX_16 = Pattern.compile("^[0-9a-f]{16}$");
        private static final Pattern HEX_32 = Pattern.compile("^[0-9a-f]{32}$");
        private static final String ZERO_TRACE_ID = "0".repeat(32);
        private static final String ZERO_SPAN_ID = "0".repeat(16);

        public static TraceParent parse(String header) {
            // SOLUTION-BEGIN throw Q4
            if (header == null || header.isBlank()) {
                throw new IllegalArgumentException("Header traceparent không được null hoặc rỗng.");
            }
            String[] parts = header.strip().split("-", -1);
            if (parts.length != 4) {
                throw new IllegalArgumentException("traceparent phải có đúng 4 phần phân cách bởi '-'.");
            }
            String version = parts[0];
            String traceId = parts[1];
            String parentId = parts[2];
            String flags = parts[3];
            if (!HEX_2.matcher(version).matches() || "ff".equals(version)) {
                throw new IllegalArgumentException("version của traceparent không hợp lệ: " + version);
            }
            if (!HEX_32.matcher(traceId).matches() || ZERO_TRACE_ID.equals(traceId)) {
                throw new IllegalArgumentException("traceId không hợp lệ hoặc toàn số 0.");
            }
            if (!HEX_16.matcher(parentId).matches() || ZERO_SPAN_ID.equals(parentId)) {
                throw new IllegalArgumentException("parentId không hợp lệ hoặc toàn số 0.");
            }
            if (!HEX_2.matcher(flags).matches()) {
                throw new IllegalArgumentException("flags của traceparent không hợp lệ: " + flags);
            }
            return new TraceParent(version, traceId, parentId, flags);
            // SOLUTION-END
        }

        public TraceParent nextChildSpan(String newSpanId) {
            // SOLUTION-BEGIN throw Q4
            if (newSpanId == null || !HEX_16.matcher(newSpanId).matches() || ZERO_SPAN_ID.equals(newSpanId)) {
                throw new IllegalArgumentException("newSpanId phải là 16 ký tự hex thường khác all-zero.");
            }
            return new TraceParent(version, traceId, newSpanId, flags);
            // SOLUTION-END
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
            // SOLUTION-BEGIN throw Q4
            if (sloTarget <= 0.0d || sloTarget >= 1.0d
                    || burnRateThreshold <= 0.0d
                    || shortWindowErrorRate < 0.0d || shortWindowErrorRate > 1.0d
                    || longWindowErrorRate < 0.0d || longWindowErrorRate > 1.0d) {
                throw new IllegalArgumentException("Tham số SLO hoặc error rate ngoài miền hợp lệ.");
            }
            double errorBudget = 1.0d - sloTarget;
            double shortBurnRate = shortWindowErrorRate / errorBudget;
            double longBurnRate = longWindowErrorRate / errorBudget;
            return shortBurnRate >= burnRateThreshold && longBurnRate >= burnRateThreshold;
            // SOLUTION-END
        }
    }

    /** Phân loại cặp (Rate/Errors/Duration) vs (Utilization/Saturation/Errors). */
    static String methodForTarget(String targetKind) {
        // SOLUTION-BEGIN throw Q3
        return "service".equals(targetKind) ? "RED" : "USE";
        // SOLUTION-END
    }

    /** Khi gọi sang service B, traceId giữ nguyên còn spanId tạo mới. */
    static boolean preservesTraceIdAcrossServiceHop(TraceParent upstream, TraceParent downstream) {
        // SOLUTION-BEGIN throw Q5
        return upstream != null
                && downstream != null
                && upstream.traceId().equals(downstream.traceId())
                && !upstream.parentId().equals(downstream.parentId());
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Error budget = (1 - 0.999) * 43,200 phút = 0.001 * 43,200 = 43.2 phút downtime tương đương trong 30 ngày.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Không hợp lệ. Đặc tả W3C Trace Context cấm trace-id hoặc parent-id toàn số 0;
 * parser phải từ chối header này và không truyền nó thành hợp lệ sang downstream.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * RED (Rate, Errors, Duration) dùng cho service nhận request; USE (Utilization, Saturation, Errors)
 * dùng cho tài nguyên hạ tầng/pool như CPU, disk, connection pool. Alert nên bắt theo symptom
 * (như error budget burn rate ở nhiều cửa sổ thời gian) thay vì ngưỡng CPU tĩnh để tránh báo động giả.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Metric phát hiện triệu chứng (p99 tăng hoặc burn rate vượt ngưỡng), traceparent giữ nguyên traceId
 * xuyên suốt Service A -> Service B -> DB với từng spanId đo thời gian cho mỗi hop, còn MDC gắn traceId
 * vào từng dòng log để xem chi tiết lỗi của đúng request đó.
 * SOLUTION-END
 */
