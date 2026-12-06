package phase08.d05_docker_compose_local;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Docker Compose cho môi trường cục bộ: readiness, container DNS, volume và port binding.
 * <p>
 * Nguồn: 08-production-devops.md, mục 5 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code ComposeConfigValidator.validate(List)}
 * và hoàn thiện các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] {@code depends_on} dạng ngắn có chờ PostgreSQL chạy xong {@code initdb} và sẵn sàng nhận JDBC connection không?
 *   Bắt đầu   : điền {@code Q1_SHORT_DEPENDS_ON_WAITS_READY} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q01_shortDependsOnPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Từ trong container {@code app}, chuỗi kết nối {@code jdbc:postgresql://localhost:5432/orders} có chạm tới được container {@code postgres} chạy cùng Compose network không?
 *   Bắt đầu   : điền {@code Q2_LOCALHOST_REACHES_SIBLING_CONTAINER} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q02_containerLocalhostTrapPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Named volume khác container writable layer thế nào khi chạy {@code docker compose down}?
 *   Kiểm chứng: chạy {@code q03_volumePersistenceCheck} và viết giải thích vào {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Cấu hình Docker Compose cần kiểm tra những lỗi nào trước khi đưa vào dùng chung cho cả nhóm?
 *   Bắt đầu   : cài đặt {@code ComposeConfigValidator.validate(List<ServiceSpec> services)}.
 *   Hợp đồng API:
 *   <ul>
 *     <li>Ném {@link IllegalArgumentException} nếu {@code services == null || services.isEmpty()}.</li>
 *     <li>Dựng map tra cứu các {@code ServiceSpec} theo {@code name}. Duyệt từng service theo thứ tự danh sách:
 *       <ul>
 *         <li><strong>{@code LOCALHOST_DB_URL}</strong>: nếu service có {@code !dependsOn.isEmpty()} và có biến môi trường
 *             mà key chứa {@code "URL"}, {@code "HOST"} hoặc {@code "JDBC"} (case-insensitive) với giá trị chứa
 *             {@code "localhost"} hoặc {@code "127.0.0.1"}, ghi nhận một lần cho cặp {@code service + "." + envKey}.</li>
 *         <li><strong>{@code DEPENDS_WITHOUT_HEALTHCHECK}</strong>: với mỗi entry {@code (depName, condition)} trong
 *             {@code dependsOn}, nếu {@code condition != DependencyCondition.SERVICE_HEALTHY} HOẶC service đích
 *             {@code depName} tồn tại trong danh sách và có {@code !hasHealthcheck()}, ghi nhận cho target
 *             {@code service + "->" + depName}.</li>
 *         <li><strong>{@code PUBLIC_BIND_INTERNAL_PORT}</strong>: với mỗi chuỗi port trong {@code publishedPorts}
 *             (ví dụ {@code "5432:5432"} hoặc {@code "0.0.0.0:6379:6379"} hoặc {@code "127.0.0.1:5432:5432"}), nếu port
 *             host mở trên mọi interface (không bắt đầu bằng {@code "127.0.0.1:"} và không bắt đầu bằng {@code "::1:"})
 *             và target container port (số cuối sau dấu {@code :}, bỏ {@code /tcp}) thuộc nhóm cổng nội bộ nhạy cảm
 *             {@code {5432, 3306, 6379, 27017}}, ghi nhận cho target {@code service + ":" + portSpec}.</li>
 *         <li><strong>{@code STATEFUL_WITHOUT_VOLUME}</strong>: nếu tên service chứa {@code "postgres"}, {@code "mysql"},
 *             {@code "redis"} hoặc {@code "mongo"} (case-insensitive) nhưng {@code volumes.isEmpty()},
 *             ghi nhận cho target {@code service}.</li>
 *       </ul>
 *     </li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao Docker Compose phù hợp cho dev/integration test cục bộ nhưng không thay thế orchestrator production?
 *   Kiểm chứng: chạy {@code q05_localVsProductionBoundaryCheck} và hoàn thiện {@code ANSWER Q5}.
 */
public final class Ex01_ComposeReadinessAndNetworking {

    private Ex01_ComposeReadinessAndNetworking() {
    }

    // Q1 — `depends_on: [postgres]` (không có condition: service_healthy) có đợi DB sẵn sàng nhận query không?
    static final Boolean Q1_SHORT_DEPENDS_ON_WAITS_READY = null;

    // Q2 — `jdbc:postgresql://localhost:5432/orders` từ bên trong container `app` có kết nối được container `postgres` không?
    static final Boolean Q2_LOCALHOST_REACHES_SIBLING_CONTAINER = null;

    /** Điều kiện phụ thuộc giữa hai service Compose. */
    public enum DependencyCondition {
        SERVICE_STARTED,
        SERVICE_HEALTHY
    }

    /** Đặc tả một service trong mô hình Docker Compose. */
    public record ServiceSpec(
            String name,
            Map<String, String> environment,
            List<String> publishedPorts,
            Map<String, DependencyCondition> dependsOn,
            boolean hasHealthcheck,
            List<String> volumes) {
    }

    /** Các lỗi cấu hình Compose phổ biến. */
    public enum Rule {
        LOCALHOST_DB_URL,
        DEPENDS_WITHOUT_HEALTHCHECK,
        PUBLIC_BIND_INTERNAL_PORT,
        STATEFUL_WITHOUT_VOLUME
    }

    /** Kết quả kiểm tra một lỗi cấu hình Compose. */
    public record ComposeFinding(Rule rule, String target) {
    }

    /** Validator tĩnh cho danh sách {@link ServiceSpec}. */
    public static final class ComposeConfigValidator {

        private static final Set<String> SENSITIVE_INTERNAL_PORTS = Set.of("5432", "3306", "6379", "27017");

        private ComposeConfigValidator() {
        }

        public static List<ComposeFinding> validate(List<ServiceSpec> services) {
            throw new UnsupportedOperationException("TODO Q4");
        }

        private static boolean isPublicBindInternalPort(String portSpec) {
            if (portSpec == null || portSpec.isBlank()) {
                return false;
            }
            String trimmed = portSpec.strip();
            if (trimmed.startsWith("127.0.0.1:") || trimmed.startsWith("::1:")) {
                return false;
            }
            int lastColon = trimmed.lastIndexOf(':');
            String containerPort = (lastColon >= 0 ? trimmed.substring(lastColon + 1) : trimmed)
                    .replace("/tcp", "")
                    .replace("/udp", "")
                    .strip();
            return SENSITIVE_INTERNAL_PORTS.contains(containerPort);
        }
    }

    /** Kiểm tra dữ liệu vẫn sống qua `docker compose down` khi không truyền `-v`. */
    static boolean survivesComposeDownWithoutVolumeFlag(boolean usesNamedVolume) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    /** Compose thiếu các tính năng cấp production orchestrator (multi-node, auto-reschedule, rolling readiness). */
    static boolean supportsMultiNodeProductionScheduling(boolean isDockerCompose) {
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
