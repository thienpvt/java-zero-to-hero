package phase08.d06_cicd_pipeline_gates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase08.d06_cicd_pipeline_gates.Ex01_PipelineGateEvaluator.DeploymentGateEvaluator;
import phase08.d06_cicd_pipeline_gates.Ex01_PipelineGateEvaluator.GateDecision;
import phase08.d06_cicd_pipeline_gates.Ex01_PipelineGateEvaluator.PipelineRun;
import phase08.d06_cicd_pipeline_gates.Ex01_PipelineGateEvaluator.PromotionPolicy;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_PipelineGateEvaluatorTest {

    @Test
    @DisplayName("Q1 dự đoán: rebuild riêng cho production phá tính bất biến của artifact")
    void q01_rebuildPerEnvPrediction() {
        assertPrediction(
                "Q1_REBUILD_PER_ENV_SAFE",
                false,
                Ex01_PipelineGateEvaluator.Q1_REBUILD_PER_ENV_SAFE,
                "Phải promote đúng immutable artifact digest đã pass staging.");
    }

    @Test
    @DisplayName("Q2 dự đoán: blind retry che giấu regression thật")
    void q02_flakyRetryPrediction() {
        assertPrediction(
                "Q2_BLIND_RETRY_HIDES_REAL_REGRESSION",
                true,
                Ex01_PipelineGateEvaluator.Q2_BLIND_RETRY_HIDES_REAL_REGRESSION,
                "Race condition thật có thể vượt qua retry: 3 và nổ ở production.");
    }

    @Test
    @DisplayName("Q3: pipeline fail-fast đặt lint/unit trước integration/scan/staging/prod")
    void q03_failFastStageOrderCheck() {
        assertTrue(Ex01_PipelineGateEvaluator.isFailFastStageOrder(
                List.of("lint", "unit", "integration", "scan", "staging", "prod")));
        assertFalse(Ex01_PipelineGateEvaluator.isFailFastStageOrder(
                List.of("prod", "unit")));
    }

    @Test
    @DisplayName("Q4: DeploymentGateEvaluator duyệt khi đủ gate và chặn đúng mọi lý do vi phạm")
    void q04_evaluatorApprovesCleanAndBlocksViolations() {
        PromotionPolicy strictPolicy = new PromotionPolicy(2, true, true);
        PipelineRun passing = new PipelineRun(
                "sha256:abc123", "sha256:abc123",
                true, true, true,
                0, 2,
                true, true);
        assertEquals(new GateDecision(true, List.of()), DeploymentGateEvaluator.evaluate(passing, strictPolicy));

        PipelineRun failing = new PipelineRun(
                "sha256:abc123", "sha256:def999",
                true, false, true,
                1, 0,
                false, false);
        GateDecision decision = DeploymentGateEvaluator.evaluate(failing, strictPolicy);
        assertFalse(decision.approved());
        assertEquals(List.of(
                "DIGEST_MISMATCH",
                "FAILED_TEST_GATE",
                "VULNERABILITY_THRESHOLD_EXCEEDED",
                "SMOKE_CHECK_FAILED",
                "MISSING_ROLLBACK_PLAN"), decision.blockingReasons());
    }

    @Test
    @DisplayName("Q4: DeploymentGateEvaluator từ chối tham số null hoặc digest rỗng")
    void q04_evaluatorRejectsInvalidInputs() {
        PromotionPolicy policy = new PromotionPolicy(0, false, false);
        PipelineRun valid = new PipelineRun("sha256:1", "sha256:1", true, true, true, 0, 0, false, false);
        assertTrue(DeploymentGateEvaluator.evaluate(valid, policy).approved());

        assertThrows(IllegalArgumentException.class, () -> DeploymentGateEvaluator.evaluate(null, policy));
        PipelineRun blankDigest = new PipelineRun(" ", "sha256:1", true, true, true, 0, 0, false, false);
        assertThrows(IllegalArgumentException.class, () -> DeploymentGateEvaluator.evaluate(blankDigest, policy));
    }

    @Test
    @DisplayName("Q5: deploy an toàn cần script idempotent và rollback artifact đã kiểm chứng")
    void q05_idempotentRollbackCheck() {
        assertTrue(Ex01_PipelineGateEvaluator.isSafeDeploymentOperation(true, true));
        assertFalse(Ex01_PipelineGateEvaluator.isSafeDeploymentOperation(false, true));
    }
}
