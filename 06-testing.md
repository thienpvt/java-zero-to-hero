# Giai đoạn 6 — Testing

## Mục tiêu

Xây dựng tư duy và kỹ năng kiểm thử tự động có giá trị thực tế cho hệ thống Java Backend: test nhanh ở tầng logic thuần, dùng Test Double đúng mục đích mà không over-mock, loại bỏ flaky test do thời gian/ngẫu nhiên/concurrency, kiểm thử boundary DB thật bằng Testcontainers PostgreSQL, kiểm thử HTTP contract và giữ Testing Pyramid cân bằng.

**Đầu ra:** bộ test tự động bao phủ từ unit test thuần JVM, test boundary & test doubles, đến integration test với PostgreSQL 18 thật qua Testcontainers và HTTP contract test trên loopback ephemeral port; mọi test độc lập thứ tự và không dùng H2 giả lập PostgreSQL.

## Điều kiện tiên quyết và phạm vi

- Baseline **JDK 21**, **Maven Wrapper** (`./mvnw.cmd`), **JUnit 5** (`5.11.4`), **AssertJ** (`3.27.7`), **Mockito 5** (`5.23.0`), **Flyway** (`11.20.3`), **PostgreSQL JDBC** (`42.7.13`) và **Testcontainers PostgreSQL** (`2.0.3`, image `postgres:18.0`).
- **Docker** phải đang chạy cho các bài integration DB (`d07`, `d08`, `d11`). Không thay PostgreSQL bằng H2 để kiểm chứng SQL, constraint, `ON CONFLICT`, `TIMESTAMPTZ` hay row lock.
- Parent POM chạy Surefire với `-Duser.timezone=Pacific/Chatham`; mọi code liên quan đến ngày/giờ phải nhận `Clock` hoặc `ZoneId` tường minh thay vì phụ thuộc timezone mặc định của máy.

---

## 1. JUnit 5 Lifecycle và Assertions

> Thực hành: [d01_junit_lifecycle](phase-06-testing/src/main/java/phase06/d01_junit_lifecycle/)

### Kiến thức cần nắm

- Mặc định trong JUnit 5 là `@TestInstance(TestInstance.Lifecycle.PER_METHOD)`: JUnit tạo một instance test class mới cho từng `@Test` method để các field instance không rò rỉ state giữa các test. Ngược lại, `PER_CLASS` dùng chung một instance cho cả class — chỉ nên bật khi có lý do rõ ràng và không giữ mutable state giữa các test.
- Vòng đời thực thi chuẩn: `@BeforeAll` (static theo mặc định) chạy một lần trước cả class; mỗi test chạy `@BeforeEach` -> `@Test` -> `@AfterEach`; cuối cùng `@AfterAll` chạy một lần. Nếu `@BeforeEach` ném exception, `@Test` bị bỏ qua nhưng `@AfterEach` vẫn chạy để dọn tài nguyên.
- `assertAll(...)` thực thi toàn bộ nhóm assertion và gom mọi lỗi thất bại cùng lúc, tránh kiểu dừng ở assertion đầu tiên khiến debug thiếu thông tin.
- `assertThrows(ExpectedType.class, executable)` trả về chính instance exception đã ném ra, giúp kiểm tra thêm message, field nghiệp vụ và `getCause()`.
- `BigDecimal.equals()` so sánh cả giá trị lẫn `scale` (`10.0` khác `10.00`), nên test tiền tệ phải dùng `compareTo(...) == 0` hoặc AssertJ `isEqualByComparingTo(...)`.

### Câu hỏi kiểm tra

1. Mặc định (`PER_METHOD`), JUnit 5 tạo instance test class như thế nào cho mỗi `@Test`?
2. Thứ tự chạy `@BeforeAll`, `@BeforeEach`, `@Test`, `@AfterEach`, `@AfterAll` là gì, và khi `@BeforeEach` ném lỗi thì `@AfterEach` có chạy không?
3. `assertAll` giải quyết nhược điểm gì so với việc viết nhiều `assertEquals` liên tiếp?
4. Làm sao kiểm tra `getCause()` và thông tin lỗi chi tiết sau khi dùng `assertThrows`?
5. Vì sao `assertEquals(new BigDecimal("10.0"), new BigDecimal("10.00"))` thất bại và cách kiểm tra đúng cho tiền tệ là gì?

### Bài thực hành

Chứng minh lifecycle `PER_METHOD` và hành vi `@AfterEach` khi `@BeforeEach` lỗi; cài đặt validator gom nhiều lỗi để kiểm chứng bằng `assertAll`, parser ném custom exception giữ `cause` để kiểm tra qua `assertThrows`, và hàm chuẩn hóa/so sánh `BigDecimal` không phụ thuộc `scale`.

---

## 2. Parameterized Tests, Equivalence Partitioning và Boundary Value Analysis

> Thực hành: [d02_parameterized_bva](phase-06-testing/src/main/java/phase06/d02_parameterized_bva/)

### Kiến thức cần nắm

- **Equivalence Partitioning (EP)** chia miền đầu vào thành các phân vùng có hành vi tương đương (ví dụ: dưới ngưỡng không hợp lệ `<= 0`, hợp lệ `1..1000`, vượt ngưỡng `>= 1001`), giúp chọn đại diện ít nhưng đủ phủ nhánh logic.
- **Boundary Value Analysis (BVA)** tập trung vào chính các điểm biên và sát biên (`min - 1`, `min`, `min + 1`, `max - 1`, `max`, `max + 1`) — nơi lỗi off-by-one (`<` thay cho `<=`, `>` thay cho `>=`) hay xảy ra nhất.
- Chỉ test một giá trị nằm giữa phân vùng (như `50` hay `250`) dễ bỏ sót lỗi sai dấu so sánh tại biên (`100` hoặc `500`).
- `@ParameterizedTest` kết hợp `@CsvSource` phù hợp cho bảng input/expected vô hướng đơn giản; `@MethodSource` phù hợp khi đầu vào hoặc đầu ra là collection, object phức tạp hoặc trường hợp cần factory method.

### Câu hỏi kiểm tra

1. Equivalence Partitioning giúp giảm số test case thế nào, và miền `[1, 1000]` thường chia thành bao nhiêu phân vùng?
2. Boundary Value Analysis tập trung vào những điểm nào để bắt lỗi off-by-one (`<` vs `<=`)?
3. Hãy cài đặt validator và hàm tính phí theo bậc đúng biên bằng `@ParameterizedTest` với `@CsvSource`.
4. Khi nào nên dùng `@MethodSource` thay cho `@CsvSource`?
5. Vì sao test chỉ chạy với giá trị giữa miền dễ tạo cảm giác an toàn giả tạo?

### Bài thực hành

Phát hiện lỗi `<` thay vì `<=` ở hàm tính phí mẫu tại điểm biên `100` và `500`; hoàn thiện bộ kiểm tra hạn mức `[1, 1000]`, hàm tính phí theo bậc và hàm đánh giá batch list dùng `@CsvSource` lẫn `@MethodSource`.

---

## 3. Test Doubles (Dummy, Stub, Spy, Fake, Mock)

> Thực hành: [d03_test_doubles](phase-06-testing/src/main/java/phase06/d03_test_doubles/)

### Kiến thức cần nắm

Theo phân loại của Gerard Meszaros, Test Double gồm 5 loại có vai trò khác nhau:

- **Dummy**: được truyền vào để thỏa chữ ký tham số/constructor, thực tế không được dùng đến (nếu bị gọi nhầm nên fail rõ ràng).
- **Stub**: trả về câu trả lời cố định đã chuẩn bị sẵn cho lời gọi trong test.
- **Spy**: ghi lại các lời gọi thực tế (số lần, tham số, thứ tự) để test kiểm tra sau khi chạy.
- **Fake**: có logic hoạt động rút gọn nhưng chạy thật (ví dụ repository lưu `Map` trong bộ nhớ có kiểm tra invariant idempotency và số dư), nhanh hơn DB thật rất nhiều.
- **Mock**: được cấu hình sẵn kỳ vọng tương tác và tự kiểm chứng xem SUT có gọi đúng như kỳ vọng hay không.

**State verification** kiểm tra kết quả/trạng thái sau khi hành động hoàn tất (ví dụ số dư cuối cùng trong Fake), thường bền vững hơn khi refactor nội bộ so với **behavior verification** (kiểm tra từng bước gọi helper).

### Câu hỏi kiểm tra

1. Phân biệt 5 loại Test Double (`Dummy`, `Stub`, `Spy`, `Fake`, `Mock`); loại nào có logic hoạt động rút gọn trong bộ nhớ?
2. State verification khác behavior verification ở điểm nào và loại nào ít gãy hơn khi refactor nội bộ?
3. Viết một Fake repository trong bộ nhớ giữ invariant số dư và idempotency như thế nào?
4. Dùng Spy kết hợp Fake để kiểm tra service chuyển khoản không gửi thông báo trùng khi nhận duplicate transferId.
5. Điều gì xảy ra khi truyền một strict Dummy vào luồng code lại vô tình gọi tới nó?

### Bài thực hành

Tự viết `InMemoryLedgerFake`, `RecordingAuditSpy` và `TransferService` thuần Java (không framework mock); kiểm chứng state cuối cùng, idempotency, chặn thông báo trùng và tốc độ chạy dưới vài mili-giây.

---

## 4. Mockito 5 Fundamentals

> Thực hành: [d04_mockito_fundamentals](phase-06-testing/src/main/java/phase06/d04_mockito_fundamentals/)

### Kiến thức cần nắm

- Mockito phù hợp để stub/verify các **port biên** (gateway gửi mail, payment client, clock/ID adapter) khi viết test cho service điều phối.
- `@ExtendWith(MockitoExtension.class)` bật chế độ `STRICT_STUBS` mặc định: Mockito báo `UnnecessaryStubbingException` nếu bạn khai báo `when(...).thenReturn(...)` mà test không hề dùng, và báo `PotentialStubbingProblem` nếu gọi mock với tham số khác với stub đã cài.
- `ArgumentCaptor<T>` giúp bắt object thực tế mà SUT truyền vào dependency để assert chi tiết từng trường thay vì chỉ dùng `any()`.
- Hàm trả `void` không viết được bên trong `when(...)`; phải dùng cú pháp `doThrow(...).when(mock).voidMethod(...)` hoặc `doNothing()`.
- `verify(mock, never()).method(...)` xác nhận một tác dụng phụ (như gửi email hoặc đánh dấu đã gửi) **không** xảy ra ở nhánh lỗi/idempotent.
- **Anti-pattern:** không mock value object, DTO hay Java `record` (như `Money`, `Invoice`, `OrderItem`). Hãy tạo instance thật vì mock value object làm mất `equals`/`hashCode`, thiếu invariant và tạo stub thừa.

### Câu hỏi kiểm tra

1. Chế độ `STRICT_STUBS` mặc định của Mockito 5 phát hiện lỗi gì khi có stub không được gọi?
2. Khi nào nên dùng `ArgumentCaptor` thay cho `any()` trong `verify`?
3. Cách kiểm chứng nhánh lỗi không gây tác dụng phụ ngoài ý muốn bằng `doThrow` và `verify(..., never())` là gì?
4. Vì sao `when(mock.voidMethod(...))` không biên dịch và cần dùng `doThrow`?
5. Vì sao việc mock value object hoặc Java `record` là một anti-pattern?

### Bài thực hành

Cài đặt `InvoiceDispatcher` xử lý gửi hóa đơn qua `EmailGateway` và đánh dấu trạng thái trong `InvoiceRepository`; dùng `@ExtendWith(MockitoExtension.class)`, `when/thenReturn`, `ArgumentCaptor`, `doThrow` và `verify(..., never())`.

---

## 5. Over-mocking, Tautological Tests và Functional Core / Imperative Shell

> Thực hành: [d05_overmocking_refactoring](phase-06-testing/src/main/java/phase06/d05_overmocking_refactoring/)

### Kiến thức cần nắm

- **Over-mocking** xảy ra khi test mock luôn cả các class logic nội bộ cùng module, trả về giá trị giả cho mọi bước tính toán rồi chỉ `verify` thứ tự gọi.
- Hậu quả kép:
  1. **Tautological test**: test chỉ lặp lại kịch bản do mock dựng nên; nếu code thật có bug tính toán (ví dụ cộng nhầm dấu `+` thành `-`), test vẫn xanh vì logic thật chưa từng được kiểm chứng.
  2. **Fragile test**: chỉ cần đổi tên hoặc gộp helper nội bộ dù hành vi domain giữ nguyên, test lập tức gãy.
- Giải pháp kiến trúc là tách **Functional Core** (logic tính toán thuần, bất biến, không I/O, test trực tiếp không cần mock) khỏi **Imperative Shell** (lớp điều phối I/O mỏng chỉ gọi core, gateway, store).

### Câu hỏi kiểm tra

1. Test chỉ mock các helper nội bộ và verify số lần gọi có bắt được bug logic trong bản thân các helper đó không?
2. Khi một service cộng nhầm giảm giá thay vì trừ giảm giá, vì sao test dùng mock cứng vẫn có thể báo xanh?
3. Làm sao tách Functional Core thuần Java để unit test không cần bất kỳ mock nào?
4. Tầng Imperative Shell nên được test như thế nào sau khi tách core?
5. Những dấu hiệu nào khi code review cho thấy một file test đang bị over-mocking?

### Bài thực hành

Phân tích một `BrokenCheckoutWithSignBug` có bug cộng nhầm giảm giá vẫn qua mặt được mock-only test; tách thành `PureDiscountCalculator` (Functional Core) và `CheckoutOrchestrator` (Imperative Shell), kèm hàm phát hiện test profile có dấu hiệu over-mocking.

---

## 6. Eliminating Flaky Tests (Time, Random, Concurrency và Order)

> Thực hành: [d06_time_random_determinism](phase-06-testing/src/main/java/phase06/d06_time_random_determinism/)

### Kiến thức cần nắm

Bốn nguồn flaky test phổ biến nhất trong Java backend và cách triệt tiêu tận gốc:

1. **Thời gian hệ thống (`Instant.now()`, `LocalDate.now()`)**: ranh giới nửa đêm hoặc khác biệt timezone (ví dụ `17:30Z` là `2026-06-01` ở UTC nhưng đã sang `2026-06-02` ở `Asia/Ho_Chi_Minh` `+07:00`). Luôn inject `java.time.Clock` và `ZoneId` tường minh; dùng `Clock.fixed(...)` trong test.
2. **Ngẫu nhiên (`UUID.randomUUID()`, `Random`)**: không tái lập được khi fail. Inject `Supplier<UUID>` hoặc `LongSupplier` để kiểm chứng chính xác đầu ra trong test.
3. **Chờ bất đồng bộ bằng `Thread.sleep(...)`**: vừa làm suite chậm giả tạo, vừa dễ fail khi CI tải cao. Dùng `CountDownLatch`, `CompletableFuture.get(timeout, unit)` hoặc barrier có deadline hữu hạn.
4. **Mutable static state dùng chung giữa các test**: gây phụ thuộc thứ tự chạy (`testA` chạy trước `testB` thì xanh, đảo ngược thì đỏ). Mỗi test phải sở hữu instance state sạch và độc lập.

### Câu hỏi kiểm tra

1. Cùng một `Instant` `2026-06-01T17:30:00Z`, vì sao kiểm tra ngày theo `Asia/Ho_Chi_Minh` khác với UTC và dễ gây flaky test quanh nửa đêm?
2. Cách dùng `Clock.fixed` và `ZoneId` tường minh để test hết hạn coupon ổn định ở mọi múi giờ là gì?
3. Làm sao kiểm thử deterministic cho bộ sinh idempotency key vốn dùng UUID và sequence?
4. Vì sao `Thread.sleep` trong test concurrency gây flaky và nên thay bằng cơ chế đồng bộ nào?
5. Static mutable cache ảnh hưởng thế nào đến tính độc lập thứ tự chạy của `@Test`?

### Bài thực hành

Triển khai `DeterministicCouponValidator` nhận `Clock` + `ZoneId`, `DeterministicIdempotencyKeyGenerator` nhận supplier, `AsyncJobCoordinator` dùng `CountDownLatch` có timeout thay cho `Thread.sleep`, và `OrderIndependentRateLimiter` loại bỏ static state.

---

## 7. Integration Testing Boundaries (JDBC, Flyway và Mock Trap)

> Thực hành: [d07_integration_boundaries](phase-06-testing/src/main/java/phase06/d07_integration_boundaries/)

### Kiến thức cần nắm

- Unit test mock `Repository` chỉ chứng minh service xử lý đúng với dữ liệu giả mà mock trả về; nó **không** kiểm tra được SQL syntax, tên cột, kiểu dữ liệu, `CHECK`/`UNIQUE`/`FOREIGN KEY` constraint, SQLSTATE hay migration Flyway.
- Ngược lại, integration test chạy query thật trên PostgreSQL sẽ bắt được ngay lỗi SQL sai chính tả hoặc vi phạm constraint (`SQLSTATE 23505` cho unique violation, `23514` cho check violation).
- Khi kiểm chứng persistence, đừng chỉ đọc lại trên chính `Connection` vừa ghi khi chưa commit (uncommitted data vẫn thấy trong cùng transaction nhưng sẽ biến mất nếu rollback). Phải commit xong rồi mở/mượn một **connection độc lập** để xác nhận dữ liệu thực sự bền vững.
- Unit test và integration test bổ trợ cho nhau: unit test kiểm tra nhanh hàng loạt nhánh nghiệp vụ phức tạp; integration test xác minh hợp đồng tại ranh giới DB/SQL thật.

### Câu hỏi kiểm tra

1. Test service với `Mockito.mock(Repository.class)` có phát hiện được lỗi sai tên cột SQL hay thiếu constraint `UNIQUE` không?
2. Vì sao đọc lại dòng vừa ghi trên cùng một connection chưa commit chưa chứng minh transaction đã bền vững?
3. Triển khai Flyway migration chạy trên `DataSource` PostgreSQL thật như thế nào?
4. Cài đặt JDBC repository ánh xạ lỗi `UNIQUE` (`SQLSTATE 23505`) và xác minh dữ liệu đã commit từ connection độc lập.
5. Integration test có nên thay thế toàn bộ unit test trong dự án không?

### Bài thực hành

So sánh trực tiếp một `Mockito` test cho thấy nó bỏ qua lỗi SQL/constraint, rồi viết Flyway migration và `JdbcCustomerRepository` chạy trên Testcontainers PostgreSQL 18 thật (`PostgresFixture.shared()`), kiểm chứng commit visibility qua connection thứ hai.

---

## 8. Testcontainers và Kiểm thử Hành vi Riêng của PostgreSQL

> Thực hành: [d08_testcontainers_postgres](phase-06-testing/src/main/java/phase06/d08_testcontainers_postgres/)

### Kiến thức cần nắm

- Khởi động container mới cho từng `@Test` rất chậm; mẫu hiệu quả là dùng **một shared container ấm** cho cả test suite (`PostgresFixture.shared()`) kết hợp dọn sạch dữ liệu giữa các test bằng `TRUNCATE TABLE ... RESTART IDENTITY CASCADE` hoặc reset schema.
- `RESTART IDENTITY` đặt lại sequence/identity về `1`, giúp assertion trên ID sinh tự động lặp lại nhất quán qua nhiều test.
- Không dùng H2 (`MODE=PostgreSQL`) để giả lập PostgreSQL vì nhiều cơ chế sống còn khác biệt:
  - `INSERT ... ON CONFLICT (key) DO UPDATE SET ...` (upsert nguyên tử).
  - `TIMESTAMP WITH TIME ZONE` lưu instant chuẩn xác với `OffsetDateTime`/`Instant`.
  - `SELECT ... FOR UPDATE SKIP LOCKED` cho worker queue — hai transaction trên hai connection khác nhau tự động bỏ qua dòng đang bị lock thay vì chặn nhau hoặc xử lý trùng.

### Câu hỏi kiểm tra

1. Sau khi `TRUNCATE TABLE ... RESTART IDENTITY CASCADE`, giá trị `IDENTITY` sinh ra ở bản ghi tiếp theo bắt đầu lại từ bao nhiêu?
2. Cách cô lập dữ liệu nhanh giữa các test khi dùng chung một container PostgreSQL ấm là gì?
3. Triển khai upsert cộng dồn metric bằng `INSERT ... ON CONFLICT DO UPDATE` và lưu `TIMESTAMPTZ` chính xác bất kể timezone JVM.
4. Dùng `SELECT ... FOR UPDATE SKIP LOCKED` để hai connection đồng thời nhận hai job khác nhau mà không tranh chấp trùng.
5. H2 ở chế độ tương thích PostgreSQL có thay thế hoàn toàn Testcontainers PostgreSQL được không?

### Bài thực hành

Chạy trên `PostgresFixture.shared()`: hoàn thiện helper `truncateTables` có whitelist tên bảng, upsert metric với `ON CONFLICT DO UPDATE`, và thí nghiệm 2 worker tranh job bằng `FOR UPDATE SKIP LOCKED` trên hai connection độc lập.

---

## 9. HTTP và API Contract Testing

> Thực hành: [d09_http_contract_testing](phase-06-testing/src/main/java/phase06/d09_http_contract_testing/)

### Kiến thức cần nắm

- Contract test ở biên HTTP xác minh những gì client thật sự nhìn thấy qua dây mạng: HTTP status (`201`, `400`, `401`, `404`, `409`), header (`Location`, `Content-Type: application/problem+json`), payload JSON và timeout.
- Luôn bind test server trên loopback với **ephemeral port** (`new InetSocketAddress("127.0.0.1", 0)`) để tránh đụng độ port cố định (`8080`) khi chạy song song hoặc trên CI.
- Client HTTP luôn phải cấu hình `requestTimeout` hữu hạn (`HttpRequest.Builder.timeout(...)`) và kiểm chứng đường xử lý `HttpTimeoutException` khi upstream phản hồi chậm.
- **Tương thích ngược JSON (Backward Compatibility)**: theo nguyên tắc tolerant reader, client nên bỏ qua các field mới chưa biết trong response JSON; nhờ đó server thêm một optional field mới sẽ **không** làm vỡ consumer cũ, trong khi xóa/đổi tên field bắt buộc hoặc đổi kiểu dữ liệu là breaking change.

### Câu hỏi kiểm tra

1. Vì sao HTTP test nên bind địa chỉ `127.0.0.1` với port `0` thay vì hard-code port `8080`?
2. Kiểm chứng đầy đủ các status `201 + Location`, `400`, `401`, `404`, `409` và `Content-Type: application/problem+json` qua `HttpClient`.
3. Cách kiểm thử client HTTP xử lý timeout hữu hạn khi server phản hồi chậm là gì?
4. Viết parser JSON tolerant bỏ qua unknown fields để bảo toàn tương thích khi schema tiến hóa.
5. Thêm một optional field mới vào response JSON (với consumer tolerant) có phải là breaking change không?

### Bài thực hành

Dựng server HTTP nhúng bằng JDK `com.sun.net.httpserver.HttpServer` trên ephemeral loopback port; dùng `java.net.http.HttpClient` kiểm tra đủ mã lỗi, header, timeout và tolerant JSON parsing.

---

## 10. Testing Pyramid, Code Coverage và Mutation Traps

> Thực hành: [d10_testing_pyramid](phase-06-testing/src/main/java/phase06/d10_testing_pyramid/)

### Kiến thức cần nắm

- **Testing Pyramid** khuyến nghị nền móng rộng gồm unit test nhanh và độc lập, tầng giữa vừa phải cho integration/slice test (DB/HTTP), và đỉnh hẹp cho một số ít end-to-end test luồng quan trọng.
- **Ice-Cream Cone** là anti-pattern ngược lại: ít unit test, phần lớn là E2E/UI test chậm, đắt đỏ và dễ flaky, khiến CI mất hàng chục phút mới báo lỗi đơn giản.
- **Line/Branch Coverage 100% không đồng nghĩa không có bug**:
  - Test không có assertion (assertion-free test) vẫn chạy qua 100% số dòng nhưng chẳng phát hiện lỗi gì.
  - Test thiếu giá trị tại biên để **mutant** (như đổi `>=` thành `>`) sống sót (**SURVIVED**) thay vì bị tiêu diệt (**KILLED**).

### Câu hỏi kiểm tra

1. 100% line coverage có đảm bảo code không còn bug hay không?
2. Trong Testing Pyramid lành mạnh, tầng test nào nên chiếm tỷ trọng lớn nhất và chạy nhanh nhất?
3. Viết hàm kiểm tra ngưỡng miễn phí giao hàng đúng biên và bộ phát hiện boundary mutant (`>=` vs `>`).
4. Phân loại hình dạng test suite (`HEALTHY_PYRAMID`, `ICE_CREAM_CONE`, `HOURGLASS`) dựa trên số lượng test từng tầng.
5. Trong mutation testing, trạng thái khi test suite chạy xong vẫn xanh dù code đã bị sửa hỏng logic gọi là gì?

### Bài thực hành

Xây dựng `BoundaryMutantDetector` chứng minh test thiếu điểm biên để mutant `total > 50000` sống sót, và `TestSuitePortfolioEvaluator` đánh giá cân bằng cấu trúc của một test suite.

---

## 11. Capstone — Kiểm thử toàn diện Coupon & Order Reservation

> Thực hành: [d11_capstone](phase-06-testing/src/main/java/phase06/d11_capstone/)

### Kiến thức cần nắm

Capstone kết hợp toàn bộ Testing Pyramid trên một module đặt giữ hàng có mã giảm giá (`Coupon & Order Reservation`):

- **Tầng Unit (Functional Core)**: tính giá sau giảm giá và kiểm tra hạn coupon bằng `Clock` cố định, xác minh mọi điểm biên số lượng `1..100` và ngưỡng đơn tối thiểu.
- **Tầng Service (Test Doubles)**: bảo đảm idempotency theo `idempotencyKey`, cô lập lỗi từ `NotificationPort` bằng Fake store + Mockito `ArgumentCaptor` + `verify(..., never())`.
- **Tầng Integration (PostgreSQL 18 + Flyway)**: migration schema chuẩn constraint (`CHECK`, `UNIQUE`, `FOREIGN KEY`), conditional stock update nguyên tử trong transaction, kiểm chứng độ bền vững trên connection độc lập.
- **Tầng Concurrency & Test Hygiene**: chứng minh hai connection đồng thời tranh tồn kho bằng `CyclicBarrier` không bao giờ oversell (`initialStock == finalStock + reservedSum`), và dọn sạch dữ liệu bằng `TRUNCATE ... RESTART IDENTITY CASCADE` để test chạy lại theo mọi thứ tự.

### Câu hỏi kiểm tra

1. Logic tính giá và kiểm tra hạn coupon nên đặt ở tầng nào để test nhanh nhất mà không cần DB hay Mockito?
2. Khi `idempotencyKey` được gửi lặp lại, service cần trả kết quả gì và xử lý side-effect thông báo ra sao?
3. Conditional `UPDATE ... WHERE stock >= ?` kết hợp `CHECK (stock >= 0)` bảo vệ invariant tồn kho thế nào khi có 2 request đồng thời?
4. Làm sao kiểm chứng hai worker concurrency trên PostgreSQL thật mà không dùng `Thread.sleep` để căn giờ?
5. Cần áp dụng chiến lược dọn dữ liệu nào để toàn bộ integration test của capstone chạy lặp lại được theo mọi thứ tự?

### Bài thực hành

Hoàn thiện lần lượt 5 bước `B1`–`B5` trong `Ex01_OrderVerificationCapstone`:
- `B1`: `PricingPolicy` thuần Java với `Clock` và boundary validation.
- `B2`: `ReservationApplicationService` idempotent + cách ly lỗi notification.
- `B3`: Flyway migration + `PostgresReservationRepository` trên PostgreSQL 18 thật.
- `B4`: Kiểm chứng concurrency 2 connection không oversell qua `CyclicBarrier`.
- `B5`: Reset dữ liệu sạch bằng `TRUNCATE ... RESTART IDENTITY CASCADE` bảo đảm tính độc lập thứ tự test.

---

## Exit Criteria

Hoàn thành giai đoạn khi có thể:

- Giải thích vòng đời JUnit 5, dùng đúng `assertAll`, `assertThrows` và so sánh `BigDecimal` theo giá trị số.
- Áp dụng Equivalence Partitioning và Boundary Value Analysis với `@ParameterizedTest` để bắt lỗi off-by-one.
- Phân biệt và tự viết được Dummy, Stub, Spy, Fake; dùng Mockito 5 đúng boundary và không mock value object.
- Nhận ra over-mocking / tautological test và tái cấu trúc về Functional Core / Imperative Shell.
- Loại bỏ flaky test do `Clock`, `UUID`/random, `Thread.sleep` và mutable static state.
- Viết integration test với Flyway + PostgreSQL 18 thật qua Testcontainers (kể cả `ON CONFLICT`, `TIMESTAMPTZ`, `SKIP LOCKED` và concurrency).
- Viết HTTP contract test trên ephemeral loopback port kiểm tra status, problem+json, timeout và tương thích JSON.
- Đánh giá cấu trúc Testing Pyramid và nhận biết giới hạn của line coverage so với mutation/boundary testing.

## Tài liệu chuẩn

- [JUnit 5 User Guide](https://junit.org/junit5/docs/current/user-guide/)
- [AssertJ Core Documentation](https://assertj.github.io/doc/)
- [Mockito Documentation](https://javadoc.io/doc/org.mockito/mockito-core/latest/org/mockito/Mockito.html)
- [Testcontainers for Java — PostgreSQL Module](https://java.testcontainers.org/modules/databases/postgres/)
- [Martin Fowler — Test Double / The Practical Test Pyramid](https://martinfowler.com/articles/practical-test-pyramid.html)
- [PostgreSQL 18 Documentation](https://www.postgresql.org/docs/18/index.html)
