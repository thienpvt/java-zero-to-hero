package phase09.d13_requirements_slo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d13_requirements_slo.Ex01_RequirementsSlo.RequestOutcome;
import phase09.d13_requirements_slo.Ex01_RequirementsSlo.SloEvaluation;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_RequirementsSloTest {

    private static final String HINT_Q2 =
            "30 ngày × 86_400 giây = 2_592_000 giây; 99.9% SLO cho phép 0.1% downtime.";

    @Test
    @DisplayName("Q2 dự đoán: error budget 30 ngày ở SLO 99.9% bằng 2592 giây")
    void q02_errorBudget30DaysAt999_prediction() {
        long actual = Ex01_RequirementsSlo.errorBudgetSeconds(
                new BigDecimal("99.9"), Duration.ofDays(30));
        assertPrediction("Q2_ERROR_BUDGET_SECONDS_30D_AT_99_9", actual,
                Ex01_RequirementsSlo.Q2_ERROR_BUDGET_SECONDS_30D_AT_99_9, HINT_Q2);
    }

    @Test
    @DisplayName("Q2 code: errorBudgetSeconds xử lý làm tròn HALF_UP, 100% và input biên")
    void q02_errorBudgetSeconds_roundingAndValidation() {
        assertEquals(0L, Ex01_RequirementsSlo.errorBudgetSeconds(
                new BigDecimal("100"), Duration.ofDays(30)));
        assertEquals(1L, Ex01_RequirementsSlo.errorBudgetSeconds(
                new BigDecimal("99.5"), Duration.ofSeconds(100)));
        assertThrows(NullPointerException.class,
                () -> Ex01_RequirementsSlo.errorBudgetSeconds(null, Duration.ofDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_RequirementsSlo.errorBudgetSeconds(BigDecimal.ZERO, Duration.ofDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_RequirementsSlo.errorBudgetSeconds(new BigDecimal("100.1"), Duration.ofDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_RequirementsSlo.errorBudgetSeconds(new BigDecimal("99.9"), Duration.ZERO));
    }

    @Test
    @DisplayName("B1 code: evaluateSloWindow tính availability và nearest-rank p95 chính xác")
    void b01_evaluateSloWindow_computesAvailabilityAndP95() {
        List<RequestOutcome> outcomes = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            outcomes.add(new RequestOutcome(i != 20, i * 10L));
        }
        SloEvaluation eval = Ex01_RequirementsSlo.evaluateSloWindow(
                outcomes, new BigDecimal("95.0"), 190L);
        assertEquals(new BigDecimal("95.0000"), eval.availabilityPct());
        assertEquals(190L, eval.p95LatencyMs());
        assertTrue(eval.availabilityMet());
        assertTrue(eval.latencyMet());

        SloEvaluation breached = Ex01_RequirementsSlo.evaluateSloWindow(
                outcomes, new BigDecimal("99.0"), 180L);
        assertFalse(breached.availabilityMet());
        assertFalse(breached.latencyMet());
    }

    @Test
    @DisplayName("B1 code: evaluateSloWindow và RequestOutcome từ chối input không hợp lệ")
    void b01_evaluateSloWindow_rejectsInvalidInputs() {
        assertEquals(0L, new RequestOutcome(true, 0L).latencyMs());
        assertThrows(IllegalArgumentException.class, () -> new RequestOutcome(true, -1L));
        assertThrows(IllegalArgumentException.class, () -> Ex01_RequirementsSlo.evaluateSloWindow(
                List.of(), new BigDecimal("99.0"), 100L));
        assertThrows(NullPointerException.class, () -> Ex01_RequirementsSlo.evaluateSloWindow(
                Collections.singletonList(null), new BigDecimal("99.0"), 100L));
        assertThrows(IllegalArgumentException.class, () -> Ex01_RequirementsSlo.evaluateSloWindow(
                List.of(new RequestOutcome(true, 10L)), new BigDecimal("101"), 100L));
        assertThrows(IllegalArgumentException.class, () -> Ex01_RequirementsSlo.evaluateSloWindow(
                List.of(new RequestOutcome(true, 10L)), new BigDecimal("99.0"), 0L));
    }
}
