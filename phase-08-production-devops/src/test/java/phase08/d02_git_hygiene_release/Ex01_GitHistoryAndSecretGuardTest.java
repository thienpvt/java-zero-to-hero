package phase08.d02_git_hygiene_release;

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
import phase08.d02_git_hygiene_release.Ex01_GitHistoryAndSecretGuard.Rule;
import phase08.d02_git_hygiene_release.Ex01_GitHistoryAndSecretGuard.SecretFinding;
import phase08.d02_git_hygiene_release.Ex01_GitHistoryAndSecretGuard.StagedDiffSecretScanner;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_GitHistoryAndSecretGuardTest {

    @Test
    @DisplayName("Q1 dự đoán: rebase 2 commit đổi cả 2 SHA")
    void q01_rebaseShaPrediction() {
        assertPrediction(
                "Q1_REBASED_COMMIT_COUNT_CHANGED",
                2,
                Ex01_GitHistoryAndSecretGuard.Q1_REBASED_COMMIT_COUNT_CHANGED,
                "Mỗi commit được replay lên base mới đều sinh parent + timestamp mới nên đổi SHA.");
    }

    @Test
    @DisplayName("Q2 dự đoán: thêm field JSON tùy chọn tương thích ngược là MINOR")
    void q02_semverBumpPrediction() {
        assertPrediction(
                "Q2_BACKWARD_COMPATIBLE_BUMP",
                "MINOR",
                Ex01_GitHistoryAndSecretGuard.Q2_BACKWARD_COMPATIBLE_BUMP,
                "SemVer: thêm tính năng tương thích ngược tăng MINOR.");
    }

    @Test
    @DisplayName("Q3: ff-only và squash giữ lịch sử main tuyến tính")
    void q03_mergeStrategyCheck() {
        assertTrue(Ex01_GitHistoryAndSecretGuard.isLinearHistoryWithoutForcePushOnMain("ff-only"));
        assertTrue(Ex01_GitHistoryAndSecretGuard.isLinearHistoryWithoutForcePushOnMain("squash"));
        assertFalse(Ex01_GitHistoryAndSecretGuard.isLinearHistoryWithoutForcePushOnMain("no-ff"));
    }

    @Test
    @DisplayName("Q4: StagedDiffSecretScanner cho qua template sạch và bắt đủ 4 loại rò rỉ")
    void q04_scannerDetectsLeaksAndAllowsPlaceholders() {
        String safeDiff = """
                diff --git a/.env.example b/.env.example
                +++ b/.env.example
                +DB_URL=jdbc:postgresql://postgres:5432/orders?password=${DB_PASSWORD}
                diff --git a/src/main/resources/application.yml b/src/main/resources/application.yml
                +++ b/src/main/resources/application.yml
                +url: jdbc:postgresql://postgres:5432/orders?password=<set-via-env>
                """;
        assertEquals(List.of(), StagedDiffSecretScanner.scanUnifiedDiff(safeDiff));

        String leakyDiff = """
                diff --git a/.env.prod b/.env.prod
                +++ b/.env.prod
                +API_KEY=AKIAIOSFODNN7EXAMPLE
                diff --git a/config/key.pem b/config/key.pem
                +++ b/config/key.pem
                +-----BEGIN RSA PRIVATE KEY-----
                diff --git a/src/main/java/App.java b/src/main/java/App.java
                +++ b/src/main/java/App.java
                -String old = "x";
                +String url = "jdbc:postgresql://db:5432/app?user=app&password=secret123";
                """;
        List<SecretFinding> expected = List.of(
                new SecretFinding(Rule.ENV_FILE_COMMITTED, ".env.prod"),
                new SecretFinding(Rule.AWS_ACCESS_KEY, ".env.prod"),
                new SecretFinding(Rule.PRIVATE_KEY_HEADER, "config/key.pem"),
                new SecretFinding(Rule.HARDCODED_JDBC_CREDENTIAL, "src/main/java/App.java"));
        assertEquals(expected, StagedDiffSecretScanner.scanUnifiedDiff(leakyDiff));
    }

    @Test
    @DisplayName("Q4: StagedDiffSecretScanner xử lý chuỗi rỗng và ném lỗi khi null")
    void q04_scannerRejectsNullAndHandlesBlank() {
        assertEquals(List.of(), StagedDiffSecretScanner.scanUnifiedDiff(""));
        assertThrows(IllegalArgumentException.class, () -> StagedDiffSecretScanner.scanUnifiedDiff(null));
    }

    @Test
    @DisplayName("Q5: xử lý secret lộ bắt buộc revoke trước, xóa trong commit mới không đủ")
    void q05_leakedSecretResponseCheck() {
        assertTrue(Ex01_GitHistoryAndSecretGuard.isSafeLeakedSecretResponse(true, false));
        assertFalse(Ex01_GitHistoryAndSecretGuard.isSafeLeakedSecretResponse(false, true));
    }
}
