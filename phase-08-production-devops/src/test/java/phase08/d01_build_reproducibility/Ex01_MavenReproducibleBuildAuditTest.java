package phase08.d01_build_reproducibility;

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
import phase08.d01_build_reproducibility.Ex01_MavenReproducibleBuildAudit.AuditFinding;
import phase08.d01_build_reproducibility.Ex01_MavenReproducibleBuildAudit.PomReproducibilityAuditor;
import phase08.d01_build_reproducibility.Ex01_MavenReproducibleBuildAudit.Rule;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_MavenReproducibleBuildAuditTest {

    @Test
    @DisplayName("Q1 dự đoán: thứ tự 5 pha chính khi chạy mvn verify")
    void q01_mavenVerifyLifecyclePrediction() {
        assertPrediction(
                "Q1_VERIFY_LIFECYCLE_PHASES",
                "validate -> compile -> test -> package -> verify",
                Ex01_MavenReproducibleBuildAudit.Q1_VERIFY_LIFECYCLE_PHASES,
                "Thứ tự chuẩn từ validate -> compile -> test -> package -> verify.");
    }

    @Test
    @DisplayName("Q2 dự đoán: nearest definition wins chọn shared-core:1.5.0 ở độ sâu 1")
    void q02_nearestDependencyWinsPrediction() {
        assertPrediction(
                "Q2_RESOLVED_SHARED_CORE_VERSION",
                "1.5.0",
                Ex01_MavenReproducibleBuildAudit.Q2_RESOLVED_SHARED_CORE_VERSION,
                "Maven ưu tiên đường dẫn ngắn nhất từ root POM (độ sâu 1 thắng độ sâu 2).");
    }

    @Test
    @DisplayName("Q3: module con bỏ <version> để kế thừa từ dependencyManagement")
    void q03_dependencyManagementContractCheck() {
        assertTrue(Ex01_MavenReproducibleBuildAudit.isVersionInheritedFromManagement(true, ""));
        assertFalse(Ex01_MavenReproducibleBuildAudit.isVersionInheritedFromManagement(false, ""));
        assertFalse(Ex01_MavenReproducibleBuildAudit.isVersionInheritedFromManagement(true, "2.0.18"));
    }

    @Test
    @DisplayName("Q4: PomReproducibilityAuditor chấp nhận POM sạch và phát hiện đúng lỗi reproducibility")
    void q04_pomAuditorAcceptsCleanAndFlagsViolations() {
        String cleanPom = """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <properties>
                    <maven.compiler.release>21</maven.compiler.release>
                  </properties>
                  <dependencies>
                    <dependency>
                      <groupId>org.slf4j</groupId>
                      <artifactId>slf4j-api</artifactId>
                      <version>2.0.18</version>
                    </dependency>
                    <dependency>
                      <groupId>org.junit.jupiter</groupId>
                      <artifactId>junit-jupiter</artifactId>
                    </dependency>
                  </dependencies>
                </project>
                """;
        assertEquals(List.of(), PomReproducibilityAuditor.audit(cleanPom));

        String dirtyPom = """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <dependencies>
                    <dependency>
                      <groupId>com.acme</groupId>
                      <artifactId>legacy-sdk</artifactId>
                      <version>1.0</version>
                      <scope>system</scope>
                    </dependency>
                    <dependency>
                      <groupId>com.acme</groupId>
                      <artifactId>moving-lib</artifactId>
                      <version>LATEST</version>
                    </dependency>
                    <dependency>
                      <groupId>com.acme</groupId>
                      <artifactId>range-lib</artifactId>
                      <version>[1.0,2.0)</version>
                    </dependency>
                    <dependency>
                      <groupId>com.acme</groupId>
                      <artifactId>dev-lib</artifactId>
                      <version>1.2.0-SNAPSHOT</version>
                    </dependency>
                  </dependencies>
                </project>
                """;
        List<AuditFinding> expected = List.of(
                new AuditFinding(Rule.MISSING_COMPILER_RELEASE, "project"),
                new AuditFinding(Rule.SYSTEM_SCOPE, "com.acme:legacy-sdk"),
                new AuditFinding(Rule.UNPINNED_VERSION, "com.acme:moving-lib"),
                new AuditFinding(Rule.UNPINNED_VERSION, "com.acme:range-lib"),
                new AuditFinding(Rule.SNAPSHOT_DEPENDENCY, "com.acme:dev-lib"));
        assertEquals(expected, PomReproducibilityAuditor.audit(dirtyPom));
    }

    @Test
    @DisplayName("Q4: PomReproducibilityAuditor chặn input rỗng và DOCTYPE/XXE")
    void q04_pomAuditorRejectsInvalidAndXxe() {
        String minimalClean = """
                <project>
                  <properties><maven.compiler.release>21</maven.compiler.release></properties>
                </project>
                """;
        assertEquals(List.of(), PomReproducibilityAuditor.audit(minimalClean));

        assertThrows(IllegalArgumentException.class, () -> PomReproducibilityAuditor.audit(" "));
        String xxePom = """
                <?xml version="1.0"?>
                <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <project><properties><maven.compiler.release>21</maven.compiler.release></properties></project>
                """;
        assertThrows(IllegalArgumentException.class, () -> PomReproducibilityAuditor.audit(xxePom));
    }

    @Test
    @DisplayName("Q5: baseline build lặp lại yêu cầu Wrapper, pin version và outputTimestamp")
    void q05_reproducibleBuildChecklistCheck() {
        assertTrue(Ex01_MavenReproducibleBuildAudit.meetsReproducibleBuildBaseline(true, true, true));
        assertFalse(Ex01_MavenReproducibleBuildAudit.meetsReproducibleBuildBaseline(false, true, true));
        assertFalse(Ex01_MavenReproducibleBuildAudit.meetsReproducibleBuildBaseline(true, false, true));
    }
}
