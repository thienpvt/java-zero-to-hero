# Giai đoạn 8 — Production & DevOps Fundamentals

Module Maven `phase-08-production-devops` chứa bài thực hành cho [11 mục trong giáo trình](../08-production-devops.md). Mỗi mục là một package `phase08.dNN_*` với file `Ex01_*.java` (`d01`–`d10` có đúng 5 nhãn `Q1`–`Q5`; `d11_capstone` dùng `B1`–`B5`) và lớp test JUnit 5 `Ex01_*Test.java` cùng package. Toàn bộ test chạy thuần JVM (< 2 giây) sử dụng SLF4J/Logback thật, Micrometer `SimpleMeterRegistry` thật và `com.sun.net.httpserver.HttpServer` nhúng.

Đây là nhánh lời giải của người biên soạn. Lời giải được đánh dấu `SOLUTION-BEGIN`/`SOLUTION-END` và `// SOLUTION-VALUE` trong `src/main/java`; nhánh khung cho người học sinh ra bằng `tools/verify-skeleton.ps1`.

## Bốn loại câu hỏi

| Nhãn | Ý nghĩa |
|------|---------|
| `[DỰ ĐOÁN]` | Điền hằng số dự đoán (`null` trên nhánh `exercises`) trước khi chạy test đối chiếu. |
| `[CODE]` | Cài đặt/hoàn thiện class hoặc method được đánh dấu TODO để test kiểm chứng hành vi. |
| `[DỰ ĐOÁN + CODE]` | Vừa điền hằng số dự đoán, vừa cài đặt hành vi tương ứng. |
| `[TỰ TRẢ LỜI]` | Viết giải thích ngắn gọn, đúng bản chất kỹ thuật trong khối `ANSWER`. |

## Chuẩn bị

- **JDK 21** (baseline của project).
- **Maven Wrapper** đi kèm repository (`mvnw` / `mvnw.cmd`).
- Phiên bản thư viện cố định trong `phase-08-production-devops/pom.xml`:
  - `org.slf4j:slf4j-api:2.0.18`
  - `ch.qos.logback:logback-classic:1.5.38`
  - `io.micrometer:micrometer-core:1.17.1`
  - `org.junit.jupiter:junit-jupiter:5.11.4` (kế thừa từ parent POM, scope test)

## Chạy test

Từ thư mục gốc repository:

```powershell
# Chạy toàn bộ module Phase 08
.\mvnw.cmd -f phase-08-production-devops/pom.xml test

# Chạy riêng một topic (ví dụ d07 hoặc capstone d11)
.\mvnw.cmd -f phase-08-production-devops/pom.xml "-Dtest=phase08/d07_structured_logging_mdc/Ex01_Slf4jMdcAndRedactionTest" test
.\mvnw.cmd -f phase-08-production-devops/pom.xml "-Dtest=phase08/d11_capstone/Ex01_ProductionReadyServiceCapstoneTest" test
```

## Cấu trúc module và bản đồ topic

| # | Package | Source / Test | Trọng tâm thực hành |
|:-:|---------|---------------|---------------------|
| 01 | `d01_build_reproducibility` | `Ex01_MavenReproducibleBuildAudit` | Lifecycle, nearest-wins, DOM XML `PomReproducibilityAuditor` |
| 02 | `d02_git_hygiene_release` | `Ex01_GitHistoryAndSecretGuard` | Rebase SHA, SemVer, `StagedDiffSecretScanner` |
| 03 | `d03_linux_jvm_runtime` | `Ex01_ProcessSignalsAndJvmMemory` | `SIGTERM`/`SIGKILL`, `ulimit -n`, `ContainerJvmSizingCalculator` |
| 04 | `d04_dockerfile_security` | `Ex01_DockerfileBestPractices` | Multi-stage, PID 1 exec form, layer cache, `DockerfileLinter` |
| 05 | `d05_docker_compose_local` | `Ex01_ComposeReadinessAndNetworking` | `service_healthy`, container DNS, `ComposeConfigValidator` |
| 06 | `d06_cicd_pipeline_gates` | `Ex01_PipelineGateEvaluator` | SHA-256 promotion, fail-fast stages, `DeploymentGateEvaluator` |
| 07 | `d07_structured_logging_mdc` | `Ex01_Slf4jMdcAndRedaction` | SLF4J + Logback `ListAppender`, `MDC` cleanup/propagation, redaction |
| 08 | `d08_metrics_micrometer` | `Ex01_MicrometerInstrumentationLab` | Micrometer `Timer`/`Counter`/`Gauge`/`MeterFilter`, cardinality |
| 09 | `d09_monitoring_alerting_tracing` | `Ex01_BurnRateAlertAndTraceContext` | RED/USE, multi-window burn rate, W3C `traceparent` |
| 10 | `d10_config_probes_shutdown` | `Ex01_ProbesConfigAndGracefulDrain` | Startup/Liveness/Readiness, fail-fast config, `GracefulLifecycleCoordinator` |
| 11 | `d11_capstone` | `Ex01_ProductionReadyServiceCapstone` | `B1`–`B5`: Embedded `HttpServer`, `MDC`, Micrometer, probes, graceful drain |

## Lưu ý kỹ thuật khi kiểm toán & chạy lab

- **SLF4J/Logback (`d07`, `d11`)**: test gắn `ListAppender<ILoggingEvent>` trực tiếp vào logger cụ thể và tháo/dừng trong `finally`/`@AfterEach` để tránh nhiễu giữa các test. Mọi `MDC.put` phải khôi phục hoặc xóa trong `finally`.
- **Micrometer (`d08`, `d11`)**: luôn tạo `SimpleMeterRegistry` riêng cho mỗi test và `close()` sau test; luôn dùng route template (`/api/orders/{id}`) cho tag `uri` và giữ strong reference tới `AtomicInteger` cho `Gauge`.
- **Auditors (`d01`, `d02`, `d04`, `d05`, `d06`)**: `PomReproducibilityAuditor` dùng DOM XML parser với secure processing tắt DOCTYPE/XXE; các linter/scanner khác xử lý thuần Java trên đầu vào chuẩn hóa, không cần shell hay Docker daemon.

## Kiểm tra skeleton

```powershell
.\tools\verify-skeleton.ps1 -Module phase-08-production-devops
.\tools\verify-skeleton.ps1 -Module phase-08-production-devops -Package d01_build_reproducibility -ExpectedQuestions 5
```

Gate đầy đủ báo `OK` khi bản skeleton biên dịch sạch và mọi test đều đỏ đúng lý do (`TODO Qn`, `TODO Bn` hoặc `thay null`), không có test skip và không có xanh ngoài allowlist.
