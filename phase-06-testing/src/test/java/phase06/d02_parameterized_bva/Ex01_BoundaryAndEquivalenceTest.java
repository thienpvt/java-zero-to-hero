package phase06.d02_parameterized_bva;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase06.support.Predictions.assertPrediction;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import phase06.d02_parameterized_bva.Ex01_BoundaryAndEquivalence.EligibilitySummary;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_BoundaryAndEquivalenceTest {

    private static final String HINT_Q1 =
            "Miền [1, 1000] có 3 phân vùng: dưới ngưỡng (<= 0), hợp lệ (1..1000), vượt ngưỡng (>= 1001).";
    private static final String HINT_Q2 =
            "buggyFee viết 'amount < 100' nên tại 100 điều kiện đầu false và rơi xuống nhánh trả 12.";
    private static final String HINT_Q5 =
            "buggyFee(50)==5, buggyFee(250)==12, buggyFee(800)==20 giống hệt code đúng nên test giữa miền không bắt được lỗi.";

    @Test
    @DisplayName("Q1 dự đoán: miền [1, 1000] có 3 phân vùng tương đương")
    void q01_equivalencePartitionCountPrediction() {
        int actualPartitions = 3;
        assertPrediction("Q1_PARTITION_COUNT", actualPartitions,
                Ex01_BoundaryAndEquivalence.Q1_PARTITION_COUNT, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: buggyFee(100) trả 12 thay vì 5 do lỗi '<' thay cho '<='")
    void q02_buggyFeeBoundaryPrediction() {
        int actualAt100 = Ex01_BoundaryAndEquivalence.buggyFee(100);
        assertPrediction("Q2_BUGGY_FEE_AT_100", actualAt100,
                Ex01_BoundaryAndEquivalence.Q2_BUGGY_FEE_AT_100, HINT_Q2);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 500, 999, 1000})
    @DisplayName("Q3: validateDailyQuota chấp nhận đúng biên [1, 1000]")
    void q03_validateQuotaValidBoundaries(int validUnits) {
        assertDoesNotThrow(() -> Ex01_BoundaryAndEquivalence.validateDailyQuota(validUnits));
    }

    @ParameterizedTest
    @ValueSource(ints = {-10, 0, 1001, 2000})
    @DisplayName("Q3: validateDailyQuota từ chối ngoài biên [1, 1000]")
    void q03_validateQuotaInvalidBoundaries(int invalidUnits) {
        // Positive control chạy trước để skeleton thất bại đúng với TODO Q3.
        assertDoesNotThrow(() -> Ex01_BoundaryAndEquivalence.validateDailyQuota(1));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_BoundaryAndEquivalence.validateDailyQuota(invalidUnits));
    }

    @ParameterizedTest
    @CsvSource({
            "1, 5",
            "99, 5",
            "100, 5",
            "101, 12",
            "499, 12",
            "500, 12",
            "501, 20"
    })
    @DisplayName("Q3: calculateTierFee đúng tại mọi điểm biên bậc phí (CsvSource)")
    void q03_calculateTierFeeCsvBoundaries(int amount, int expectedFee) {
        assertEquals(expectedFee, Ex01_BoundaryAndEquivalence.calculateTierFee(amount));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_BoundaryAndEquivalence.calculateTierFee(0));
    }

    static Stream<Arguments> batchEligibilityCases() {
        return Stream.of(
                Arguments.of(List.of(1, 1000), 2, 0),
                Arguments.of(Arrays.asList(0, 1, 1000, 1001, null, -5), 2, 4),
                Arguments.of(List.of(0, -1, 1001), 0, 3)
        );
    }

    @ParameterizedTest
    @MethodSource("batchEligibilityCases")
    @DisplayName("Q4: evaluateBatchEligibility xử lý List phức tạp với MethodSource")
    void q04_evaluateBatchWithMethodSource(List<Integer> quantities, int expectedAccepted, int expectedRejected) {
        EligibilitySummary summary = Ex01_BoundaryAndEquivalence.evaluateBatchEligibility(quantities);
        assertEquals(new EligibilitySummary(expectedAccepted, expectedRejected), summary);
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_BoundaryAndEquivalence.evaluateBatchEligibility(List.of()));
    }

    @Test
    @DisplayName("Q5 dự đoán: chỉ kiểm tra giữa miền (50, 250, 800) bỏ sót lỗi off-by-one tại biên")
    void q05_midPartitionMissesOffByOnePrediction() {
        boolean catchesAtMidPoints = Ex01_BoundaryAndEquivalence.buggyFee(50) != 5
                || Ex01_BoundaryAndEquivalence.buggyFee(250) != 12
                || Ex01_BoundaryAndEquivalence.buggyFee(800) != 20;
        assertPrediction("Q5_MID_PARTITION_CATCHES_LT_VS_LE", catchesAtMidPoints,
                Ex01_BoundaryAndEquivalence.Q5_MID_PARTITION_CATCHES_LT_VS_LE, HINT_Q5);
    }
}
