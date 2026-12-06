# Giai đoạn 7 — Distributed Systems

## Mục tiêu

Hiểu bản chất của hệ thống phân tán qua các thành phần hạ tầng thực tế: mạng không đáng tin, thời gian không đồng bộ, một thao tác ghi qua DB + Cache + Broker không có transaction bao trùm, và lỗi cục bộ có thể lan thành sập dây chuyền nếu thiếu cô lập tải.

Sau giai đoạn này, bạn phải thiết kế và chứng minh được hành vi nhất quán cuối cùng (eventual consistency), idempotency, transactional outbox, saga compensation, circuit breaker, retry/backoff có jitter và giới hạn tải (bulkhead + rate limiting) trên PostgreSQL, Redis và Kafka thật.

**Đầu ra:** chứng minh được idempotency, retry/backoff, failure handling và giới hạn nhất quán qua một luồng thực tế.

## Điều kiện tiên quyết và môi trường

- Dùng **JDK 21** theo baseline của repository; cấu hình Maven nằm trong [phase-07-distributed-systems/pom.xml](phase-07-distributed-systems/pom.xml).
- Nắm vững giai đoạn 2 (concurrency, memory model, locks) và giai đoạn 4 (PostgreSQL transactions, row locks, SQLSTATE, conditional update).
- Bắt buộc có **Docker** chạy Testcontainers cho các bài hạ tầng thật:
  - **PostgreSQL `18.0`** (driver `org.postgresql:postgresql:42.7.13`)
  - **Redis `8.10.1-alpine`** (client `io.lettuce:lettuce-core:7.5.2.RELEASE`)
  - **Apache Kafka `3.8.0` KRaft** (client `org.apache.kafka:kafka-clients:4.2.1`)
- Tách bạch rõ phần cơ chế thuật toán deterministic (chạy dưới 10ms trong JVM với clock/random tiêm vào) và phần kiểm chứng ngữ nghĩa hạ tầng thật (container dùng một lần, không mock Redis/Kafka/PostgreSQL).

---

## 1. Redis và mô hình Cache-Aside

> Thực hành: [d01_redis_caching](phase-07-distributed-systems/src/main/java/phase07/d01_redis_caching/)

### Kiến thức cần nắm

- **Cache-Aside (Lazy Loading):** ứng dụng đọc Redis trước; khi miss mới đọc DB rồi ghi lại vào Redis kèm TTL (`PX`/`EX`). Cache chỉ là bản sao tối ưu tốc độ đọc, không phải nguồn tin cậy (source of truth).
- **TTL (Time-To-Live):** mọi key cache đều nên có TTL để tự hồi phục nếu sự kiện invalidation bị mất và giải phóng bộ nhớ theo chính sách eviction (`allkeys-lru`, `volatile-lru`).
- **Negative Caching (chống Cache Penetration):** khi client hỏi liên tục các ID không tồn tại trong DB, mỗi miss đều xuyên qua cache xuống DB. Giải pháp là cache sentinel rỗng (ví dụ `"__MISS__"`) với TTL ngắn hơn dữ liệu thật.
- **Explicit Invalidation:** khi dữ liệu gốc thay đổi, xóa key cache (`DEL`) thay vì cố sửa từng phần nếu ghi đồng thời dễ lệch.
- **Distributed Lock an toàn với Token + Lua CAS:** `SET key ownerToken NX PX ttl` tạo lock nguyên tử. Khi nhả lock, không được gọi `DEL` mù (vì nếu GC pause làm lock hết TTL và worker khác đã lấy lock mới, `DEL` mù sẽ xóa nhầm lock của worker mới). Phải dùng Lua script kiểm tra `GET == ARGV[1]` rồi mới `DEL` nguyên tử trên server Redis.

### Câu hỏi kiểm tra

1. Trong Cache-Aside, khi cache miss thì thứ tự thao tác diễn ra ra sao và TTL dùng để làm gì?
2. Cache penetration là gì và negative caching xử lý nó thế nào?
3. Khi DB cập nhật dữ liệu, vì sao thường chọn xóa cache (`DEL`) thay vì cập nhật đồng thời cả hai?
4. Vì sao `DEL lockKey` mù (hoặc `GET` rồi `DEL` tách rời) có thể phá vỡ mutual exclusion khi GC pause hoặc xử lý chậm vượt quá TTL?
5. Đoạn Lua script nhả lock Redis đảm bảo tính chất nguyên tử gì mà hai lệnh Java rời rạc không làm được?

### Bài thực hành

Kết nối Lettuce tới Redis container thật: cài Cache-Aside kèm negative caching với sentinel `"__MISS__"`, explicit invalidation, tái hiện lỗi xóa nhầm lock khi dùng `DEL` mù sau khi hết lease TTL, và cài `acquireLock`/`releaseLock` an toàn bằng `SET NX PX` + Lua CAS.

---

## 2. Cache Stampede và tính nhất quán Cache

> Thực hành: [d02_cache_stampede_consistency](phase-07-distributed-systems/src/main/java/phase07/d02_cache_stampede_consistency/)

### Kiến thức cần nắm

- **Cache Stampede (Thundering Herd):** khi một key nóng hết hạn (hoặc mới khởi động), hàng trăm request đồng thời bị miss và cùng lao xuống DB thực thi cùng một câu query nặng.
- **Single-Flight Request Coalescing:** trên mỗi JVM instance, dùng `ConcurrentHashMap<String, CompletableFuture<V>>` để gom các request miss cùng key vào một lần nạp DB duy nhất; các caller cùng chờ `CompletableFuture` đó và dọn entry khi hoàn tất (kể cả khi lỗi).
- **TTL Jitter:** nếu nạp 10.000 key cùng lúc với cùng TTL `60_000 ms`, chúng sẽ hết hạn đồng loạt sau 60 giây. Cộng thêm jitter ngẫu nhiên (ví dụ `±10%` hoặc `+ [0..jitter]`) giúp phân tán thời điểm miss.
- **Stale-Put Race giữa Reader và Writer:** Reader R1 miss cache -> đọc DB giá cũ `v1` -> bị pause; Writer W cập nhật DB thành `v2` rồi `DEL` cache; R1 tỉnh dậy và `SET` giá cũ `v1` vào cache, khiến cache kẹt dữ liệu cũ cho tới khi hết TTL.
- **Cache Avalanche & Hot Key:** phân biệt cache stampede (1 key nóng miss đồng loạt), cache avalanche (nhiều key hết hạn cùng lúc hoặc Redis sập) và hot key skew (1 shard Redis quá tải).

### Câu hỏi kiểm tra

1. Khi 20 luồng đồng thời miss cùng một key, Single-Flight giảm số lần query DB xuống còn bao nhiêu?
2. Nếu lần nạp DB bên trong Single-Flight ném exception mà không xóa entry khỏi map đang bay, chuyện gì xảy ra với các request kế tiếp?
3. TTL jitter ngăn ngừa hiện tượng gì ở quy mô hàng nghìn key?
4. Trong cuộc đua giữa Reader đọc chậm và Writer xóa cache trước khi Reader `SET` lại, giá trị cuối cùng nằm trong cache là mới hay cũ?
5. Ngoài Single-Flight trong một JVM, hệ thống nhiều instance còn cách nào giảm stampede ở quy mô cụm?

### Bài thực hành

Cài `SingleFlightLoader` bằng `ConcurrentHashMap<String, CompletableFuture<V>>` chứng minh 20 caller đồng thời chỉ kích hoạt đúng 1 lần load DB và không giữ entry lỗi; cài hàm tính TTL jitter; tái hiện xác định race `stale-put` bằng đồng bộ hai bước (không dùng `sleep`).

---

## 3. Kafka Fundamentals — Partition, Ordering và Offset Commit

> Thực hành: [d03_kafka_fundamentals](phase-07-distributed-systems/src/main/java/phase07/d03_kafka_fundamentals/)

### Kiến thức cần nắm

- **Topic & Partition:** topic là danh mục logic; dữ liệu thực tế lưu trong các partition append-only, đánh số offset tăng đơn điệu theo từng partition.
- **Ordering Guarantee:** Kafka **chỉ đảm bảo thứ tự nghiêm ngặt bên trong một partition**, không đảm bảo thứ tự toàn cục giữa các partition khác nhau. Muốn giữ thứ tự theo thực thể (ví dụ `orderId`), phải đặt `orderId` làm record key để cùng key đi vào cùng partition.
- **Producer Durability & Idempotence:** `acks=all` (chờ leader và các replica trong ISR xác nhận) kết hợp `enable.idempotence=true` (gắn `ProducerID` + sequence number) giúp broker loại bỏ bản ghi trùng do producer retry mạng.
- **Consumer Group & Rebalance:** mỗi partition trong topic tại một thời điểm chỉ được gán cho tối đa một consumer trong cùng `group.id`. Tăng số consumer vượt quá số partition sẽ để dư consumer nhàn rỗi.
- **Manual Offset Commit:** với `enable.auto.commit=true`, client commit offset định kỳ ở nền bất kể nghiệp vụ đã xử lý xong batch hay chưa — nếu crash sau auto-commit sẽ **mất message**. Chuẩn an toàn là `enable.auto.commit=false` và chỉ gọi `commitSync()` (hoặc `commitAsync` kèm xử lý lỗi) **sau khi** xử lý nghiệp vụ hoàn tất.

### Câu hỏi kiểm tra

1. Kafka đảm bảo thứ tự message ở phạm vi toàn topic hay từng partition?
2. Làm thế nào để mọi sự kiện của cùng một `orderId` giữ đúng thứ tự nhân quả khi topic có 3 partition?
3. Rủi ro lớn nhất của `enable.auto.commit=true` khi consumer crash giữa batch đang xử lý là gì?
4. `acks=all` và `enable.idempotence=true` bảo vệ được lỗi nào và không thay thế được gì ở consumer?
5. Điều gì xảy ra nếu một consumer group có 4 consumer instance đọc từ một topic chỉ có 3 partition?

### Bài thực hành

Trên Apache Kafka KRaft thật: tạo topic 3 partition bằng `AdminClient`, cấu hình producer `acks=all` + `enable.idempotence=true`, gửi chuỗi sự kiện nhiều `orderId` và xác nhận mọi event cùng key rơi vào cùng một partition theo đúng thứ tự; cấu hình consumer manual commit (`enable.auto.commit=false`) chứng minh lỗi giữa batch không commit offset để consumer kế tiếp replay lại được.

---

## 4. Ngữ nghĩa giao hàng, Retry Topic và Dead-Letter Queue

> Thực hành: [d04_messaging_delivery_dlq](phase-07-distributed-systems/src/main/java/phase07/d04_messaging_delivery_dlq/)

### Kiến thức cần nắm

- **At-most-once vs At-least-once vs Exactly-once:**
  - *At-most-once:* commit trước khi xử lý — không trùng nhưng có thể mất.
  - *At-least-once:* xử lý rồi mới commit — không mất nhưng có thể nhận lặp khi crash/rebalance.
  - *End-to-end Exactly-once:* Kafka Transactions (`read-process-write`) chỉ khép kín trong nội bộ Kafka; khi có DB ngoài hoặc HTTP call, thực tế chuẩn công nghiệp là **At-least-once + Idempotent Consumer**.
- **Poison-Pill Message:** bản tin hỏng schema/JSON hoặc lỗi nghiệp vụ vĩnh viễn khiến consumer crash liên tục. Nếu cứ giữ offset không commit và retry tại chỗ trên main topic, cả partition bị tắc nghẽn (head-of-line blocking).
- **Phân loại lỗi (Retryable vs Non-Retryable):**
  - *Non-Retryable* (deserialization lỗi, thiếu field bắt buộc, vi phạm validation tĩnh): chuyển thẳng sang **Dead-Letter Queue (DLQ)** ngay lần đầu, không đốt lượt retry.
  - *Retryable* (timeout mạng, DB tạm bận): chuyển sang **Retry Topic** kèm header `x-attempt-count` tăng dần; vượt quá `maxAttempts` mới đưa vào **DLQ**.
- **Diagnostic Headers & DLQ Replay:** bản tin vào DLQ phải giữ payload gốc và gắn metadata (`x-original-topic`, `x-exception-type`, `x-attempt-count`, `x-error-message`) để điều tra và replay an toàn sau khi vá lỗi.

### Câu hỏi kiểm tra

1. Vì sao nói end-to-end exactly-once qua HTTP/DB + Broker thực chất được thiết kế bằng at-least-once cộng với idempotent consumer?
2. Nếu một poison-pill message liên tục bị consumer ném exception và không commit offset trên main topic thì hậu quả là gì?
3. Những loại lỗi nào nên đi thẳng vào DLQ mà không qua retry topic?
4. Những header chẩn đoán tối thiểu nào cần gắn kèm khi route một message vào DLQ?
5. Trước khi replay message từ DLQ về main topic, điều kiện tiên quyết nào phải được kiểm tra?

### Bài thực hành

Cài `RetryAndDlqRouter`: phân loại exception retryable vs non-retryable, định tuyến message lỗi vĩnh viễn thẳng sang DLQ ngay từ lần đầu, route lỗi tạm thời qua retry topic tới giới hạn `maxAttempts` rồi sang DLQ với đầy đủ header chẩn đoán, và hỗ trợ replay từ DLQ về main topic.

---

## 5. Idempotency trong hệ thống phân tán

> Thực hành: [d05_idempotency](phase-07-distributed-systems/src/main/java/phase07/d05_idempotency/)

### Kiến thức cần nắm

- **Định nghĩa:** một thao tác là idempotent nếu thực hiện 1 lần hay nhiều lần với cùng đầu vào đều tạo ra **cùng trạng thái nghiệp vụ** (không tạo 2 đơn hàng, không trừ tiền 2 lần khi client retry do timeout mạng).
- **Idempotency-Key & Payload Hash:** client sinh key duy nhất (thường UUID) cho một ý định thao tác. Server lưu `payloadHash` kèm key; nếu nhận lại cùng `Idempotency-Key` nhưng `payloadHash` khác (dùng nhầm key cho nội dung khác), phải từ chối (`409`/`422`) thay vì trả nhầm kết quả cũ!
- **Trạng thái `IN_PROGRESS` (Concurrent Duplicate):** dùng Redis `SET idem:<key> IN_PROGRESS:<hash> NX PX <lockTtl>` để khóa nguyên tử. Nếu request thứ 2 đến khi request đầu chưa xong, trả xung đột tạm thời (`409 Conflict` / `425 Too Early`) chứ không chạy song song. Nếu request đầu gặp lỗi transient khiến chưa hoàn tất, phải giải phóng key `IN_PROGRESS` bằng Lua CAS để client retry được.
- **Lưu trữ bền vững cùng DB Transaction:** Redis có TTL và có thể mất dữ liệu khi eviction/failover. Với thao tác tài chính/đặt hàng, lưu bản ghi idempotency (`idempotency_records(idem_key PRIMARY KEY, payload_hash, response_body)`) trong **cùng transaction PostgreSQL** với bảng nghiệp vụ để bất biến gắn chặt commit/rollback.

### Câu hỏi kiểm tra

1. Khi client gửi request thanh toán và server đã xử lý xong nhưng response bị rớt mạng, retry không có `Idempotency-Key` gây lỗi gì?
2. Nếu hai request có cùng `Idempotency-Key` đến song song cùng thời điểm, server nên xử lý request thứ hai thế nào?
3. Vì sao server phải so sánh `payloadHash` khi nhận request trùng `Idempotency-Key`?
4. Vì sao chỉ dựa vào Redis TTL mà không lưu idempotency record trong DB vẫn có lỗ hổng đối với giao dịch quan trọng?
5. Khi thao tác bên trong lock `IN_PROGRESS` gặp lỗi transient chưa commit, vì sao phải xóa key lock đúng token sở hữu trước khi trả lỗi?

### Bài thực hành

Cài `RedisIdempotencyStore` trên Redis thật (`SET NX PX`, payload mismatch, concurrent `IN_PROGRESS` conflict, Lua CAS release khi lỗi transient, replay kết quả khi `DONE`) và `DbIdempotencyLedger` trên PostgreSQL thật lưu bản ghi idempotency nguyên tử trong cùng transaction nghiệp vụ.

---

## 6. Event-Driven Architecture và Schema Evolution

> Thực hành: [d06_event_driven_contracts](phase-07-distributed-systems/src/main/java/phase07/d06_event_driven_contracts/)

### Kiến thức cần nắm

- **Notification Event vs Event-Carried State Transfer (ECST):**
  - *Notification:* chỉ gửi `{orderId}` -> nhẹ, luôn đọc trạng thái mới nhất nhưng buộc consumer gọi ngược lại producer (temporal coupling).
  - *ECST:* mang theo snapshot trường cần thiết (`totalCents`, `status`, `items`) -> consumer tự chủ không cần gọi HTTP ngược, đổi lại payload lớn hơn và consumer làm việc trên snapshot tại thời điểm phát sinh.
- **Event Envelope chuẩn:** bọc payload trong envelope thống nhất (`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `aggregateId`, `correlationId`, `aggregateVersion`) để phục vụ routing, deduplication, tracing và versioning.
- **Schema Compatibility:**
  - *Backward Compatible:* consumer schema mới đọc được event schema cũ (thêm field tùy chọn có giá trị mặc định).
  - *Breaking Change:* đổi tên field, đổi kiểu dữ liệu, xóa field hoặc thêm field bắt buộc không có default — phải tăng major version/topic mới hoặc dùng chiến lược expand-and-contract.
- **Out-of-Order Event Handling:** do retry hoặc đọc nhiều partition/nguồn, event `v2` có thể đến trước `v1`. Consumer lưu `aggregateVersion` cuối cùng đã xử lý và bỏ qua các event có `version <= lastVersion`.

### Câu hỏi kiểm tra

1. Notification Event và Event-Carried State Transfer khác nhau ở điểm đánh đổi nào?
2. Những trường metadata tối thiểu nào cần có trong một event envelope dùng cho production?
3. Thay đổi schema nào giữ được backward compatibility và thay đổi nào là breaking change?
4. Vì sao consumer cần kiểm tra `aggregateVersion` ngay cả khi Kafka đã có partition key?
5. Nếu bỏ qua kiểm tra `aggregateVersion` khi event đến sai thứ tự, lỗi dữ liệu gì sẽ xảy ra ở read model?

### Bài thực hành

Cài `EventEnvelope` kèm validation bất biến, cài `SchemaCompatibilityChecker` phát hiện nâng cấp tương thích vs breaking change (đổi kiểu/xóa field/thêm field bắt buộc không default), và cài `OutOfOrderEventGuard` chặn event trễ/trùng ghi đè trạng thái mới hơn.

---

## 7. Transactional Outbox Pattern

> Thực hành: [d07_transactional_outbox](phase-07-distributed-systems/src/main/java/phase07/d07_transactional_outbox/)

### Kiến thức cần nắm

- **Vấn đề Dual-Write:** ứng dụng không thể gói `INSERT PostgreSQL` và `KafkaProducer.send` vào một ACID transaction chung. Nếu ghi DB xong mới gửi Kafka rồi broker/mạng lỗi -> DB có đơn hàng nhưng downstream không bao giờ nhận event; nếu gửi Kafka trước khi commit DB rồi DB rollback -> phát sinh **event ma (ghost event)**.
- **Transactional Outbox:** trong **cùng một local PostgreSQL transaction**, ứng dụng vừa ghi bảng nghiệp vụ (`orders`) vừa `INSERT` sự kiện vào bảng `outbox_events(id, aggregate_id, event_type, payload, created_at, published_at)`. Nếu DB rollback, cả hai cùng biến mất; nếu DB commit, chắc chắn có outbox record.
- **Outbox Relay (`FOR UPDATE SKIP LOCKED`):** worker định kỳ (hoặc CDC như Debezium) quét `outbox_events WHERE published_at IS NULL ORDER BY created_at, id LIMIT ? FOR UPDATE SKIP LOCKED`, publish lên Kafka kèm `eventId` header rồi mới cập nhật `published_at = CURRENT_TIMESTAMP`.
- **At-Least-Once tại ranh giới Relay -> Kafka -> Consumer:** nếu relay publish lên Kafka thành công nhưng crash trước khi `UPDATE published_at` kịp commit, lần chạy sau relay sẽ gửi lại event đó. Do vậy phía consumer **bắt buộc phải idempotent** bằng bảng `processed_events(event_id PRIMARY KEY)` trong cùng transaction cập nhật đích.

### Câu hỏi kiểm tra

1. Tại sao mô hình Dual-Write (ghi DB rồi gọi Kafka trực tiếp) không thể đảm bảo nhất quán khi có crash hoặc lỗi mạng?
2. Outbox pattern đảm bảo hai thao tác nào luôn thành công hoặc thất bại cùng nhau?
3. Vì sao polling relay dùng `FOR UPDATE SKIP LOCKED` thay vì `SELECT` thường khi chạy nhiều worker relay?
4. Nếu relay gửi event lên Kafka xong nhưng sập ngay trước câu lệnh cập nhật `published_at`, điều gì xảy ra khi relay khởi động lại?
5. Bảng `processed_events(event_id PRIMARY KEY)` ở phía consumer giải quyết lỗ hổng nào của toàn bộ pipeline Outbox?

### Bài thực hành

Kết hợp PostgreSQL thật và Kafka thật: cài `createOrderWithOutbox` nguyên tử (chứng minh rollback cả hai khi lỗi), cài `relayPendingEvents` dùng `FOR UPDATE SKIP LOCKED` đẩy lên Kafka topic với `eventId` header, và cài `consumeIdempotently` deduplicate qua `processed_events` để tái hiện crash trước khi đánh dấu `published_at` vẫn cho kết quả nghiệp vụ đúng 1 lần.

---

## 8. Saga Pattern — Orchestration và Choreography

> Thực hành: [d08_saga_orchestration](phase-07-distributed-systems/src/main/java/phase07/d08_saga_orchestration/)

### Kiến thức cần nắm

- **Saga vs Two-Phase Commit (2PC):** 2PC khóa tài nguyên xuyên qua nhiều node và dễ bị treo khi coordinator sập, làm giảm tính sẵn sàng. Saga chia giao dịch phân tán thành chuỗi local transaction `T1 -> T2 -> T3`; mỗi bước commit ngay tại service của mình.
- **Compensating Transaction (Giao dịch bù trừ):** nếu `T2` thất bại sau khi `T1` đã commit, Saga không thể "rollback vật lý" `T1` mà phải chạy hành động bù trừ ngữ nghĩa `C1` (ví dụ `ReserveInventory` được bù trừ bằng `ReleaseInventory`) theo thứ tự ngược lại.
- **Orchestration vs Choreography:**
  - *Choreography:* các service tự lắng nghe event và phản ứng — ít điểm tập trung nhưng luồng nhiều bước khó theo dõi và dễ rối vòng lặp.
  - *Orchestration:* một `SagaOrchestrator` giữ state machine trung tâm (`PENDING -> INVENTORY_RESERVED -> PAYMENT_CHARGED -> CONFIRMED`, hoặc `COMPENSATING -> CANCELLED`), dễ quan sát, kiểm soát timeout và thứ tự bù trừ.
- **Yêu cầu sống còn với Compensation:** bước bù trừ **không được bỏ cuộc giữa chừng** và **phải idempotent** (vì có thể bị retry nhiều lần do lỗi mạng). Nếu vượt quá số lần retry bù trừ cho phép, Saga phải vào trạng thái `COMPENSATION_FAILED_MANUAL_REVIEW` để vận hành can thiệp, không âm thầm coi như đã hủy sạch.

### Câu hỏi kiểm tra

1. Vì sao hệ thống microservices thường chọn Saga thay cho Two-Phase Commit (2PC) xuyên service?
2. Saga Orchestration khác Saga Choreography ở cách điều phối và khả năng quan sát luồng thế nào?
3. Khi bước `ChargePayment` thất bại sau khi `ReserveInventory` đã commit, Orchestrator phải làm gì?
4. Vì sao mọi compensating action (như `ReleaseInventory`) bắt buộc phải thiết kế idempotent?
5. Khi compensating action thất bại liên tiếp vượt ngưỡng retry cho phép, hệ thống nên chuyển Saga sang trạng thái nào?

### Bài thực hành

Cài `OrderSagaOrchestrator` điều phối `ReserveInventory -> ChargePayment -> ConfirmOrder`, tự động bù trừ theo thứ tự ngược khi thanh toán lỗi, retry có giới hạn hành động bù trừ idempotent (chứng minh gọi bù trừ lặp lại cùng `sagaId` không hoàn kho hai lần), và chuyển sang `COMPENSATION_FAILED_MANUAL_REVIEW` khi bù trừ cạn lượt thử.

---

## 9. Circuit Breaker và cô lập lỗi

> Thực hành: [d09_circuit_breaker](phase-07-distributed-systems/src/main/java/phase07/d09_circuit_breaker/)

### Kiến thức cần nắm

- **Mục tiêu Circuit Breaker:** khác với Retry (cố gọi lại khi lỗi tạm thời), Circuit Breaker giúp **fail-fast** khi downstream đang sập hoặc quá chậm — tránh kẹt thread pool ở caller và cho downstream thời gian hồi phục.
- **Ba trạng thái cơ bản:**
  - `CLOSED`: cho mọi request đi qua và ghi nhận kết quả vào cửa sổ trượt (count-based hoặc time-based sliding window). Khi đạt tối thiểu `minimumCalls` và tỷ lệ lỗi hoặc slow-call đạt ngưỡng `failureRateThresholdPct`, chuyển sang `OPEN`.
  - `OPEN`: chặn ngay mọi request (ném `CircuitOpenException`) mà không gọi xuống downstream cho đến khi hết `openWaitMillis`.
  - `HALF_OPEN`: sau `openWaitMillis`, mở hé cho `permittedHalfOpenCalls` request thăm dò. Nếu đều thành công -> đóng lại `CLOSED`; nếu có lỗi -> quay ngay về `OPEN`.
- **Phân loại Exception cực kỳ quan trọng:** tuyệt đối **không** tính lỗi hợp lệ phía client (ví dụ 400 Bad Request, 404 Not Found, `BusinessValidationException`) vào lỗi hạ tầng của circuit breaker. Nếu không, một client gửi dữ liệu sai hàng loạt sẽ làm sập mạch cho toàn bộ người dùng khác!
- **Slow-Call Detection:** một downstream không ném lỗi nhưng treo 10 giây mỗi request còn nguy hiểm hơn cả lỗi 500 vì nó giữ chặt thread pool.

### Câu hỏi kiểm tra

1. Circuit Breaker giải quyết vấn đề gì mà Retry không giải quyết được (thậm chí làm nặng thêm)?
2. Khi hết thời gian chờ `openWaitMillis`, trạng thái `OPEN` chuyển sang trạng thái nào và trạng thái đó hoạt động ra sao?
3. Tại sao `minimumCalls` lại cần thiết trước khi tính tỷ lệ phần trăm lỗi để mở mạch?
4. Vì sao lỗi nghiệp vụ 4xx (`BusinessValidationException`) phải được cấu hình là `IGNORED` thay vì tính là failure?
5. Ngoài exception 5xx/timeout, vì sao cần theo dõi cả slow-call threshold?

### Bài thực hành

Cài `SlidingWindowCircuitBreaker` dùng clock tiêm vào (deterministic): cửa sổ trượt theo số lượng call, hỗ trợ `minimumCalls`, `failureRateThresholdPct`, `slowCallThresholdMillis`, phân biệt `BusinessValidationException` (bỏ qua) vs lỗi hạ tầng, và luân chuyển trạng thái `CLOSED -> OPEN -> HALF_OPEN -> CLOSED/OPEN`.

---

## 10. Timeout, Retry/Backoff/Jitter, Bulkhead và Rate Limiting

> Thực hành: [d10_timeout_retry_ratelimit](phase-07-distributed-systems/src/main/java/phase07/d10_timeout_retry_ratelimit/)

### Kiến thức cần nắm

- **Timeout & Deadline Propagation:** mọi I/O call (DB, Redis, HTTP, Kafka) đều phải có connect timeout và read/request timeout hữu hạn. Trong chuỗi gọi nhiều hop `A -> B -> C`, truyền `deadline` / `remainingBudgetMs` giảm dần; nếu ngân sách thời gian đã `<= 0`, hủy ngay trước khi gọi hop tiếp theo để không làm việc vô ích cho request đã hết hạn ở client.
- **Retry với Exponential Backoff + Full Jitter & Retry Budget:**
  - *Exponential Backoff + Full Jitter:* `delay = random(0, min(maxDelay, baseDelay * 2^(attempt-1)))`. Jitter phân tán các lần retry trên trục thời gian, tránh hiệu ứng đồng bộ đánh sập dịch vụ vừa hồi phục.
  - *Retry Budget:* giới hạn tổng tỷ lệ retry (ví dụ tối đa 20% trên tổng request) để tránh retry storm nhân đôi tải khi downstream sập diện rộng. Chỉ retry thao tác idempotent hoặc lỗi transient rõ ràng.
- **Bulkhead (Vách ngăn tải):** giới hạn số lượng request đồng thời vào từng dependency bằng `Semaphore` (hoặc thread pool riêng) để một downstream chậm không làm cạn toàn bộ thread phục vụ các endpoint khỏe mạnh khác.
- **Distributed Rate Limiting trên Redis:** dùng Lua script nguyên tử (`INCR` + `PEXPIRE` lần đầu, hoặc Token Bucket) để giới hạn tải ở quy mô nhiều instance ứng dụng. Không bao giờ tách `INCR` và `PEXPIRE` thành 2 lệnh mạng rời rạc vì nếu crash ở giữa sẽ để lại key không có TTL, khóa người dùng vĩnh viễn.

### Câu hỏi kiểm tra

1. Nếu nhiều client cùng retry theo công thức exponential backoff thuần túy không có jitter thì điều gì xảy ra?
2. Deadline propagation trong chuỗi nhiều service mang lại lợi ích gì khi hop trước đã gần hết thời gian?
3. Retry storm là gì và Retry Budget ngăn nó như thế nào?
4. Bulkhead (ví dụ qua `Semaphore`) bảo vệ toàn bộ ứng dụng ra sao khi chỉ một dịch vụ phụ thuộc bị chậm?
5. Tại sao Rate Limiter trên Redis phải gộp `INCR` và `PEXPIRE` vào một Lua script thay vì gọi hai lệnh tuần tự?

### Bài thực hành

Cài `computeFullJitterBackoffMs`, `DeadlineContext` cắt call khi hết budget, `RetryExecutor` kèm `RetryBudget` và `Bulkhead` (`Semaphore`), và cài `RedisRateLimiter` chạy Lua script nguyên tử trực tiếp trên Redis container thật.

---

## 11. Capstone — Luồng đặt hàng phân tán End-to-End (PostgreSQL + Redis + Kafka)

> Thực hành: [d11_capstone](phase-07-distributed-systems/src/main/java/phase07/d11_capstone/)

### Kiến thức cần nắm

- Kết hợp toàn bộ các cơ chế đã học thành một luồng đặt hàng phân tán thực tế chạy xuyên qua **Redis + PostgreSQL + Apache Kafka**:
  1. **Edge Protection:** Redis Rate Limiter (Lua script) + Redis Idempotency guard (`SET NX PX` + `payloadHash`).
  2. **Local ACID Boundary:** PostgreSQL trừ kho có điều kiện (`stock >= qty`), tạo `orders` + `order_items`, và ghi `outbox_events` trong cùng một transaction.
  3. **Reliable Async Propagation:** Outbox Relay đọc `FOR UPDATE SKIP LOCKED`, publish `OrderConfirmed` lên Kafka (`acks=all`, `enable.idempotence=true`, key = `orderId`, header = `eventId`) rồi đánh dấu `published_at`.
  4. **Idempotent Read-Model Projection:** Kafka Consumer (`enable.auto.commit=false`) deduplicate nguyên tử bằng bảng `processed_events` trong PostgreSQL, cập nhật read-cache projection trên Redis rồi mới `commitSync()`.
  5. **End-to-End Invariant:** khi client retry cùng `Idempotency-Key`, hoặc relay crash trước khi đánh dấu `published_at` gây gửi lặp lên Kafka, tồn kho vẫn chỉ giảm đúng 1 lần và trạng thái đơn nhất quán.

### Câu hỏi kiểm tra

1. Tại sao ở bước tiếp nhận request cần cả Redis Rate Limiter lẫn Idempotency guard trước khi chạm vào PostgreSQL?
2. Những bảng nào bắt buộc phải nằm chung trong một local transaction PostgreSQL để loại bỏ dual-write?
3. Nếu Outbox Relay crash sau khi Kafka broker đã nhận `OrderConfirmed` nhưng trước khi `UPDATE outbox_events SET published_at = ...` commit thì bước nào ngăn việc xử lý lặp ở downstream?
4. Trong consumer projection cập nhật Redis, vì sao phải kiểm tra `processed_events` và ghi Redis trước khi `commitSync()` offset?
5. Làm thế nào chứng minh qua test tích hợp rằng hai lần giao hàng Kafka giống hệt nhau và hai lần client retry cùng `Idempotency-Key` vẫn bảo toàn chính xác tồn kho?

### Bài thực hành

Hoàn thành `Ex01_DistributedOrderFlowCapstone` trên **PostgreSQL 18 + Redis 8.10 + Apache Kafka 3.8 KRaft** thật theo 5 bước `B1`–`B5`: vượt rate limit bị từ chối; retry cùng `Idempotency-Key` trả kết quả đã lưu mà không trừ kho lần 2; thiếu kho rollback cả `orders` lẫn `outbox_events`; replay lặp lại bản tin Kafka sau khi relay chưa kịp mark `published_at` vẫn chỉ cập nhật projection và ghi `processed_events` đúng 1 lần.

---

## Exit Criteria

Hoàn thành giai đoạn khi có thể:

- Giải thích và triển khai Cache-Aside với TTL, negative caching, explicit invalidation, Single-Flight và phân tích race `stale-put`.
- Giải thích cơ chế lock phân tán Redis (`SET NX PX` + Lua CAS) và lý do không thể dùng `DEL` mù.
- Cấu hình Kafka producer bền vững (`acks=all`, `enable.idempotence=true`, partition key) và consumer manual offset commit để tránh mất dữ liệu.
- Phân loại poison-pill vs lỗi tạm thời, định tuyến sang Retry Topic / DLQ kèm diagnostic headers.
- Thiết kế Idempotency End-to-End bằng Redis `IN_PROGRESS` lock + `payloadHash` + bảng idempotency trong DB transaction.
- Phân biệt Notification vs ECST, kiểm tra backward compatibility cho event schema và chặn out-of-order event bằng `aggregateVersion`.
- Triển khai Transactional Outbox (`FOR UPDATE SKIP LOCKED`) + Idempotent Consumer (`processed_events`), loại bỏ lỗi dual-write.
- Thiết kế Saga Orchestrator với compensating transactions idempotent và trạng thái xử lý thủ công khi bù trừ thất bại.
- Cài Circuit Breaker cửa sổ trượt phân biệt lỗi nghiệp vụ 4xx và lỗi hạ tầng 5xx/slow-call.
- Kết hợp Deadline propagation, Full-Jitter exponential backoff, Retry Budget, Bulkhead và Redis Lua Rate Limiter trong một luồng thực tế có test kiểm chứng trên container thật.

## Tài liệu chuẩn

- [Redis Documentation — Commands & Lua Scripting](https://redis.io/docs/latest/develop/)
- [Lettuce Reference Guide (7.x)](https://lettuce.io/core/release/reference/)
- [Apache Kafka Documentation](https://kafka.apache.org/documentation/)
- [Microservices.io — Transactional Outbox Pattern](https://microservices.io/patterns/data/transactional-outbox.html)
- [Microservices.io — Saga Pattern](https://microservices.io/patterns/data/saga.html)
- [AWS Architecture Blog — Exponential Backoff And Jitter](https://aws.amazon.com/blogs/architecture/exponential-backoff-and-jitter/)
- [PostgreSQL 18 Documentation — Explicit Locking & `SKIP LOCKED`](https://www.postgresql.org/docs/18/sql-select.html#SQL-FOR-UPDATE-SHARE)
