# Giai đoạn 7 — Distributed Systems

Module Maven `phase-07-distributed-systems` chứa bài thực hành cho [11 mục trong giáo trình](../07-distributed-systems.md). Mỗi chủ đề là một package `phase07.dNN_*` với một file `Ex01_*.java` và lớp test JUnit 5 `Ex01_*Test.java` cùng package:

- Các package `d01`–`d10` mỗi package có đúng 5 nhãn `Q1`–`Q5` tương ứng với 5 câu hỏi kiểm tra trong giáo trình (`[DỰ ĐOÁN]`, `[CODE]`, `[DỰ ĐOÁN + CODE]`).
- Capstone `d11_capstone` dùng 5 bước `B1`–`B5` (không chứa nhãn `Q`) kết nối trọn vẹn PostgreSQL + Redis + Apache Kafka.

Đây là nhánh lời giải của người biên soạn. Lời giải được đánh dấu `SOLUTION-BEGIN`/`SOLUTION-END` và `// SOLUTION-VALUE` trong `src/main/java`; nhánh khung cho người học được sinh và kiểm tra bằng `tools/verify-skeleton.ps1`.

## Cân bằng môi trường chạy test

- **Container thật qua Testcontainers** (`phase07.support.DistributedContainers`, tái sử dụng một JVM run):
  - **PostgreSQL `18.0`** (`org.postgresql:postgresql:42.7.13`)
  - **Redis `8.10.1-alpine`** (`io.lettuce:lettuce-core:7.5.2.RELEASE`)
  - **Apache Kafka `3.8.0` KRaft** (`org.apache.kafka:kafka-clients:4.2.1`)
  - Áp dụng cho: `d01_redis_caching`, `d03_kafka_fundamentals`, `d05_idempotency`, `d07_transactional_outbox`, `d10_timeout_retry_ratelimit` (phần Redis Lua Rate Limiter), và `d11_capstone`.
  - Các lớp test container đặt `@Execution(ExecutionMode.SAME_THREAD)` và dùng topic Kafka duy nhất / `flushall()` Redis / `resetPostgres(...)` trước mỗi test để không rò trạng thái.
- **Thuật toán & cơ chế deterministic trong JVM (< 10ms):**
  - Áp dụng cho: `d02_cache_stampede_consistency`, `d04_messaging_delivery_dlq`, `d06_event_driven_contracts`, `d08_saga_orchestration`, `d09_circuit_breaker`, và phần backoff/deadline/bulkhead của `d10_timeout_retry_ratelimit`.
  - Dùng clock/random/gate đồng bộ tiêm vào thay cho `Thread.sleep` để chạy nhanh, không flaky.

## Chuẩn bị

- **JDK 21** theo baseline của repository; đặt `JAVA_HOME` trước khi chạy wrapper.
- **Docker** đang chạy (bắt buộc cho các test Redis / Kafka / PostgreSQL; không mock và không tự skip khi thiếu Docker).
- Version dependency cố định trong `phase-07-distributed-systems/pom.xml`: Lettuce `7.5.2.RELEASE`, `kafka-clients` `4.2.1`, PostgreSQL JDBC `42.7.13`, Testcontainers `2.0.3`.

## Chạy test

Từ thư mục gốc repository:

```powershell
# Toàn bộ module (yêu cầu Docker cho Redis + Kafka KRaft + PostgreSQL)
.\mvnw.cmd -f phase-07-distributed-systems/pom.xml test

# Một topic bất kỳ (ví dụ d07_transactional_outbox)
.\mvnw.cmd -f phase-07-distributed-systems/pom.xml "-Dtest=phase07/d07_transactional_outbox/Ex01_OutboxRelayLabTest" test

# Riêng capstone
.\mvnw.cmd -f phase-07-distributed-systems/pom.xml "-Dtest=phase07/d11_capstone/Ex01_DistributedOrderFlowCapstoneTest" test
```

## Kiểm tra skeleton

```powershell
# Kiểm tra toàn module sau khi strip lời giải
.\tools\verify-skeleton.ps1 -Module phase-07-distributed-systems

# Kiểm tra từng topic (d01..d10 có Q1..Q5)
.\tools\verify-skeleton.ps1 -Module phase-07-distributed-systems -Package d01_redis_caching -ExpectedQuestions 5

# Kiểm tra riêng capstone (dùng B1..B5)
.\tools\verify-skeleton.ps1 -Module phase-07-distributed-systems -Package d11_capstone
```

Gate báo `OK` khi toàn bộ bản khung biên dịch sạch, không còn marker `SOLUTION-`, không có `&lt;`/`&gt;` trong `{@code}`, và mọi test người học đều đỏ đúng lý do (`TODO Qn`, `TODO Bn`, hoặc `thay null`).

## Cấu trúc module

| # | Package | Source / Test | Hạ tầng |
|:-:|---------|---------------|---------|
| 01 | `d01_redis_caching` | `Ex01_RedisCacheAsideLab` | Redis thật (Lettuce) |
| 02 | `d02_cache_stampede_consistency` | `Ex01_StampedeAndStaleRace` | JVM deterministic |
| 03 | `d03_kafka_fundamentals` | `Ex01_KafkaProducerConsumerLab` | Apache Kafka KRaft thật |
| 04 | `d04_messaging_delivery_dlq` | `Ex01_RetryTopicAndDlqRouter` | JVM deterministic |
| 05 | `d05_idempotency` | `Ex01_RedisAndDbIdempotency` | Redis + PostgreSQL thật |
| 06 | `d06_event_driven_contracts` | `Ex01_EventSchemaEvolution` | JVM deterministic |
| 07 | `d07_transactional_outbox` | `Ex01_OutboxRelayLab` | PostgreSQL + Kafka thật |
| 08 | `d08_saga_orchestration` | `Ex01_OrderSagaOrchestrator` | JVM deterministic |
| 09 | `d09_circuit_breaker` | `Ex01_SlidingWindowCircuitBreaker` | JVM deterministic |
| 10 | `d10_timeout_retry_ratelimit` | `Ex01_ResilienceBudgetAndLimiter` | JVM + Redis thật (Lua) |
| 11 | `d11_capstone` | `Ex01_DistributedOrderFlowCapstone` | PostgreSQL + Redis + Kafka |
