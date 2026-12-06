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
    static final Boolean Q1_SHORT_DEPENDS_ON_WAITS_READY = false; // SOLUTION-VALUE

    // Q2 — `jdbc:postgresql://localhost:5432/orders` từ bên trong container `app` có kết nối được container `postgres` không?
    static final Boolean Q2_LOCALHOST_REACHES_SIBLING_CONTAINER = false; // SOLUTION-VALUE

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
            // SOLUTION-BEGIN throw Q4
            if (services == null || services.isEmpty()) {
                throw new IllegalArgumentException("Danh sách services không được null hoặc rỗng.");
            }
            Map<String, ServiceSpec> byName = new java.util.HashMap<>();
            for (ServiceSpec svc : services) {
                if (svc == null || svc.name() == null || svc.name().isBlank()) {
                    throw new IllegalArgumentException("ServiceSpec và tên service không được rỗng.");
                }
                byName.put(svc.name(), svc);
            }

            List<ComposeFinding> findings = new ArrayList<>();
            for (ServiceSpec svc : services) {
                Map<String, String> env = svc.environment() == null ? Map.of() : svc.environment();
                Map<String, DependencyCondition> deps = svc.dependsOn() == null ? Map.of() : svc.dependsOn();
                List<String> ports = svc.publishedPorts() == null ? List.of() : svc.publishedPorts();
                List<String> vols = svc.volumes() == null ? List.of() : svc.volumes();

                if (!deps.isEmpty()) {
                    for (Map.Entry<String, String> entry : env.entrySet()) {
                        String keyUpper = entry.getKey().toUpperCase(Locale.ROOT);
                        String valLower = entry.getValue() == null ? "" : entry.getValue().toLowerCase(Locale.ROOT);
                        if ((keyUpper.contains("URL") || keyUpper.contains("HOST") || keyUpper.contains("JDBC"))
                                && (valLower.contains("localhost") || valLower.contains("127.0.0.1"))) {
                            findings.add(new ComposeFinding(Rule.LOCALHOST_DB_URL, svc.name() + "." + entry.getKey()));
                        }
                    }
                }

                for (Map.Entry<String, DependencyCondition> dep : deps.entrySet()) {
                    ServiceSpec target = byName.get(dep.getKey());
                    boolean missingHealth = target != null && !target.hasHealthcheck();
                    if (dep.getValue() != DependencyCondition.SERVICE_HEALTHY || missingHealth) {
                        findings.add(new ComposeFinding(
                                Rule.DEPENDS_WITHOUT_HEALTHCHECK, svc.name() + "->" + dep.getKey()));
                    }
                }

                for (String portSpec : ports) {
                    if (isPublicBindInternalPort(portSpec)) {
                        findings.add(new ComposeFinding(
                                Rule.PUBLIC_BIND_INTERNAL_PORT, svc.name() + ":" + portSpec));
                    }
                }

                String lowerName = svc.name().toLowerCase(Locale.ROOT);
                boolean looksStateful = lowerName.contains("postgres")
                        || lowerName.contains("mysql")
                        || lowerName.contains("redis")
                        || lowerName.contains("mongo");
                if (looksStateful && vols.isEmpty()) {
                    findings.add(new ComposeFinding(Rule.STATEFUL_WITHOUT_VOLUME, svc.name()));
                }
            }
            return List.copyOf(findings);
            // SOLUTION-END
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
        // SOLUTION-BEGIN throw Q3
        return usesNamedVolume;
        // SOLUTION-END
    }

    /** Compose thiếu các tính năng cấp production orchestrator (multi-node, auto-reschedule, rolling readiness). */
    static boolean supportsMultiNodeProductionScheduling(boolean isDockerCompose) {
        // SOLUTION-BEGIN throw Q5
        return !isDockerCompose;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Không. depends_on dạng ngắn chỉ đợi container đích chuyển sang trạng thái started/running,
 * không kiểm tra PostgreSQL đã chạy xong initdb hay mở cổng 5432 chưa. Phải khai báo healthcheck
 * (như pg_isready) và dùng condition: service_healthy.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Không. Trong bridge network, mỗi container có loopback riêng nên localhost trong container app
 * trỏ vào chính app. Phải kết nối qua tên service trong Compose như postgres:5432.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Dữ liệu ghi trong container writable layer sẽ mất sạch khi docker compose down xóa container.
 * Named volume tồn tại độc lập với vòng đời container: giữ nguyên dữ liệu qua docker compose down
 * và chỉ bị xóa khi chạy kèm cờ -v.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Docker Compose quản lý các container trên một host đơn lẻ cho dev/test, thiếu scheduling đa node,
 * tự động rescale/reschedule khi node chết, rolling update không gián đoạn và quản lý secret tập trung
 * như Kubernetes hoặc ECS.
 * SOLUTION-END
 */
