package phase08.d04_dockerfile_security;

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
import phase08.d04_dockerfile_security.Ex01_DockerfileBestPractices.DockerfileLinter;
import phase08.d04_dockerfile_security.Ex01_DockerfileBestPractices.LintFinding;
import phase08.d04_dockerfile_security.Ex01_DockerfileBestPractices.Rule;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_DockerfileBestPracticesTest {

    @Test
    @DisplayName("Q1 dự đoán: shell form ENTRYPOINT khiến java không giữ PID 1 để nhận SIGTERM trực tiếp")
    void q01_shellFormPid1Prediction() {
        assertPrediction(
                "Q1_SHELL_FORM_PID1_RECEIVES_SIGTERM",
                false,
                Ex01_DockerfileBestPractices.Q1_SHELL_FORM_PID1_RECEIVES_SIGTERM,
                "Shell form chạy /bin/sh -c làm PID 1 nên thường nuốt mất SIGTERM.");
    }

    @Test
    @DisplayName("Q2 dự đoán: đặt COPY src/ trước bước tải dependency phá cache mỗi lần sửa Java")
    void q02_layerCacheOrderPrediction() {
        assertPrediction(
                "Q2_SOURCE_BEFORE_POM_INVALIDATES_DEP_CACHE",
                true,
                Ex01_DockerfileBestPractices.Q2_SOURCE_BEFORE_POM_INVALIDATES_DEP_CACHE,
                "Mọi layer phía sau layer bị thay đổi đều phải build lại.");
    }

    @Test
    @DisplayName("Q3: runtime stage dùng image JRE/distroless gọn nhẹ thay vì JDK")
    void q03_multiStageRuntimeCheck() {
        assertTrue(Ex01_DockerfileBestPractices.isMinimalRuntimeImage("eclipse-temurin:21-jre-alpine"));
        assertFalse(Ex01_DockerfileBestPractices.isMinimalRuntimeImage("eclipse-temurin:21-jdk"));
    }

    @Test
    @DisplayName("Q4: DockerfileLinter cho qua multi-stage chuẩn và bắt đúng 5 lỗi phổ biến")
    void q04_linterAcceptsHardenedMultiStageAndFlagsViolations() {
        String cleanDockerfile = """
                FROM eclipse-temurin:21.0.5_11-jdk AS builder
                WORKDIR /workspace
                COPY pom.xml mvnw ./
                COPY .mvn .mvn
                RUN ./mvnw -B dependency:go-offline
                COPY src src
                RUN ./mvnw -B package -DskipTests

                FROM eclipse-temurin:21.0.5_11-jre-alpine
                RUN addgroup -S app && adduser -S app -G app
                USER app
                WORKDIR /app
                COPY --from=builder /workspace/target/app.jar app.jar
                ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70.0", "-jar", "app.jar"]
                """;
        assertEquals(List.of(), DockerfileLinter.lint(cleanDockerfile));

        String insecureDockerfile = """
                FROM eclipse-temurin:latest
                ARG DB_PASSWORD=hardcoded
                ADD https://example.com/agent.jar /app/agent.jar
                USER root
                ENTRYPOINT java -jar /app/agent.jar
                """;
        List<LintFinding> expected = List.of(
                new LintFinding(Rule.LATEST_BASE_IMAGE, 1),
                new LintFinding(Rule.SECRET_IN_ARG_OR_ENV, 2),
                new LintFinding(Rule.ADD_REMOTE_URL, 3),
                new LintFinding(Rule.SHELL_FORM_ENTRYPOINT_OR_CMD, 5),
                new LintFinding(Rule.MISSING_NON_ROOT_USER, 1));
        assertEquals(expected, DockerfileLinter.lint(insecureDockerfile));
    }

    @Test
    @DisplayName("Q4: DockerfileLinter xử lý line continuation và từ chối input null/blank")
    void q04_linterHandlesContinuationAndRejectsBlank() {
        String cleanPinnedDigest = """
                FROM eclipse-temurin@sha256:abcdef123456
                ENV APP_PORT=8080 \\
                    JAVA_TOOL_OPTIONS=-XX:+UseG1GC
                USER 1001:1001
                CMD ["java", "-jar", "app.jar"]
                """;
        assertEquals(List.of(), DockerfileLinter.lint(cleanPinnedDigest));
        assertThrows(IllegalArgumentException.class, () -> DockerfileLinter.lint("   "));
    }

    @Test
    @DisplayName("Q5: từ chối UID 0 hoặc root ở container runtime")
    void q05_nonRootSecurityCheck() {
        assertTrue(Ex01_DockerfileBestPractices.runsAsUnprivilegedUser("1001:1001"));
        assertFalse(Ex01_DockerfileBestPractices.runsAsUnprivilegedUser("0:0"));
        assertFalse(Ex01_DockerfileBestPractices.runsAsUnprivilegedUser("root"));
    }
}
