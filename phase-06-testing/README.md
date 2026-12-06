# Giai đoạn 6 — Testing

Module Maven `phase-06-testing` chứa bài thực hành cho [11 chủ đề trong giáo trình](../06-testing.md): 10 chủ đề nền tảng (`d01`–`d10`, mỗi chủ đề gồm `Q1`–`Q5`) và capstone (`d11_capstone`, gồm `B1`–`B5`).

Đây là nhánh lời giải của người biên soạn. Lời giải được đánh dấu `SOLUTION-BEGIN`/`SOLUTION-END` và `// SOLUTION-VALUE` chỉ trong `src/main/java`; nhánh khung người học được sinh và kiểm chứng bằng `tools/verify-skeleton.ps1`.

## Yêu cầu môi trường

- **JDK 21** (baseline của repository).
- **Maven Wrapper** (`./mvnw.cmd` hoặc `./mvnw`), đi kèm Apache Maven `3.9.9`.
- **Docker daemon** đang chạy: các bài `d07_integration_boundaries`, `d08_testcontainers_postgres` và `d11_capstone` chạy trên PostgreSQL `18.0` thật thông qua Testcontainers (`phase06.support.PostgresFixture`). Không dùng H2 thay PostgreSQL và không bỏ qua test Docker.
- Dependency cố định trong `phase-06-testing/pom.xml`: PostgreSQL JDBC `42.7.13`, Flyway `11.20.3` (`flyway-core` + `flyway-database-postgresql`), Mockito `5.23.0` (`mockito-core` + `mockito-junit-jupiter`), AssertJ `3.27.7`, Testcontainers `testcontainers-postgresql:2.0.3`, JUnit Jupiter `5.11.4` (kế thừa từ root POM).
- Root Surefire chạy với `-Duser.timezone=Pacific/Chatham`; các bài kiểm thử ngày/giờ luôn inject `Clock` hoặc `ZoneId` tường minh.

## Chạy test

Từ thư mục gốc repository:

```powershell
# Chạy toàn bộ module (yêu cầu Docker + PostgreSQL 18 cho d07, d08, d11)
.\mvnw.cmd -f phase-06-testing/pom.xml test

# Chạy một chủ đề cụ thể (ví dụ d01 hoặc capstone)
.\mvnw.cmd -f phase-06-testing/pom.xml "-Dtest=phase06/d01_junit_lifecycle/*Test" test
.\mvnw.cmd -f phase-06-testing/pom.xml "-Dtest=phase06/d11_capstone/*Test" test
```

## Cấu trúc package

| # | Package | Lớp bài tập (`src/main/java`) | Trọng tâm |
|:-:|---------|-------------------------------|-----------|
| 01 | `d01_junit_lifecycle` | `Ex01_LifecycleAndAssertions` | JUnit 5 `PER_METHOD`, `@BeforeEach`/`@AfterEach`, `assertAll`, `assertThrows`, `BigDecimal` scale |
| 02 | `d02_parameterized_bva` | `Ex01_BoundaryAndEquivalence` | EP & BVA (`0, 1, max, max+1`), `@ParameterizedTest` (`@CsvSource`, `@MethodSource`), lỗi `<` vs `<=` |
| 03 | `d03_test_doubles` | `Ex01_DummyStubSpyFakeMock` | 5 Test Doubles (Dummy, Stub, Spy, Fake, Mock), state vs behavior verification |
| 04 | `d04_mockito_fundamentals` | `Ex01_StubbingAndCaptor` | Mockito 5 `STRICT_STUBS`, `ArgumentCaptor`, `doThrow`, `verify(..., never())`, không mock value record |
| 05 | `d05_overmocking_refactoring` | `Ex01_FragileMockVsStateTest` | Over-mocking & tautological test vs Functional Core / Imperative Shell |
| 06 | `d06_time_random_determinism` | `Ex01_EliminatingFlakiness` | `Clock.fixed`, `ZoneId`, deterministic UUID/sequence, `CountDownLatch`, bỏ static mutable state |
| 07 | `d07_integration_boundaries` | `Ex01_PersistenceAndAdapterSlice` | Mock repository trap vs Flyway + JDBC + PostgreSQL 18 thật & commit visibility |
| 08 | `d08_testcontainers_postgres` | `Ex01_DisposablePostgresLab` | Shared container + `TRUNCATE ... RESTART IDENTITY CASCADE`, `ON CONFLICT`, `TIMESTAMPTZ`, `SKIP LOCKED` |
| 09 | `d09_http_contract_testing` | `Ex01_HttpApiBoundaryTestLab` | JDK `HttpServer` ephemeral port (`127.0.0.1:0`) + `HttpClient`, `201/400/401/404/409`, timeout, tolerant JSON |
| 10 | `d10_testing_pyramid` | `Ex01_PyramidAndCoverageTraps` | Testing Pyramid vs Ice-Cream Cone, assertion-free/coverage trap, boundary mutant detection |
| 11 | `d11_capstone` | `Ex01_OrderVerificationCapstone` | Capstone `B1`–`B5`: pure pricing, Fake/Mockito service, PG18 Flyway, `CyclicBarrier` concurrency, reset |

## Kiểm tra skeleton

```powershell
# Kiểm tra một topic (Q1..Q5)
.\tools\verify-skeleton.ps1 -Module phase-06-testing -Package d01_junit_lifecycle -ExpectedQuestions 5

# Kiểm tra toàn module
.\tools\verify-skeleton.ps1 -Module phase-06-testing
```

Mọi test trên nhánh khung phải đỏ với lý do `TODO Qn`, `TODO Bn` hoặc `thay null`, không có test bị skip và không có entity HTML thoát (`&lt;`/`&gt;`) bên trong `{@code ...}`.
