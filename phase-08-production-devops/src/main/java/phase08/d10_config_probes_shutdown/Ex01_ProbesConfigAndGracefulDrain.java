package phase08.d10_config_probes_shutdown;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Cấu hình fail-fast, Secrets, Health Probes (Startup/Liveness/Readiness) và Graceful Shutdown Drain.
 * <p>
 * Nguồn: 08-production-devops.md, mục 10 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code StartupConfigValidator} và {@code GracefulLifecycleCoordinator},
 * và hoàn thiện các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Khi Readiness probe trả {@code 503} nhưng Liveness probe vẫn {@code 200}, Kubernetes có restart pod đó ngay không?
 *   Bắt đầu   : điền {@code Q1_READINESS_FAILURE_RESTARTS_POD} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q01_readinessVsLivenessPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Đặt kiểm tra {@code SELECT 1} vào Liveness probe có thể gây ra sự cố dây chuyền nào khi DB chậm tạm thời?
 *   Bắt đầu   : điền {@code Q2_DB_IN_LIVENESS_CAUSES_RESTART_STORM} ({@code Boolean}) và giải thích trong {@code ANSWER Q2}.
 *   Kiểm chứng: chạy {@code q02_dbInLivenessTrapPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Phân biệt vai trò của Startup, Liveness và Readiness probe, và lý do phải validate config fail-fast khi khởi động?
 *   Kiểm chứng: chạy {@code q03_probeResponsibilityCheck} và trả lời trong {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Cài đặt {@code StartupConfigValidator} và {@code GracefulLifecycleCoordinator} để rút traffic sạch khi shutdown.
 *   Hợp đồng API:
 *   <ul>
 *     <li>{@code StartupConfigValidator.validate(Map<String, String> env)} trả về {@code ValidatedConfig(String appEnv, String dbUrl, Duration shutdownTimeout, String adminToken)}:
 *       <ul>
 *         <li>Ném {@link IllegalArgumentException} nếu {@code env == null}, hoặc gom các vi phạm sau vào thông báo lỗi:
 *           <ul>
 *             <li>{@code APP_ENV}: chỉ chấp nhận {@code "dev"}, {@code "staging"}, {@code "prod"}.</li>
 *             <li>{@code DB_URL}: phải bắt đầu bằng {@code "jdbc:"}.</li>
 *             <li>{@code SHUTDOWN_TIMEOUT_MS}: số nguyên hợp lệ trong {@code [1000, 120000]}.</li>
 *             <li>{@code ADMIN_TOKEN}: không được null/blank; nếu {@code APP_ENV} là {@code "prod"},
 *                 độ dài sau {@code strip()} phải {@code >= 16} và KHÔNG chứa {@code "dev"} hay {@code "changeme"} (case-insensitive).</li>
 *           </ul>
 *         </li>
 *       </ul>
 *     </li>
 *     <li>{@code GracefulLifecycleCoordinator}:
 *       <ul>
 *         <li>Khởi tạo ở trạng thái {@code State.STARTING}, {@code dependencyHealthy = true}, {@code inFlight = 0}.</li>
 *         <li>{@code markReady()}: chuyển sang {@code State.READY} nếu đang {@code STARTING}.</li>
 *         <li>{@code setDependencyHealthy(boolean healthy)}: cập nhật sức khỏe dependency (ví dụ DB).</li>
 *         <li>{@code isLive()}: {@code true} khi chưa {@code State.STOPPED}.</li>
 *         <li>{@code isReady()}: {@code true} CHỈ KHI ở {@code State.READY} và {@code dependencyHealthy == true}.</li>
 *         <li>{@code tryEnterRequest()}: dùng {@link ReentrantLock} kiểm tra nếu trạng thái là {@code State.READY}
 *             và {@code dependencyHealthy == true} thì tăng {@code inFlight} và trả {@code true}; ngược lại trả {@code false}.</li>
 *         <li>{@code leaveRequest()}: giảm {@code inFlight} (không nhỏ hơn 0) và {@code signalAll()} khi {@code inFlight == 0}.</li>
 *         <li>{@code initiateShutdown(Duration drainTimeout, Runnable closeResources)}:
 *           <ul>
 *             <li>Validate {@code drainTimeout != null && !drainTimeout.isNegative()} và {@code closeResources != null}.</li>
 *             <li>Nếu đã {@code State.STOPPED}, trả về {@code new ShutdownReport(inFlight == 0, inFlight)} và không gọi lại {@code closeResources}.</li>
 *             <li>Chuyển ngay sang {@code State.DRAINING} (làm {@code isReady()} và {@code tryEnterRequest()} lập tức thành {@code false}).</li>
 *             <li>Chờ {@code inFlight == 0} tối đa {@code drainTimeout} bằng {@link Condition#awaitNanos(long)} (KHÔNG {@code Thread.sleep}).</li>
 *             <li>Trong khối {@code finally} (bên ngoài lock hoặc sau khi chờ xong), gọi {@code closeResources.run()} đúng một lần rồi đặt trạng thái {@code State.STOPPED}.</li>
 *             <li>Trả về {@code new ShutdownReport(remaining == 0, remaining)}.</li>
 *           </ul>
 *         </li>
 *       </ul>
 *     </li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] So sánh Rolling Update, Blue-Green và Canary deployment về chi phí tài nguyên, tốc độ rollback và tương thích schema DB.
 *   Kiểm chứng: chạy {@code q05_releaseStrategyCheck} và viết {@code ANSWER Q5}.
 */
public final class Ex01_ProbesConfigAndGracefulDrain {

    private Ex01_ProbesConfigAndGracefulDrain() {
    }

    // Q1 — Readiness probe trả 503 trong khi Liveness vẫn 200: Kubernetes có restart pod đó không?
    static final Boolean Q1_READINESS_FAILURE_RESTARTS_POD = false; // SOLUTION-VALUE

    // Q2 — Đặt query DB (`SELECT 1`) trong Liveness probe có nguy cơ gây restart storm khi DB lag không?
    static final Boolean Q2_DB_IN_LIVENESS_CAUSES_RESTART_STORM = true; // SOLUTION-VALUE

    /** Cấu hình hợp lệ sau khi kiểm tra fail-fast lúc khởi động. */
    public record ValidatedConfig(
            String appEnv,
            String dbUrl,
            Duration shutdownTimeout,
            String adminToken) {
    }

    /** Kiểm tra toàn bộ biến môi trường bắt buộc lúc startup theo nguyên tắc fail-fast. */
    public static final class StartupConfigValidator {

        private StartupConfigValidator() {
        }

        public static ValidatedConfig validate(Map<String, String> env) {
            // SOLUTION-BEGIN throw Q4
            if (env == null) {
                throw new IllegalArgumentException("env không được null.");
            }
            List<String> errors = new ArrayList<>();

            String rawEnv = env.get("APP_ENV");
            String appEnv = rawEnv == null ? "" : rawEnv.strip().toLowerCase(Locale.ROOT);
            if (!"dev".equals(appEnv) && !"staging".equals(appEnv) && !"prod".equals(appEnv)) {
                errors.add("APP_ENV phải là dev, staging hoặc prod.");
            }

            String rawDb = env.get("DB_URL");
            String dbUrl = rawDb == null ? "" : rawDb.strip();
            if (!dbUrl.startsWith("jdbc:")) {
                errors.add("DB_URL phải bắt đầu bằng jdbc:.");
            }

            String rawTimeout = env.get("SHUTDOWN_TIMEOUT_MS");
            long timeoutMs = -1L;
            if (rawTimeout == null || rawTimeout.isBlank()) {
                errors.add("Thiếu SHUTDOWN_TIMEOUT_MS.");
            } else {
                try {
                    timeoutMs = Long.parseLong(rawTimeout.strip());
                    if (timeoutMs < 1_000L || timeoutMs > 120_000L) {
                        errors.add("SHUTDOWN_TIMEOUT_MS phải nằm trong [1000, 120000].");
                    }
                } catch (NumberFormatException ex) {
                    errors.add("SHUTDOWN_TIMEOUT_MS không phải số nguyên hợp lệ.");
                }
            }

            String rawToken = env.get("ADMIN_TOKEN");
            String token = rawToken == null ? "" : rawToken.strip();
            if (token.isEmpty()) {
                errors.add("ADMIN_TOKEN không được rỗng.");
            } else if ("prod".equals(appEnv)) {
                String lowerToken = token.toLowerCase(Locale.ROOT);
                if (token.length() < 16 || lowerToken.contains("dev") || lowerToken.contains("changeme")) {
                    errors.add("ADMIN_TOKEN trong prod quá ngắn hoặc dùng giá trị mặc định yếu.");
                }
            }

            if (!errors.isEmpty()) {
                throw new IllegalArgumentException(String.join(" ", errors));
            }
            return new ValidatedConfig(appEnv, dbUrl, Duration.ofMillis(timeoutMs), token);
            // SOLUTION-END
        }
    }

    /** Trạng thái vòng đời của service. */
    public enum State {
        STARTING,
        READY,
        DRAINING,
        STOPPED
    }

    /** Kết quả quá trình graceful shutdown drain. */
    public record ShutdownReport(boolean drainedCleanly, int remainingInFlight) {
    }

    /** Bộ điều phối probes và graceful shutdown drain dùng lock + condition (không sleep). */
    public static final class GracefulLifecycleCoordinator {

        private final ReentrantLock lock = new ReentrantLock();
        private final Condition inFlightZero = lock.newCondition();
        private State state = State.STARTING;
        private boolean dependencyHealthy = true;
        private int inFlight;

        public void markReady() {
            // SOLUTION-BEGIN throw Q4
            lock.lock();
            try {
                if (state == State.STARTING) {
                    state = State.READY;
                }
            } finally {
                lock.unlock();
            }
            // SOLUTION-END
        }

        public void setDependencyHealthy(boolean healthy) {
            // SOLUTION-BEGIN throw Q4
            lock.lock();
            try {
                this.dependencyHealthy = healthy;
            } finally {
                lock.unlock();
            }
            // SOLUTION-END
        }

        public boolean isLive() {
            // SOLUTION-BEGIN throw Q4
            lock.lock();
            try {
                return state != State.STOPPED;
            } finally {
                lock.unlock();
            }
            // SOLUTION-END
        }

        public boolean isReady() {
            // SOLUTION-BEGIN throw Q4
            lock.lock();
            try {
                return state == State.READY && dependencyHealthy;
            } finally {
                lock.unlock();
            }
            // SOLUTION-END
        }

        public State currentState() {
            lock.lock();
            try {
                return state;
            } finally {
                lock.unlock();
            }
        }

        public int inFlightCount() {
            lock.lock();
            try {
                return inFlight;
            } finally {
                lock.unlock();
            }
        }

        public boolean tryEnterRequest() {
            // SOLUTION-BEGIN throw Q4
            lock.lock();
            try {
                if (state != State.READY || !dependencyHealthy) {
                    return false;
                }
                inFlight++;
                return true;
            } finally {
                lock.unlock();
            }
            // SOLUTION-END
        }

        public void leaveRequest() {
            // SOLUTION-BEGIN throw Q4
            lock.lock();
            try {
                if (inFlight > 0) {
                    inFlight--;
                }
                if (inFlight == 0) {
                    inFlightZero.signalAll();
                }
            } finally {
                lock.unlock();
            }
            // SOLUTION-END
        }

        public ShutdownReport initiateShutdown(Duration drainTimeout, Runnable closeResources) {
            // SOLUTION-BEGIN throw Q4
            if (drainTimeout == null || drainTimeout.isNegative() || closeResources == null) {
                throw new IllegalArgumentException("drainTimeout và closeResources không hợp lệ.");
            }
            long remainingNanos = drainTimeout.toNanos();
            boolean shouldClose = false;
            int remaining;

            lock.lock();
            try {
                if (state == State.STOPPED) {
                    return new ShutdownReport(inFlight == 0, inFlight);
                }
                if (state != State.DRAINING) {
                    state = State.DRAINING;
                    shouldClose = true;
                }
                while (inFlight > 0 && remainingNanos > 0L) {
                    try {
                        remainingNanos = inFlightZero.awaitNanos(remainingNanos);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                remaining = inFlight;
            } finally {
                lock.unlock();
            }

            try {
                if (shouldClose) {
                    closeResources.run();
                }
            } finally {
                lock.lock();
                try {
                    state = State.STOPPED;
                } finally {
                    lock.unlock();
                }
            }
            return new ShutdownReport(remaining == 0, remaining);
            // SOLUTION-END
        }
    }

    /** Kiểm tra probe có được phép gọi dependency ngoài không: chỉ Readiness, không phải Liveness. */
    static boolean shouldCheckDatabaseInProbe(String probeType) {
        // SOLUTION-BEGIN throw Q3
        return "readiness".equalsIgnoreCase(probeType);
        // SOLUTION-END
    }

    /** Blue-Green đổi traffic tức thì với chi phí 2x compute lúc deploy. */
    static boolean requiresDoubleComputeDuringDeploy(String strategy) {
        // SOLUTION-BEGIN throw Q5
        return "blue-green".equalsIgnoreCase(strategy);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Không. Khi Readiness probe trả 503, Kubernetes chỉ rút pod ra khỏi danh sách Service endpoints
 * để Load Balancer ngừng gửi traffic mới tới pod đó, không kill hay restart container.
 * Chỉ khi Liveness (hoặc Startup) probe thất bại quá ngưỡng mới restart container.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Nếu Liveness probe gọi SELECT 1 tới PostgreSQL và DB bị chậm tạm thời, tất cả các pod đều
 * fail Liveness và bị Kubernetes restart đồng loạt (restart storm). Khi khởi động lại đồng loạt,
 * các pod lại tạo bão kết nối mới dồn vào DB đang quá tải, khiến sự cố càng trầm trọng.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Startup probe bảo vệ ứng dụng khởi động chậm không bị liveness giết sớm. Liveness kiểm tra
 * tiến trình JVM có sống/không deadlock (chỉ kiểm tra nội bộ). Readiness kiểm tra sẵn sàng
 * nhận traffic (kết nối DB ổn và không đang drain). Validate config fail-fast lúc startup giúp
 * phát hiện thiếu secret/sai DB_URL ngay trong CI/deploy thay vì nổ lỗi ở production khi phục vụ khách.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Rolling Update thay dần từng pod nên tiết kiệm tài nguyên nhưng phiên bản cũ và mới chạy song song
 * (đòi hỏi schema DB tương thích ngược). Blue-Green tốn gấp đôi compute lúc deploy nhưng chuyển và
 * rollback tức thì qua router. Canary chuyển dần phần trăm nhỏ traffic (5% -> 25% -> 100%) để giảm blast radius.
 * SOLUTION-END
 */
