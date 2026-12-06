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
    static final Boolean Q1_READINESS_FAILURE_RESTARTS_POD = null;

    // Q2 — Đặt query DB (`SELECT 1`) trong Liveness probe có nguy cơ gây restart storm khi DB lag không?
    static final Boolean Q2_DB_IN_LIVENESS_CAUSES_RESTART_STORM = null;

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
            throw new UnsupportedOperationException("TODO Q4");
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
            throw new UnsupportedOperationException("TODO Q4");
        }

        public void setDependencyHealthy(boolean healthy) {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public boolean isLive() {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public boolean isReady() {
            throw new UnsupportedOperationException("TODO Q4");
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
            throw new UnsupportedOperationException("TODO Q4");
        }

        public void leaveRequest() {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public ShutdownReport initiateShutdown(Duration drainTimeout, Runnable closeResources) {
            throw new UnsupportedOperationException("TODO Q4");
        }
    }

    /** Kiểm tra probe có được phép gọi dependency ngoài không: chỉ Readiness, không phải Liveness. */
    static boolean shouldCheckDatabaseInProbe(String probeType) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    /** Blue-Green đổi traffic tức thì với chi phí 2x compute lúc deploy. */
    static boolean requiresDoubleComputeDuringDeploy(String strategy) {
        throw new UnsupportedOperationException("TODO Q5");
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q5:
 *
 */
