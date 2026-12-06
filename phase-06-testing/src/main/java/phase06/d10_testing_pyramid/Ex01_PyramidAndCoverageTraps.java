package phase06.d10_testing_pyramid;

import java.util.List;
import java.util.function.IntPredicate;

/**
 * Testing Pyramid, Code Coverage và Mutation Traps
 *
 * <p>Nguồn: 06-testing.md, mục 10 (Testing Pyramid, Coverage và Mutation Traps), câu 1–5.
 * Cần làm trước: d09_http_contract_testing.
 * Cách làm: điền dự đoán Q1, Q2, Q5; cài đặt {@code isFreeShippingEligible}, {@code BoundaryMutantDetector}
 * và {@code TestSuitePortfolioEvaluator} cho Q3–Q4, hoàn thành ANSWER Q1–Q5; chạy {@code Ex01_PyramidAndCoverageTrapsTest}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code isFreeShippingEligible(int orderTotalCents)}:
 *       <ul>
 *         <li>Nếu {@code orderTotalCents < 0} ném {@link IllegalArgumentException}.</li>
 *         <li>Trả {@code true} khi {@code orderTotalCents >= 50_000}, ngược lại {@code false}.</li>
 *       </ul>
 *   </li>
 *   <li>{@code BoundaryMutantDetector.isBoundaryMutantKilled(IntPredicate candidateImpl, List<Integer> testInputs)}:
 *       <ul>
 *         <li>So sánh {@code candidateImpl.test(input)} với oracle chuẩn {@code isFreeShippingEligible(input)} trên từng phần tử
 *             trong {@code testInputs} (validate non-null).</li>
 *         <li>Trả {@code true} (mutant bị tiêu diệt / KILLED) nếu có ít nhất một {@code input} làm {@code candidateImpl}
 *             trả khác oracle; trả {@code false} (mutant sống sót / SURVIVED) nếu mọi input đều cho kết quả trùng oracle.</li>
 *       </ul>
 *   </li>
 *   <li>{@code TestSuitePortfolioEvaluator.classify(int unitCount, int integrationCount, int e2eCount)}:
 *       <ul>
 *         <li>Nếu bất kỳ số lượng nào {@code < 0} hoặc tổng {@code == 0} ném {@link IllegalArgumentException}.</li>
 *         <li>{@link SuiteShape#ICE_CREAM_CONE}: khi {@code e2eCount > unitCount} (đỉnh phình to hơn nền unit).</li>
 *         <li>{@link SuiteShape#HOURGLASS}: khi {@code unitCount >= e2eCount && e2eCount > integrationCount && unitCount > integrationCount}
 *             (nhiều unit và E2E nhưng hụt tầng integration ở giữa).</li>
 *         <li>{@link SuiteShape#HEALTHY_PYRAMID}: khi {@code unitCount > integrationCount && integrationCount >= e2eCount && unitCount >= 2 * (integrationCount + e2eCount)}.</li>
 *         <li>Các phân bố còn lại -> {@link SuiteShape#UNBALANCED}.</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] 100% line coverage có đảm bảo code không còn bug hay không?
 *   Bắt đầu   : đọc {@code assertionFreeSmokeRun()} và {@code mutatedGreaterThanOnly} bên dưới.
 *               Nếu một test chạy qua 100% số dòng nhưng không có assertion hoặc thiếu giá trị tại biên {@code 50_000},
 *               100% line coverage có bảo đảm code hết bug không? Điền {@code Q1_FULL_LINE_COVERAGE_GUARANTEES_BUG_FREE}.
 *   Kiểm chứng: chạy {@code q01_coverageTrapPrediction} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Trong Testing Pyramid lành mạnh, tầng test nào nên chiếm tỷ trọng lớn nhất và chạy nhanh nhất?
 *   Bắt đầu   : điền {@code "UNIT"}, {@code "INTEGRATION"} hoặc {@code "E2E"} vào {@code Q2_LARGEST_FASTEST_PYRAMID_LAYER}.
 *   Kiểm chứng: chạy {@code q02_pyramidLargestLayerPrediction} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE] Viết hàm kiểm tra ngưỡng miễn phí giao hàng đúng biên và bộ phát hiện boundary mutant ({@code >=} vs {@code >}).
 *   Bắt đầu   : cài đặt {@code isFreeShippingEligible(int)} và {@code BoundaryMutantDetector.isBoundaryMutantKilled(...)}.
 *   Kiểm chứng: chạy {@code q03_boundaryMutantKilledOnlyWithExactBoundary} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Phân loại hình dạng test suite ({@code HEALTHY_PYRAMID}, {@code ICE_CREAM_CONE}, {@code HOURGLASS}) dựa trên số lượng test từng tầng.
 *   Bắt đầu   : cài đặt {@code TestSuitePortfolioEvaluator.classify(int, int, int)}.
 *   Kiểm chứng: chạy {@code q04_suiteShapeClassification} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Trong mutation testing, trạng thái khi test suite chạy xong vẫn xanh dù code đã bị sửa hỏng logic gọi là gì?
 *   Bắt đầu   : điền {@code "KILLED"} hoặc {@code "SURVIVED"} vào {@code Q5_UNCATCHED_MUTANT_STATUS}.
 *   Kiểm chứng: chạy {@code q05_survivedMutantStatusPrediction} và viết {@code ANSWER Q5}.
 */
public final class Ex01_PyramidAndCoverageTraps {

    private Ex01_PyramidAndCoverageTraps() {
    }

    // Q1 — 100% line coverage có đảm bảo code hoàn toàn không có bug không?
    static final Boolean Q1_FULL_LINE_COVERAGE_GUARANTEES_BUG_FREE = false; // SOLUTION-VALUE

    // Q2 — Tầng test lớn nhất và chạy nhanh nhất trong Testing Pyramid lành mạnh ("UNIT", "INTEGRATION", "E2E").
    static final String Q2_LARGEST_FASTEST_PYRAMID_LAYER = "UNIT"; // SOLUTION-VALUE

    // Q5 — Trạng thái trong mutation testing khi mutant không bị test nào phát hiện ("KILLED" hoặc "SURVIVED").
    static final String Q5_UNCATCHED_MUTANT_STATUS = "SURVIVED"; // SOLUTION-VALUE

    public enum SuiteShape {
        HEALTHY_PYRAMID,
        ICE_CREAM_CONE,
        HOURGLASS,
        UNBALANCED
    }

    /** Mutant cố ý đổi '>=' thành '>' để minh họa test thiếu mốc 50_000 sẽ không giết được mutant. */
    static final IntPredicate MUTATED_STRICT_GREATER_THAN = totalCents -> totalCents > 50_000;

    public static boolean isFreeShippingEligible(int orderTotalCents) {
        // SOLUTION-BEGIN throw Q3
        if (orderTotalCents < 0) {
            throw new IllegalArgumentException("orderTotalCents must be >= 0");
        }
        return orderTotalCents >= 50_000;
        // SOLUTION-END
    }

    public static final class BoundaryMutantDetector {
        private BoundaryMutantDetector() {
        }

        public static boolean isBoundaryMutantKilled(IntPredicate candidateImpl, List<Integer> testInputs) {
            // SOLUTION-BEGIN throw Q3
            if (candidateImpl == null || testInputs == null || testInputs.isEmpty()) {
                throw new IllegalArgumentException("candidateImpl and non-empty testInputs are required");
            }
            for (Integer input : testInputs) {
                if (input == null) {
                    throw new IllegalArgumentException("testInputs must not contain null");
                }
                boolean expected = isFreeShippingEligible(input);
                boolean actual = candidateImpl.test(input);
                if (expected != actual) {
                    return true;
                }
            }
            return false;
            // SOLUTION-END
        }
    }

    public static final class TestSuitePortfolioEvaluator {
        private TestSuitePortfolioEvaluator() {
        }

        public static SuiteShape classify(int unitCount, int integrationCount, int e2eCount) {
            // SOLUTION-BEGIN throw Q4
            if (unitCount < 0 || integrationCount < 0 || e2eCount < 0 || (unitCount + integrationCount + e2eCount) == 0) {
                throw new IllegalArgumentException("Test counts must be >= 0 and total > 0");
            }
            if (e2eCount > unitCount) {
                return SuiteShape.ICE_CREAM_CONE;
            }
            if (unitCount > integrationCount && e2eCount > integrationCount && unitCount >= e2eCount) {
                return SuiteShape.HOURGLASS;
            }
            if (unitCount > integrationCount
                    && integrationCount >= e2eCount
                    && unitCount >= 2 * (integrationCount + e2eCount)) {
                return SuiteShape.HEALTHY_PYRAMID;
            }
            return SuiteShape.UNBALANCED;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Không. Line coverage chỉ đo dòng code có được thực thi qua hay không, không đo chất lượng assertion.
 * Một test không có assertion (assertion-free) hoặc bỏ qua điểm biên 50_000 vẫn đạt 100% coverage mà để lọt bug.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Tầng UNIT (Unit Test) chiếm tỷ trọng lớn nhất và chạy nhanh nhất ở đáy kim tự tháp, phản hồi gần như tức thì cho từng thay đổi logic thuần.
 * Integration và E2E có chi phí cao hơn nên tập trung kiểm chứng ranh giới thật và một số ít luồng đầu-cuối quan trọng.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Bộ test chỉ có (10_000, 80_000) chạy qua cả hai nhánh true/false nhưng để mutant '>' sống sót; thêm đúng điểm biên 50_000 mới giết được mutant ngay lập tức.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * HEALTHY_PYRAMID có nền unit áp đảo, integration vừa phải và E2E ít nhất; ICE_CREAM_CONE phình to tầng E2E chậm và dễ flaky; HOURGLASS bỏ trống tầng integration ở giữa nên hợp đồng DB/HTTP ít được kiểm chứng.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Mutant không bị test nào phát hiện được gọi là SURVIVED (sống sót), cho thấy test suite hiện tại thiếu assertion hoặc thiếu test case tại biên tương ứng.
 * SOLUTION-END
 */
