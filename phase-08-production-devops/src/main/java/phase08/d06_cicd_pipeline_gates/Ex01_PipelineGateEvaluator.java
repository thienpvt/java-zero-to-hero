package phase08.d06_cicd_pipeline_gates;

import java.util.ArrayList;
import java.util.List;

/**
 * CI/CD Pipeline Gates: Build Once Promote Immutable Artifact, fail-fast và rollback readiness.
 * <p>
 * Nguồn: 08-production-devops.md, mục 6 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code DeploymentGateEvaluator.evaluate(...)}
 * và hoàn thiện các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Rebuild lại artifact riêng cho môi trường production sau khi đã test xong ở staging có an toàn không?
 *   Bắt đầu   : điền {@code Q1_REBUILD_PER_ENV_SAFE} ({@code Boolean}) và giải thích nguyên tắc "build once, promote by digest" trong {@code ANSWER Q1}.
 *   Kiểm chứng: chạy {@code q01_rebuildPerEnvPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Bật {@code retry: 3} để làm xanh CI khi có flaky test mà không sửa nguyên nhân gốc gây rủi ro gì?
 *   Bắt đầu   : điền {@code Q2_BLIND_RETRY_HIDES_REAL_REGRESSION} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q02_flakyRetryPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Trình tự các stage trong pipeline CI/CD nên sắp xếp theo nguyên tắc nào để phản hồi nhanh và an toàn?
 *   Kiểm chứng: chạy {@code q03_failFastStageOrderCheck} và trả lời trong {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] {@code DeploymentGateEvaluator} cần kiểm tra những điều kiện bắt buộc nào trước khi cho phép promote lên production?
 *   Bắt đầu   : cài đặt {@code DeploymentGateEvaluator.evaluate(PipelineRun run, PromotionPolicy policy)}.
 *   Hợp đồng API:
 *   <ul>
 *     <li>Ném {@link IllegalArgumentException} nếu {@code run == null || policy == null}, hoặc
 *         {@code policy.maxHighVulnerabilities() < 0}, hoặc chuỗi digest/version null/blank.</li>
 *     <li>Kiểm tra lần lượt các cổng theo đúng thứ tự sau để gom danh sách {@code blockingReasons}:
 *       <ol>
 *         <li>{@code !run.stagingDigest().equals(run.candidateProdDigest())} -> thêm {@code "DIGEST_MISMATCH"}.</li>
 *         <li>{@code !run.unitTestsPassed() || !run.integrationTestsPassed() || !run.migrationDryRunPassed()}
 *             -> thêm {@code "FAILED_TEST_GATE"}.</li>
 *         <li>{@code run.criticalVulnerabilities() > 0 || run.highVulnerabilities() > policy.maxHighVulnerabilities()}
 *             -> thêm {@code "VULNERABILITY_THRESHOLD_EXCEEDED"}.</li>
 *         <li>{@code policy.requireSmokeCheck() && !run.stagingSmokePassed()}
 *             -> thêm {@code "SMOKE_CHECK_FAILED"}.</li>
 *         <li>{@code policy.requireRollbackPlan() && !run.rollbackPlanVerified()}
 *             -> thêm {@code "MISSING_ROLLBACK_PLAN"}.</li>
 *       </ol>
 *     </li>
 *     <li>Trả về {@code new GateDecision(blockingReasons.isEmpty(), List.copyOf(blockingReasons))}.</li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao bước deploy phải idempotent và cần chuẩn bị sẵn kế hoạch rollback/roll-forward?
 *   Kiểm chứng: chạy {@code q05_idempotentRollbackCheck} và viết {@code ANSWER Q5}.
 */
public final class Ex01_PipelineGateEvaluator {

    private Ex01_PipelineGateEvaluator() {
    }

    // Q1 — Rebuild lại JAR/image từ source cho production sau khi đã test staging có an toàn không?
    static final Boolean Q1_REBUILD_PER_ENV_SAFE = false; // SOLUTION-VALUE

    // Q2 — Bật retry: 3 cho flaky test mà không điều tra nguyên nhân có che giấu lỗi thật không?
    static final Boolean Q2_BLIND_RETRY_HIDES_REAL_REGRESSION = true; // SOLUTION-VALUE

    /** Dữ liệu đầu vào đại diện một lần chạy CI/CD cần xét duyệt promote production. */
    public record PipelineRun(
            String stagingDigest,
            String candidateProdDigest,
            boolean unitTestsPassed,
            boolean integrationTestsPassed,
            boolean migrationDryRunPassed,
            int criticalVulnerabilities,
            int highVulnerabilities,
            boolean stagingSmokePassed,
            boolean rollbackPlanVerified) {
    }

    /** Chính sách gate của môi trường production. */
    public record PromotionPolicy(
            int maxHighVulnerabilities,
            boolean requireSmokeCheck,
            boolean requireRollbackPlan) {
    }

    /** Kết quả duyệt promote lên production. */
    public record GateDecision(boolean approved, List<String> blockingReasons) {
    }

    /** Bộ đánh giá gate promote artifact lên production. */
    public static final class DeploymentGateEvaluator {

        private DeploymentGateEvaluator() {
        }

        public static GateDecision evaluate(PipelineRun run, PromotionPolicy policy) {
            // SOLUTION-BEGIN throw Q4
            if (run == null || policy == null
                    || policy.maxHighVulnerabilities() < 0
                    || run.criticalVulnerabilities() < 0
                    || run.highVulnerabilities() < 0
                    || run.stagingDigest() == null || run.stagingDigest().isBlank()
                    || run.candidateProdDigest() == null || run.candidateProdDigest().isBlank()) {
                throw new IllegalArgumentException("PipelineRun hoặc PromotionPolicy không hợp lệ.");
            }
            List<String> reasons = new ArrayList<>();
            if (!run.stagingDigest().equals(run.candidateProdDigest())) {
                reasons.add("DIGEST_MISMATCH");
            }
            if (!run.unitTestsPassed() || !run.integrationTestsPassed() || !run.migrationDryRunPassed()) {
                reasons.add("FAILED_TEST_GATE");
            }
            if (run.criticalVulnerabilities() > 0
                    || run.highVulnerabilities() > policy.maxHighVulnerabilities()) {
                reasons.add("VULNERABILITY_THRESHOLD_EXCEEDED");
            }
            if (policy.requireSmokeCheck() && !run.stagingSmokePassed()) {
                reasons.add("SMOKE_CHECK_FAILED");
            }
            if (policy.requireRollbackPlan() && !run.rollbackPlanVerified()) {
                reasons.add("MISSING_ROLLBACK_PLAN");
            }
            return new GateDecision(reasons.isEmpty(), List.copyOf(reasons));
            // SOLUTION-END
        }
    }

    /** Kiểm tra stage nhanh rẻ đứng trước stage chậm tốn tài nguyên. */
    static boolean isFailFastStageOrder(List<String> stages) {
        // SOLUTION-BEGIN throw Q3
        return List.of("lint", "unit", "integration", "scan", "staging", "prod").equals(stages);
        // SOLUTION-END
    }

    /** Kiểm tra deploy an toàn khi retry hoặc rollback. */
    static boolean isSafeDeploymentOperation(boolean idempotentDeployScript, boolean verifiedRollbackArtifact) {
        // SOLUTION-BEGIN throw Q5
        return idempotentDeployScript && verifiedRollbackArtifact;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Khong an toan. Rebuild lai tu source cho moi moi truong co the tao ra binary/image khac
 * (do dependency moi, thoi diem build khac hoac loi mang) ma chua tung duoc kiem thu o staging.
 * Dung chuan la "build once, promote immutable artifact" bang chinh SHA-256 digest da test.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Co. Retry mu quang che giau race condition, deadlock hoac loi phu thuoc thoi gian co that,
 * lam giam tin cay cua bo test va day loi tiem an ra production. Nen quarantine va sua goc re.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Sap xep theo nguyen tac fail-fast (nhanh va re truoc, cham va ton kem sau):
 * lint/compile -> unit test -> integration test -> image/CVE scan -> deploy staging -> smoke test -> promote prod.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Network hay runner CI co the bi dut giua chung va phai chay lai buoc deploy, nen script deploy
 * phai idempotent de khong tao trang thai hong khi chay lap. Ngoai ra can co san artifact digest truoc do
 * hoac ke hoach rollback/roll-forward de giam thoi gian gian doan neu su co xay ra.
 * SOLUTION-END
 */
