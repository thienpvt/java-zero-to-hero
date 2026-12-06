package phase06.d10_testing_pyramid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase06.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase06.d10_testing_pyramid.Ex01_PyramidAndCoverageTraps.BoundaryMutantDetector;
import phase06.d10_testing_pyramid.Ex01_PyramidAndCoverageTraps.SuiteShape;
import phase06.d10_testing_pyramid.Ex01_PyramidAndCoverageTraps.TestSuitePortfolioEvaluator;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_PyramidAndCoverageTrapsTest {

    private static final String HINT_Q1 =
            "100% line coverage vẫn có thể bỏ sót lỗi nếu thiếu assertion hoặc thiếu giá trị biên.";
    private static final String HINT_Q2 =
            "Testing Pyramid đặt tầng UNIT rộng và nhanh nhất làm nền.";
    private static final String HINT_Q5 =
            "Mutant thoát khỏi bộ test được gọi là SURVIVED (ngược với KILLED).";

    @Test
    @DisplayName("Q1 dự đoán: 100% line coverage không đảm bảo code hết bug")
    void q01_coverageTrapPrediction() {
        assertPrediction("Q1_FULL_LINE_COVERAGE_GUARANTEES_BUG_FREE", false,
                Ex01_PyramidAndCoverageTraps.Q1_FULL_LINE_COVERAGE_GUARANTEES_BUG_FREE, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: UNIT là tầng lớn nhất và nhanh nhất trong Testing Pyramid")
    void q02_pyramidLargestLayerPrediction() {
        assertPrediction("Q2_LARGEST_FASTEST_PYRAMID_LAYER", "UNIT",
                Ex01_PyramidAndCoverageTraps.Q2_LARGEST_FASTEST_PYRAMID_LAYER, HINT_Q2);
    }

    @Test
    @DisplayName("Q3: BoundaryMutantDetector chứng minh chỉ bộ test có mốc biên 50_000 mới giết được mutant '>'")
    void q03_boundaryMutantKilledOnlyWithExactBoundary() {
        assertTrue(Ex01_PyramidAndCoverageTraps.isFreeShippingEligible(50_000));
        assertFalse(Ex01_PyramidAndCoverageTraps.isFreeShippingEligible(49_999));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_PyramidAndCoverageTraps.isFreeShippingEligible(-1));

        // Bộ test đạt 100% branch/line coverage nhưng thiếu điểm biên 50_000 -> mutant sống sót!
        boolean killedWithoutBoundary = BoundaryMutantDetector.isBoundaryMutantKilled(
                Ex01_PyramidAndCoverageTraps.MUTATED_STRICT_GREATER_THAN,
                List.of(10_000, 80_000));
        assertFalse(killedWithoutBoundary);

        // Bộ test có đúng điểm biên 50_000 -> giết chết mutant '>'!
        boolean killedWithBoundary = BoundaryMutantDetector.isBoundaryMutantKilled(
                Ex01_PyramidAndCoverageTraps.MUTATED_STRICT_GREATER_THAN,
                List.of(49_999, 50_000, 50_001));
        assertTrue(killedWithBoundary);
    }

    @Test
    @DisplayName("Q4: TestSuitePortfolioEvaluator phân loại HEALTHY_PYRAMID, ICE_CREAM_CONE, HOURGLASS")
    void q04_suiteShapeClassification() {
        assertEquals(SuiteShape.HEALTHY_PYRAMID, TestSuitePortfolioEvaluator.classify(120, 25, 5));
        assertEquals(SuiteShape.ICE_CREAM_CONE, TestSuitePortfolioEvaluator.classify(10, 20, 60));
        assertEquals(SuiteShape.HOURGLASS, TestSuitePortfolioEvaluator.classify(80, 5, 30));
        assertEquals(SuiteShape.UNBALANCED, TestSuitePortfolioEvaluator.classify(15, 10, 5));

        assertThrows(IllegalArgumentException.class,
                () -> TestSuitePortfolioEvaluator.classify(0, 0, 0));
    }

    @Test
    @DisplayName("Q5 dự đoán: mutant không bị bắt bởi test có trạng thái SURVIVED")
    void q05_survivedMutantStatusPrediction() {
        assertPrediction("Q5_UNCATCHED_MUTANT_STATUS", "SURVIVED",
                Ex01_PyramidAndCoverageTraps.Q5_UNCATCHED_MUTANT_STATUS, HINT_Q5);
    }
}
