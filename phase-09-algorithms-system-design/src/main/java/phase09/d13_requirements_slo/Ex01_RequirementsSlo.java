package phase09.d13_requirements_slo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Requirements, scope và SLO.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 13 (Requirements, scope và SLO), câu 1–5.
 * Cần làm trước: xác định use case, actor và boundary của một ứng dụng.
 * Cách làm: trả lời Q1–Q5, điền dự đoán {@code Q2_ERROR_BUDGET_SECONDS_30D_AT_99_9} và cài code B1;
 * chạy {@code Ex01_RequirementsSloTest}.
 * <p>
 * Lưu ý: các phép tính trong bài là mô hình tất định (deterministic) minh họa bất biến SLO/SLI,
 * không phải số đo telemetry trên hệ thống production.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Functional requirement khác non-functional requirement thế nào?
 *   Bắt đầu: phân loại một hành động người dùng và một mục tiêu chất lượng.
 *   Tra cứu: use case và cách đo latency/availability.
 *   Hoàn thành khi: ANSWER Q1 phân biệt hành vi hệ thống với thuộc tính chất lượng có thể đo.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] SLI, SLO và SLA khác nhau thế nào?
 *   Bắt đầu: tính error budget cho SLO availability 99.9% trong cửa sổ 30 ngày (30 × 86_400 giây)
 *            và điền hằng số {@code Q2_ERROR_BUDGET_SECONDS_30D_AT_99_9} (thay {@code null}).
 *   Code: cài {@link #errorBudgetSeconds(BigDecimal, Duration)} tính số giây downtime cho phép:
 *         {@code (100 - sloPercent) / 100 * windowSeconds}, làm tròn {@code RoundingMode.HALF_UP} về {@code long}.
 *         Từ chối {@code null} ({@code NullPointerException}), {@code sloPercent <= 0} hoặc {@code > 100},
 *         và {@code window <= 0} ({@code IllegalArgumentException}).
 *   Hoàn thành khi: test Q2 xanh và ANSWER Q2 phân biệt phép đo, mục tiêu và cam kết cùng hậu quả.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Vì sao cần giới hạn scope trước khi chọn công nghệ?
 *   Bắt đầu: liệt kê non-goals cho luồng order.
 *   Tra cứu: requirement, giả định tải và chi phí vận hành.
 *   Hoàn thành khi: ANSWER Q3 liên hệ scope với quyết định công nghệ và phần phức tạp được tránh.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Khi nào modular monolith là lựa chọn hợp lý?
 *   Bắt đầu: xét một ứng dụng chưa có bằng chứng cần tách service.
 *   Tra cứu: boundary module, deployment và nhu cầu scale độc lập.
 *   Hoàn thành khi: ANSWER Q4 nêu điều kiện phù hợp và dấu hiệu nên đánh giá lại.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Requirement nào ảnh hưởng trực tiếp đến consistency hoặc durability?
 *   Bắt đầu: xét order, inventory và dữ liệu cần giữ.
 *   Tra cứu: invariant nghiệp vụ, transaction và retention.
 *   Hoàn thành khi: ANSWER Q5 nối yêu cầu không mất/cập nhật đúng dữ liệu với lựa chọn consistency/durability.
 * <p>
 * B1 [CODE]: cài {@link #evaluateSloWindow(List, BigDecimal, long)} trên tập mẫu {@link RequestOutcome}:
 *   <ul>
 *     <li>{@code availabilityPct = successCount * 100 / total}, làm tròn scale 4 {@code RoundingMode.HALF_UP}.</li>
 *     <li>{@code p95LatencyMs} dùng nearest-rank: sắp tăng dần, lấy phần tử 1-indexed thứ {@code ceil(0.95 * total)}.</li>
 *     <li>{@code availabilityMet} đúng khi {@code successCount * 100 >= minAvailabilityPct * total} (so sánh chính xác không sai số làm tròn).</li>
 *     <li>{@code latencyMet} đúng khi {@code p95LatencyMs <= maxP95LatencyMs}.</li>
 *     <li>Validate: không nhận {@code null}, {@code outcomes} rỗng, phần tử {@code null},
 *         {@code minAvailabilityPct <= 0} hoặc {@code > 100}, {@code maxP95LatencyMs <= 0}.</li>
 *   </ul>
 */
class Ex01_RequirementsSlo {

    /**
     * Dự đoán số giây error budget cho SLO availability 99.9% trong cửa sổ 30 ngày (30 × 86_400s).
     */
    static final Long Q2_ERROR_BUDGET_SECONDS_30D_AT_99_9 = null;

    record RequestOutcome(boolean success, long latencyMs) {
        RequestOutcome {
            throw new UnsupportedOperationException("TODO B1");
        }
    }

    record SloEvaluation(
            BigDecimal availabilityPct,
            long p95LatencyMs,
            boolean availabilityMet,
            boolean latencyMet) {
    }

    static long errorBudgetSeconds(BigDecimal sloPercent, Duration window) {
        throw new UnsupportedOperationException("TODO Q2");
    }

    static SloEvaluation evaluateSloWindow(
            List<RequestOutcome> outcomes,
            BigDecimal minAvailabilityPct,
            long maxP95LatencyMs) {
        throw new UnsupportedOperationException("TODO B1");
    }

    static String requirementsChecklist() {
        return "Actors:\nFunctional requirements:\nNon-functional requirements:\n"
                + "Scope and non-goals:\nAssumptions and workload:\nSLO/SLI:\n"
                + "Consistency and durability:\nRetention and privacy:\nUnknowns:\n";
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

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
