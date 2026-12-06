# Giai đoạn 8 — Production & DevOps Fundamentals

## Mục tiêu

Ứng viên chuyển từ trạng thái "chạy được trên máy cá nhân" sang vận hành dịch vụ Java ổn định trong môi trường production:

- Đóng gói và build lặp lại được từ sạch, kiểm soát xung đột dependency.
- Bảo vệ lịch sử Git, không để lộ secrets và tuân thủ quy ước phát hành.
- Hiểu cách JVM sống bên trong tiến trình Linux và container cgroup (tín hiệu dừng, file descriptor, ngân sách RAM).
- Viết Dockerfile multi-stage an toàn, Docker Compose có healthcheck thực chất, và pipeline CI/CD có gate rõ ràng.
- Gắn structured logging (`MDC`), redaction, metrics (`Micrometer`) ít cardinality, distributed trace context (`traceparent`), health probes và graceful shutdown.

**Đầu ra:** build và chạy ứng dụng lặp lại được, có log/metric/trace tối thiểu và quy trình CI.

## Điều kiện tiên quyết và môi trường

- Dùng JDK 21 theo baseline của project; ghi rõ version trong build config (`maven.compiler.release = 21`) và dùng Maven Wrapper (`mvnw`) để mọi máy dùng cùng version Maven.
- Đã hoàn thành nền tảng Java Core, Concurrency và Database/HTTP cơ bản để hiểu thread pool, blocking I/O và lifecycle của kết nối DB.
- Mọi thao tác trong lab `phase-08-production-devops` chạy thuần JVM (SLF4J/Logback, Micrometer, `HttpServer`, XML DOM parser) trong vài giây, không cần cài Docker daemon khi chạy unit tests, nhưng kiến thức áp dụng trực tiếp cho Docker/Kubernetes thật.
- Tuyệt đối không hardcode token, mật khẩu hay private key vào mã nguồn, Dockerfile hoặc log; đọc cấu hình nhạy cảm từ environment và fail-fast khi khởi động nếu thiếu.

---

## 1. Maven / Gradle và tính lặp lại của bản build

> Thực hành: [d01_build_reproducibility](phase-08-production-devops/src/main/java/phase08/d01_build_reproducibility/)

### Kiến thức cần nắm

- Phân biệt các pha chính của Maven default lifecycle: `validate -> compile -> test -> package -> verify -> install -> deploy`; hiểu `mvn verify` chạy cả unit test lẫn verification/integration checks, còn `mvn test` chỉ dừng ở unit test.
- `dependencyManagement` khai báo phiên bản chuẩn dùng chung cho các module con mà **không** tự thêm dependency vào classpath; module con vẫn phải khai báo trong `dependencies` (có thể bỏ qua `<version>` để kế thừa).
- Khi xuất hiện xung đột phiên bản bắc cầu (transitive dependency conflict), Maven áp dụng quy tắc **nearest definition wins** (độ sâu ngắn nhất tính từ root POM; nếu cùng độ sâu thì chọn nhánh khai báo trước trong `pom.xml`).
- Bản build lặp lại được (reproducible build) yêu cầu: pin phiên bản JDK (`maven.compiler.release`), pin version plugin và dependency (cấm `LATEST`, `RELEASE`, version range mở hoặc `SNAPSHOT` khi release), không dùng `system` scope trỏ file cục bộ, và chạy qua Maven Wrapper (`mvnw`) / Gradle Wrapper (`gradlew`).
- Bật `project.build.outputTimestamp` khi đóng gói để timestamp trong JAR ổn định giữa hai lần build cùng commit.

### Câu hỏi kiểm tra

1. Thứ tự các pha chính trong `default` lifecycle của Maven khi chạy `mvn verify` là gì?
2. Trong cây phụ thuộc có hai đường dẫn tới cùng một thư viện ở độ sâu khác nhau, Maven chọn phiên bản nào theo quy tắc mặc định?
3. `dependencyManagement` khác `dependencies` ở điểm nào trong multi-module Maven POM?
4. Những dấu hiệu nào trong `pom.xml` phá vỡ tính lặp lại (reproducibility) của bản build?
5. Vì sao build lại cùng một commit sau 6 tháng có thể ra artifact khác hành vi nếu không dùng Wrapper và không pin version?

### Bài thực hành

Dự đoán thứ tự pha lifecycle, kết quả phân giải xung đột transitive version trong `pom.xml`, và cài đặt `PomReproducibilityAuditor` phân tích XML `pom.xml` (vô hiệu hóa XXE) để phát hiện version không pin (`LATEST`/`RELEASE`/range), `<scope>system</scope>` và thiếu `maven.compiler.release`.

---

## 2. Git hygiene, chiến lược nhánh và bảo vệ secret

> Thực hành: [d02_git_hygiene_release](phase-08-production-devops/src/main/java/phase08/d02_git_hygiene_release/)

### Kiến thức cần nắm

- `git rebase` tạo lại các commit mới với SHA hoàn toàn khác để giữ lịch sử tuyến tính; tuyệt đối **không** rebase nhánh public/chia sẻ (`main`, `release/*`) vì đồng đội sẽ bị lệch lịch sử và xung đột khi pull.
- Phân biệt fast-forward merge (`--ff-only`), merge commit (`--no-ff` giữ ranh giới feature branch) và squash merge (gộp một PR thành 1 commit gọn trên `main`).
- Semantic Versioning `MAJOR.MINOR.PATCH`: `MAJOR` khi breaking change (xóa field, đổi contract); `MINOR` khi thêm tính năng tương thích ngược (thêm trường JSON tùy chọn, thêm endpoint mới); `PATCH` khi sửa bug tương thích ngược.
- Bảo vệ secret bằng `.gitignore` (`.env`, `*.pem`, credentials cục bộ) và pre-commit/CI secret scanner chặn commit chứa private key, API key hoặc password ngay từ staged diff.
- Nếu secret đã lỡ push lên remote, xóa ở commit mới là **không đủ** vì lịch sử Git vẫn lưu blob cũ; phải **revoke/rotate secret ngay lập tức** trước khi dọn lịch sử (`git filter-repo`).

### Câu hỏi kiểm tra

1. Khi chạy `git rebase main` trên nhánh feature có 2 commit, có bao nhiêu commit SHA mới được tạo lại và vì sao không được rebase nhánh công khai?
2. Theo Semantic Versioning, thêm một trường JSON tùy chọn mới vào response API mà không phá client cũ thuộc loại tăng version nào?
3. So sánh fast-forward merge, merge commit (`--no-ff`) và squash merge khi tích hợp PR vào `main`.
4. Pre-commit scanner cần bắt những dấu hiệu nào trong staged git diff để ngăn rò rỉ thông tin nhạy cảm?
5. Nếu một API key đã lỡ commit và push lên repository dùng chung, chỉ tạo commit mới xóa nó có đủ an toàn không?

### Bài thực hành

Dự đoán tác động của `git rebase` lên commit SHA, phân loại SemVer bump, và cài đặt `StagedDiffSecretScanner` quét unified diff tìm file `.env`, PEM private key, AWS access key và chuỗi JDBC chứa password hardcoded.

---

## 3. Linux process, tín hiệu dừng và ngân sách bộ nhớ JVM trong container

> Thực hành: [d03_linux_jvm_runtime](phase-08-production-devops/src/main/java/phase08/d03_linux_jvm_runtime/)

### Kiến thức cần nắm

- Trong Linux/container, tiến trình nhận `SIGTERM` (signal `15`) để dọn dẹp tài nguyên và thoát có trật tự (mã thoát mặc định khi chết bởi signal là `128 + signal` -> `143`), trong khi `SIGKILL` (`kill -9`, signal `9` -> exit `137`) chấm dứt tiến trình ngay lập tức không thể bắt hay chạy shutdown hook.
- Container vượt quá giới hạn RAM (`cgroup memory.max`) bị Linux kernel OOMKiller giết bằng `SIGKILL` -> mã thoát `137` (`OOMKilled`).
- **Tổng RAM của JVM không chỉ là Heap (`-Xmx`)**: còn có Metaspace, Thread Stacks (`số thread * -Xss`, mặc định ~1 MiB/thread), Code Cache, Direct Buffers (`-XX:MaxDirectMemorySize`), GC native overhead và hệ điều hành. Đặt `-Xmx` bằng đúng `memory.max` chắc chắn dẫn đến `OOMKilled`.
- Mỗi socket mạng, file log, JAR hay pipe đều tiêu tốn một **file descriptor (FD)**. Khi `ulimit -n` quá thấp hoặc rò rỉ socket ở trạng thái `CLOSE_WAIT`, dịch vụ gặp lỗi `Too many open files` và ngừng nhận kết nối mới dù CPU/RAM còn dư.
- Trên JVM hiện đại trong container, dùng `-XX:MaxRAMPercentage` (ví dụ `70.0–75.0` cho container >= 1 GiB) hoặc tính rõ ngân sách Non-Heap trước khi chốt phần trăm Heap.

### Câu hỏi kiểm tra

1. Khi container nhận `SIGTERM` (15) hoặc bị `SIGKILL` (9 / OOMKiller) kết thúc, mã exit code tương ứng là bao nhiêu?
2. Đặt `-Xmx512m` cho container có `memory.max = 512 MiB` có an toàn khỏi OOMKilled (`137`) không?
3. Giới hạn `ulimit -n` thấp hoặc rò rỉ kết nối `CLOSE_WAIT` gây ra lỗi gì cho dịch vụ backend?
4. Làm sao tính ngân sách Heap an toàn và `-XX:MaxRAMPercentage` dựa trên `containerLimitMiB`, số thread, Metaspace và Direct Memory?
5. `SIGTERM` khác `SIGKILL` thế nào đối với connection pool, in-flight request và file dữ liệu đang ghi?

### Bài thực hành

Dự đoán exit code tín hiệu Linux và rủi ro đặt `-Xmx` bằng giới hạn container; cài đặt `ContainerJvmSizingCalculator` tính toán dung lượng Heap an toàn, tổng Non-Heap reserve và `-XX:MaxRAMPercentage` làm tròn xuống an toàn.

---

## 4. Dockerfile an toàn và tối ưu layer cache

> Thực hành: [d04_dockerfile_security](phase-08-production-devops/src/main/java/phase08/d04_dockerfile_security/)

### Kiến thức cần nắm

- **Multi-stage build**: dùng image JDK đầy đủ (`eclipse-temurin:21-jdk`) ở stage `builder` để biên dịch và kiểm thử, sau đó chỉ sao chép file JAR/layers sang image runtime gọn nhẹ (`eclipse-temurin:21-jre` hoặc distroless) để giảm kích thước image và loại bỏ compiler/shell thừa khỏi production.
- **Thứ tự layer cache**: luôn `COPY pom.xml .` (và `.mvn/`, `mvnw`) rồi tải dependencies trước khi `COPY src/ src/`. Nếu copy `src/` trước, chỉ cần sửa một dòng code Java là toàn bộ layer tải dependency bị mất cache.
- **Exec form vs Shell form**: dùng `ENTRYPOINT ["java", "-jar", "app.jar"]` (exec form) để tiến trình `java` giữ `PID 1` và nhận trực tiếp `SIGTERM` từ Docker/Kubernetes. Shell form (`ENTRYPOINT java -jar app.jar`) chạy `/bin/sh -c ...` làm `PID 1`, thường nuốt mất `SIGTERM` khiến pod treo hết grace period rồi bị `SIGKILL`.
- Luôn tạo và chuyển sang **non-root user** (`USER appuser` / `USER 1001`) ở stage cuối; không dùng tag `:latest` trôi nổi, không tải URL từ xa bằng `ADD https://...`, và tuyệt đối không đặt secrets trong `ARG` hoặc `ENV` vì chúng lưu vĩnh viễn trong `docker history` và image metadata.

### Câu hỏi kiểm tra

1. Khi dùng shell form `ENTRYPOINT java -jar app.jar`, tiến trình `java` có giữ `PID 1` và chắc chắn nhận được `SIGTERM` trực tiếp không?
2. Đặt `COPY src/ src/` trước bước tải dependency Maven ảnh hưởng thế nào tới tốc độ build khi chỉ sửa code Java?
3. Multi-stage build mang lại lợi ích gì về kích thước image và bề mặt tấn công (attack surface)?
4. Những lỗi phổ biến nào trong `Dockerfile` cần bị chặn tự động trước khi đẩy image lên registry?
5. Vì sao chạy JVM bằng `USER root` trong container vẫn nguy hiểm dù đã cô lập container?

### Bài thực hành

Dự đoán hành vi `PID 1` với shell form và mất cache layer; cài đặt `DockerfileLinter` kiểm tra `:latest`/thiếu tag, thiếu `USER` non-root, shell-form `ENTRYPOINT`/`CMD`, `ADD` URL từ xa và secret nằm trong `ARG`/`ENV`.

---

## 5. Docker Compose cho môi trường cục bộ đáng tin cậy

> Thực hành: [d05_docker_compose_local](phase-08-production-devops/src/main/java/phase08/d05_docker_compose_local/)

### Kiến thức cần nắm

- `depends_on: [postgres]` ở dạng ngắn **chỉ đợi container được start**, không đợi tiến trình PostgreSQL khởi tạo xong DB hay mở cổng 5432. Phải khai báo `healthcheck` (ví dụ `pg_isready -U app`) kèm `condition: service_healthy`.
- Trong mạng bridge của Compose, mỗi container có loopback riêng: `localhost` bên trong container `app` trỏ vào **chính container `app`**, không phải container `postgres`. Application phải kết nối qua **service DNS name** (`jdbc:postgresql://postgres:5432/orders`).
- Phân biệt named volume (`pgdata:/var/lib/postgresql/data`, giữ dữ liệu qua `docker compose down` và chỉ xóa khi `down -v`) với container writable layer (mất sạch khi xóa container).
- Port DB/Redis nội bộ nếu publish ra host chỉ nên bind `127.0.0.1:5432:5432` thay vì `5432:5432` (mặc định mở trên `0.0.0.0`), tránh lộ port ra mạng LAN không cần thiết.

### Câu hỏi kiểm tra

1. `depends_on` dạng ngắn có chờ PostgreSQL chạy xong `initdb` và sẵn sàng nhận JDBC connection không?
2. Từ trong container `app`, chuỗi kết nối `jdbc:postgresql://localhost:5432/orders` có chạm tới được container `postgres` chạy cùng Compose network không?
3. Named volume khác container writable layer thế nào khi chạy `docker compose down`?
4. Cấu hình Docker Compose cần kiểm tra những lỗi nào trước khi đưa vào dùng chung cho cả nhóm?
5. Vì sao Docker Compose phù hợp cho dev/integration test cục bộ nhưng không thay thế orchestrator production?

### Bài thực hành

Dự đoán lỗi `depends_on` và bẫy `localhost` giữa các container; cài đặt `ComposeConfigValidator` phát hiện DB URL trỏ `localhost`, `depends_on` thiếu `service_healthy`, port nội bộ mở ra `0.0.0.0` và stateful service thiếu volume.

---

## 6. CI/CD Pipeline Gates và quy trình promote artifact

> Thực hành: [d06_cicd_pipeline_gates](phase-08-production-devops/src/main/java/phase08/d06_cicd_pipeline_gates/)

### Kiến thức cần nắm

- **Build once, promote immutable artifact**: biên dịch, đóng gói và tạo image **một lần duy nhất**, định danh bằng **SHA-256 digest** (`image@sha256:...`), chạy kiểm thử trên đúng artifact đó ở staging rồi promote chính digest đó lên production (chỉ thay đổi config/env bên ngoài). Rebuild lại ở bước prod có thể kéo dependency mới hoặc tạo ra binary khác chưa từng được test.
- Sắp xếp stage theo nguyên tắc **fail-fast** (nhanh và rẻ chạy trước): `lint / compile -> unit test -> integration test -> vulnerability/image scan -> deploy staging -> smoke check -> promote production`.
- Gặp **flaky test** (đôi lúc pass/fail không đổi code) thì cấu hình `retry: 3` chỉ che giấu race condition hoặc phụ thuộc thời gian; đúng chuẩn là cách ly (quarantine) để sửa dứt điểm nguyên nhân gốc.
- Script deploy phải **idempotent** và mọi gate production phải kiểm tra: khớp digest từ staging, đủ test gates, không vượt ngưỡng lỗ hổng bảo mật (`CRITICAL == 0`), và có chiến lược rollback rõ ràng.

### Câu hỏi kiểm tra

1. Rebuild lại artifact riêng cho môi trường production sau khi đã test xong ở staging gây ra rủi ro gì?
2. Bật `retry: 3` để làm xanh CI khi có flaky test mà không sửa nguyên nhân gốc dẫn đến hậu quả gì?
3. Trình tự các stage trong pipeline CI/CD nên sắp xếp theo nguyên tắc nào để phản hồi nhanh và an toàn?
4. `DeploymentGateEvaluator` cần kiểm tra những điều kiện bắt buộc nào trước khi cho phép promote lên production?
5. Vì sao bước deploy phải idempotent và cần chuẩn bị sẵn kế hoạch rollback/roll-forward?

### Bài thực hành

Dự đoán rủi ro rebuild per-env và flaky retry; cài đặt `DeploymentGateEvaluator` kiểm tra đối chiếu SHA-256 digest, kết quả test/migration gate, ngưỡng CVE `CRITICAL`/`HIGH` và trạng thái smoke check trước khi duyệt deploy.

---

## 7. Structured Logging, SLF4J MDC và Redaction

> Thực hành: [d07_structured_logging_mdc](phase-08-production-devops/src/main/java/phase08/d07_structured_logging_mdc/)

### Kiến thức cần nắm

- Luôn dùng parameterized logging (`log.info("orderId={} status={}", orderId, status)`) thay vì nối chuỗi (`"orderId=" + orderId`) để tránh cấp phát chuỗi và gọi `toString()` vô ích khi log level đang tắt.
- `org.slf4j.MDC` (Mapped Diagnostic Context) gắn ngữ cảnh (`traceId`, `spanId`, `userId`) vào `ThreadLocal` của thread hiện tại. Vì server dùng **thread pool**, mọi `MDC.put(...)` **bắt buộc phải dọn dẹp trong `try / finally`** (`MDC.remove(...)` hoặc khôi phục snapshot cũ), nếu không request sau dùng lại thread đó sẽ ghi nhầm `traceId` của request trước.
- Khi đẩy tác vụ sang worker thread / `ExecutorService`, `ThreadLocal` của `MDC` không tự truyền sang thread mới; phải chụp `MDC.getCopyOfContextMap()` trước khi submit và khôi phục trong `finally` ở thread con.
- **Bảo mật log**: lọc bỏ ký tự xuống dòng `\r`, `\n` từ đầu vào người dùng để chống **CRLF log injection** (giả mạo dòng log mới), và **redact** các header/trường nhạy cảm (`Authorization`, `Cookie`, `X-Api-Key`, password, token) thành `[REDACTED]`.

### Câu hỏi kiểm tra

1. Nếu đặt `MDC.put("traceId", ...)` trong filter/handler nhưng quên xóa trong `finally`, lỗi gì xảy ra trên thread pool server?
2. Vì sao `log.debug("Payload: " + obj)` tốn tài nguyên hơn `log.debug("Payload: {}", obj)` khi mức log thực tế là `INFO`?
3. Structured logging (JSON hoặc key-value đồng nhất) giúp ích gì so với log văn xuôi nhiều dòng khi điều tra sự cố?
4. Cần truyền `MDC` sang worker thread và làm sạch CRLF / redact header nhạy cảm bằng SLF4J/Logback như thế nào?
5. Những dữ liệu nào không bao giờ được phép xuất hiện ở dạng thô trong log ứng dụng?

### Bài thực hành

Sử dụng **SLF4J + Logback `ListAppender<ILoggingEvent>` + `org.slf4j.MDC` thật**: dự đoán rò rỉ `MDC` và chi phí nối chuỗi; cài đặt `RequestLoggingContext` (bảo toàn/khôi phục `MDC` qua `finally` và truyền sang worker thread) cùng `LogSanitizer` chặn CRLF injection và redact header nhạy cảm.

---

## 8. Metrics với Micrometer và kiểm soát Cardinality

> Thực hành: [d08_metrics_micrometer](phase-08-production-devops/src/main/java/phase08/d08_metrics_micrometer/)

### Kiến thức cần nắm

- Phân biệt 3 kiểu đo cốt lõi trong Micrometer:
  - **Counter**: bộ đếm đơn điệu chỉ tăng (`http.server.outcomes`, số lỗi); backend tính `rate()` theo thời gian thay vì tự tính tốc độ trong app.
  - **Gauge**: giá trị tức thời có thể tăng/giảm (số request đang chạy `active_requests`, queue size). Micrometer giữ **WeakReference** tới đối tượng mục tiêu: nếu trỏ vào biến cục bộ bị Garbage Collector thu hồi, `gauge.value()` sẽ thành `Double.NaN`; luôn gắn vào đối tượng sống lâu như `AtomicInteger` giữ làm field.
  - **Timer**: đo số lần + tổng thời gian + max + bucket histogram (tính `p95`, `p99` ở backend Prometheus/Grafana).
- **Bẫy High Cardinality**: tuyệt đối **không** đưa `orderId`, `userId`, UUID, hay query string vào tag metric (ví dụ `/api/orders/98123`). Mỗi tổ hợp tag sinh một time series mới, gây bùng nổ bộ nhớ RAM cho cả ứng dụng lẫn Prometheus (`series explosion`). Luôn chuẩn hóa về route template (`/api/orders/{id}`) và bọc thêm `MeterFilter.maximumAllowableTags(...)` làm van an toàn.
- Trung bình (`mean`) che giấu tail latency; luôn theo dõi `p95`/`p99` bằng histogram bucket (lưu ý không cộng trung bình các percentile từ nhiều pod mà phải tổng hợp từ histogram buckets).

### Câu hỏi kiểm tra

1. Đưa ID động (`/api/orders/98123`) vào tag `uri` của `Timer` gây ra hậu quả gì cho `MeterRegistry` và hệ thống metrics?
2. Khi `Gauge` trỏ tới một object cục bộ và object đó bị GC thu hồi, `gauge.value()` trả về gì?
3. Phân biệt Counter, Gauge và Timer; vì sao nên dùng Counter cộng dồn rồi tính `rate()` ở backend thay vì tự gửi gauge rate từ JVM?
4. Cài đặt `HttpMetricsRecorder` với `SimpleMeterRegistry` thật, route template, `MeterFilter.maximumAllowableTags` và `AtomicInteger` Gauge như thế nào?
5. Vì sao `mean` latency không phản ánh hết trải nghiệm tệ ở tail (`p95`/`p99`), và vì sao không được lấy trung bình cộng của `p99` giữa nhiều pod?

### Bài thực hành

Dùng **Micrometer `SimpleMeterRegistry` thật**: kiểm chứng bẫy cardinality và `Gauge` bị GC thành `NaN`; cài đặt `HttpMetricsRecorder` gắn `MeterFilter.maximumAllowableTags`, đếm `http.server.active_requests` bằng `AtomicInteger`, ghi `http.server.requests` `Timer` và `http.server.outcomes` `Counter`.

---

## 9. Monitoring, Error-Budget Alerting và Distributed Tracing

> Thực hành: [d09_monitoring_alerting_tracing](phase-08-production-devops/src/main/java/phase08/d09_monitoring_alerting_tracing/)

### Kiến thức cần nắm

- **RED Method** (cho dịch vụ nhận request): **R**ate (tốc độ request), **E**rrors (tỉ lệ lỗi), **D**uration (độ trễ `p95`/`p99`). **USE Method** (cho tài nguyên như CPU, disk, connection pool): **U**tilization (% sử dụng), **S**aturation (độ dài hàng đợi chờ), **E**rrors.
- **Symptom-based Alerting & Error Budget**: với SLO 99.9% trong 30 ngày (`43,200` phút), error budget là `0.1% = 43.2` phút downtime tương đương. Thay vì wake up on-call lúc 3 giờ sáng vì một spike CPU 85% không ảnh hưởng người dùng, dùng **multi-window burn-rate alerting**: chỉ page khi cả cửa sổ ngắn (5 phút) lẫn cửa sổ dài (1 giờ) cùng đốt error budget vượt ngưỡng.
- **W3C Trace Context (`traceparent`)**: chuẩn truyền ngữ cảnh trace xuyên biên giới HTTP/messaging có định dạng `00-<32-hex-trace-id>-<16-hex-parent-id>-<2-hex-flags>` (chữ thường). Theo đặc tả W3C, `trace-id` hoặc `parent-id` toàn số `0` là **không hợp lệ**; mỗi service downstream giữ nguyên `trace-id` và sinh `parent-id` (span ID) mới cho span của mình.

### Câu hỏi kiểm tra

1. Với SLO availability `99.9%` trong 30 ngày (`43,200` phút), tổng ngân sách lỗi (error budget) của tháng là bao nhiêu phút?
2. Theo chuẩn W3C Trace Context, header `traceparent` có `trace-id` toàn số `0` có hợp lệ không?
3. Phân biệt RED method với USE method, và vì sao nên alert theo symptom/burn-rate thay vì ngưỡng CPU tĩnh?
4. Làm sao parse, kiểm tra hợp lệ `traceparent`, tạo child span header và đánh giá điều kiện multi-window burn-rate alert?
5. Distributed tracing kết hợp với log và metric như thế nào để tìm điểm nghẽn qua nhiều service?

### Bài thực hành

Tính toán error budget 30 ngày và kiểm tra quy tắc W3C all-zero; cài đặt `TraceParent` (parse, validate strict theo chuẩn W3C, sinh child span) và `BurnRateAlertEvaluator` (multi-window burn rate).

---

## 10. Cấu hình, Secrets, Health Probes, Graceful Shutdown và Phát hành

> Thực hành: [d10_config_probes_shutdown](phase-08-production-devops/src/main/java/phase08/d10_config_probes_shutdown/)

### Kiến thức cần nắm

- **Fail-fast config & Secrets**: đọc cấu hình/secret từ environment hoặc secret store lúc khởi động; kiểm tra ngay toàn bộ biến bắt buộc (`DB_URL`, `APP_ENV`, secrets không yếu/mặc định ở `prod`) và từ chối khởi động ngay nếu thiếu, thay vì đợi tới lúc phục vụ khách hàng mới nổ `NullPointerException`.
- **Ba loại Health Probes trong Kubernetes**:
  - **Startup probe**: bảo vệ ứng dụng khởi động chậm (migration, warm cache) không bị liveness kill sớm.
  - **Liveness probe**: kiểm tra tiến trình có bị kẹt/deadlock không; **tuyệt đối không** query DB/dịch vụ ngoài trong liveness, nếu không một cú lag nhẹ của DB sẽ kích hoạt restart hàng loạt toàn bộ pod (restart storm).
  - **Readiness probe**: kiểm tra pod có sẵn sàng nhận traffic mới hay không (DB kết nối ổn và không đang shutdown). Khi readiness fail (`503`), orchestrator rút pod khỏi load balancer, **không** restart pod.
- **Graceful Shutdown Drain**: ngay khi nhận `SIGTERM`, chuyển readiness sang `DRAINING` (`503`) để load balancer ngừng gửi request mới, chặn nhận request mới tại ứng dụng, chờ các **in-flight requests** đang chạy hoàn tất tối đa `drainTimeout`, sau đó mới đóng connection pool và thoát sạch (`exit 0`).
- Chiến lược phát hành: **Rolling Update** (tiết kiệm hạ tầng, yêu cầu schema DB backward-compatible), **Blue-Green** (đổi router tức thì, tốn gấp đôi compute lúc deploy), **Canary** (chuyển dần 5% -> 25% -> 100% traffic để giảm blast radius).

### Câu hỏi kiểm tra

1. Khi Readiness probe trả `503` nhưng Liveness probe vẫn `200`, Kubernetes có restart pod đó ngay không?
2. Đặt kiểm tra `SELECT 1` vào Liveness probe có thể gây ra sự cố dây chuyền nào khi DB chậm tạm thời?
3. Phân biệt vai trò của Startup, Liveness và Readiness probe, và lý do phải validate config fail-fast khi khởi động?
4. Cài đặt vòng đời `GracefulLifecycleCoordinator` và `StartupConfigValidator` để rút traffic sạch khi shutdown như thế nào?
5. So sánh Rolling Update, Blue-Green và Canary deployment về chi phí tài nguyên, tốc độ rollback và tương thích schema DB?

### Bài thực hành

Dự đoán hành vi Readiness vs Liveness; cài đặt `StartupConfigValidator` fail-fast và `GracefulLifecycleCoordinator` quản lý đếm in-flight request nguyên tử, chặn request mới ngay khi `initiateShutdown`, chờ drain sạch bằng condition/lock (không `sleep`) rồi mới đóng resource.

---

## 11. Capstone — Production-Ready HTTP Service

> Thực hành: [d11_capstone](phase-08-production-devops/src/main/java/phase08/d11_capstone/)

### Kiến thức cần nắm

- Kết nối toàn bộ nền tảng Phase 08 vào một HTTP service chạy thật trên `com.sun.net.httpserver.HttpServer` (`127.0.0.1:0` cùng worker thread pool riêng để phục vụ đồng thời nhiều request):
  - **Fail-fast config**: validate môi trường, secret và timeout ngay khi `start()`.
  - **Trace & Structured Logging**: đọc/sinh W3C `traceparent`, gắn vào `MDC`, trả `traceparent` child span ở response, sanitize CRLF và redact header nhạy cảm (`Authorization`, `X-Api-Key`), xóa `MDC` trong `finally`.
  - **Low-cardinality Metrics**: đo `http.server.requests` `Timer` với route template `/api/orders/{id}` (tuyệt đối không gắn ID thực tế vào tag `uri`), cập nhật `http.server.active_requests` `Gauge`.
  - **Probes & Graceful Drain**: cung cấp `/health/live` và `/health/ready`; khi `shutdown()` chạy, lập tức chuyển `/health/ready` sang `503`, từ chối `/api/orders/*` mới với `503`, đợi in-flight request hoàn thành trong `drainTimeout`, rồi mới dừng `HttpServer`.

### Câu hỏi kiểm tra

1. Startup config validator cần từ chối những cấu hình nào trước khi bind cổng HTTP?
2. `MDC` và W3C `traceparent` phải phối hợp với khối `finally` ra sao trên multi-thread HTTP executor?
3. Làm sao chứng minh `Timer` của `/api/orders/1` và `/api/orders/2` gom chung vào đúng một time series `uri="/api/orders/{id}"`?
4. Trong lúc một request `/api/orders/42` đang xử lý chậm và `shutdown()` được gọi, `/health/ready` và request mới `/api/orders/99` phải trả status gì, trong khi `/api/orders/42` kết thúc ra sao?
5. Bốn lớp quan sát và vòng đời (config, logging/trace, metrics, probes/drain) giảm rủi ro khi deploy và xử lý sự cố production như thế nào?

### Bài thực hành

Hoàn thành từng bước `B1`–`B5` trong `Ex01_ProductionReadyServiceCapstone`:

- **B1**: Cài `start()` validate config fail-fast và khởi động `HttpServer` thật trên `127.0.0.1:0`.
- **B2**: Xử lý W3C `traceparent`, gắn/dọn `MDC`, ghi log kèm redaction header nhạy cảm và chống CRLF injection.
- **B3**: Ghi nhận Micrometer `Timer` (`uri="/api/orders/{id}"`), `Counter` và `Gauge` (`http.server.active_requests`).
- **B4**: Cung cấp `/health/live`, `/health/ready` và `shutdown()` chuyển trạng thái `DRAINING` ngay lập tức, drain sạch các in-flight requests trước khi dừng server.
- **B5**: Dự đoán HTTP status của `/health/ready` trong lúc đang drain và tổng hợp kiến trúc production-ready.

---

## Exit Criteria

Hoàn thành giai đoạn khi có thể:

- Giải thích vòng đời Maven, quy tắc nearest-wins khi xung đột dependency, và viết build reproducible không dùng version trôi nổi.
- Giữ lịch sử Git sạch (biết khi nào cấm rebase), áp dụng SemVer đúng nghĩa và chặn rò rỉ secret trước khi commit.
- Tính ngân sách bộ nhớ JVM trong container (`Heap + Metaspace + Thread stacks + Direct + Native <= cgroup limit`) và giải thích `SIGTERM (143)` vs `SIGKILL (137)`.
- Viết Dockerfile multi-stage với non-root `USER`, exec-form `ENTRYPOINT`, thứ tự layer cache hợp lý và Compose dùng `service_healthy` + service DNS.
- Thiết kế CI/CD pipeline fail-fast với nguyên tắc build-once promote theo SHA-256 digest.
- Triển khai structured logging bằng SLF4J/Logback với `MDC` dọn sạch trong `finally`, truyền sang thread con, chống CRLF injection và redact secrets.
- Gắn Micrometer `Timer`/`Counter`/`Gauge` đúng cardinality (dùng route template và `MeterFilter`) và giữ strong reference cho `Gauge`.
- Áp dụng RED/USE, multi-window error-budget burn-rate alerting và W3C `traceparent`.
- Thiết kế fail-fast config, tách biệt Startup/Liveness/Readiness probes và triển khai graceful shutdown drain sạch in-flight requests.

## Tài liệu chuẩn

- [Apache Maven: Introduction to the Build Lifecycle](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html)
- [Apache Maven: Dependency Mechanism](https://maven.apache.org/guides/introduction/introduction-to-dependency-mechanism.html)
- [Docker Docs: Multi-stage builds & Best practices](https://docs.docker.com/build/building/best-practices/)
- [Compose Specification: `depends_on` & `healthcheck`](https://docs.docker.com/reference/compose-file/services/)
- [SLF4J Manual: Mapped Diagnostic Context (MDC)](https://www.slf4j.org/manual.html#mdc)
- [Micrometer Documentation: Concepts & MeterFilter](https://docs.micrometer.io/micrometer/reference/concepts.html)
- [W3C Trace Context Specification](https://www.w3.org/TR/trace-context/)
- [Kubernetes Docs: Configure Liveness, Readiness and Startup Probes](https://kubernetes.io/docs/tasks/configure-pod-container/configure-liveness-readiness-startup-probes/)
- [Google SRE Workbook: Alerting on SLOs](https://sre.google/workbook/alerting-on-slos/)
