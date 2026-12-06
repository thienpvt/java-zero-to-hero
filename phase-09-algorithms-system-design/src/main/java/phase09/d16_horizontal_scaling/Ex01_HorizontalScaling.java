package phase09.d16_horizontal_scaling;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Horizontal scaling và load balancing.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 16 (Horizontal scaling và load balancing), câu 1–5.
 * Cần làm trước: phân biệt instance state và dependency dùng chung.
 * Cách làm: trả lời Q1–Q5, điền dự đoán {@code Q3_TEN_INSTANCES_POOL_20_TOTAL_CONNS} và cài code B1;
 * chạy {@code Ex01_HorizontalScalingTest}.
 * <p>
 * Lưu ý: {@link #evaluateDbPoolBudget} và {@link ConsistentHashRing} là mô hình toán học tất định
 * minh họa capacity budget và bounded key movement, không thay thế load test trên hạ tầng thật.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Vì sao session trong memory gây vấn đề khi có nhiều instance?
 *   Bắt đầu: gửi hai request liên tiếp tới hai instance khác nhau.
 *   Tra cứu: load balancing, restart và nơi lưu session bền vững.
 *   Hoàn thành khi: ANSWER Q1 mô tả state không được chia sẻ và cách affinity chỉ né lỗi.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Sticky session giải quyết và không giải quyết điều gì?
 *   Bắt đầu: xem request được ghim vào một instance.
 *   Tra cứu: instance failure, rebalance và state replication.
 *   Hoàn thành khi: ANSWER Q2 phân biệt routing affinity với state durability/availability.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao scale app có thể làm database tệ hơn?
 *   Bắt đầu: nhân 10 app instance × connection pool 20 tối đa/instance; điền tổng connection vào
 *            {@code Q3_TEN_INSTANCES_POOL_20_TOTAL_CONNS} (thay {@code null}).
 *   Tra cứu: DB quota, query load và downstream concurrency.
 *   Hoàn thành khi: test Q3 xanh và ANSWER Q3 nêu cách tổng tải vượt capacity dù từng instance khỏe.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Những dependency nào cần capacity budget chung?
 *   Bắt đầu: liệt kê dependency mỗi request có thể gọi.
 *   Tra cứu: connection pool, rate limit, quota và fan-out.
 *   Hoàn thành khi: ANSWER Q4 nêu budget tổng theo instance và cách giới hạn đồng thời.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Khi nào cần đo trước khi thêm instance?
 *   Bắt đầu: xác định saturation/error đang xảy ra ở thành phần nào.
 *   Tra cứu: latency, throughput, pool wait, CPU và downstream quota.
 *   Hoàn thành khi: ANSWER Q5 nêu evidence bottleneck và metric cần so trước/sau.
 * <p>
 * B1 [CODE]: cài {@link #evaluateDbPoolBudget(int, int, int, int)} và {@link ConsistentHashRing}:
 *   <ul>
 *     <li>{@code evaluateDbPoolBudget}:
 *         {@code availableForApps = dbMaxConnections - reservedAdminConnections};
 *         {@code requiredConnections = Math.multiplyExact(appInstances, maxPoolPerInstance)};
 *         {@code safe = requiredConnections <= availableForApps};
 *         {@code maxSafePoolPerInstance = availableForApps / appInstances}.
 *         Validate: {@code appInstances > 0}, {@code maxPoolPerInstance > 0}, {@code dbMaxConnections > 0},
 *         {@code reservedAdminConnections >= 0}, {@code reservedAdminConnections < dbMaxConnections}.</li>
 *     <li>{@code ConsistentHashRing(List<String> nodes, int virtualNodesPerNode)}:
 *         dùng 32-bit FNV-1a trên {@code node + "#" + v} đặt vào {@code TreeMap<Integer, String>}.
 *         {@code routeNode(key)} tìm {@code ceilingEntry(fnv1a32(key))}, nếu null vòng về {@code firstEntry()}.
 *         {@code removeNode(node)} xóa toàn bộ virtual node của {@code node} khỏi ring.</li>
 *   </ul>
 */
class Ex01_HorizontalScaling {

    static final Integer Q3_TEN_INSTANCES_POOL_20_TOTAL_CONNS = 200; // SOLUTION-VALUE

    record PoolBudgetCheck(
            int requiredConnections,
            int availableForApps,
            boolean safe,
            int maxSafePoolPerInstance) {
    }

    static PoolBudgetCheck evaluateDbPoolBudget(
            int appInstances,
            int maxPoolPerInstance,
            int dbMaxConnections,
            int reservedAdminConnections) {
        // SOLUTION-BEGIN throw B1
        if (appInstances <= 0 || maxPoolPerInstance <= 0 || dbMaxConnections <= 0
                || reservedAdminConnections < 0 || reservedAdminConnections >= dbMaxConnections) {
            throw new IllegalArgumentException("Invalid pool budget parameters");
        }
        int requiredConnections = Math.multiplyExact(appInstances, maxPoolPerInstance);
        int availableForApps = dbMaxConnections - reservedAdminConnections;
        boolean safe = requiredConnections <= availableForApps;
        int maxSafePoolPerInstance = availableForApps / appInstances;
        return new PoolBudgetCheck(requiredConnections, availableForApps, safe, maxSafePoolPerInstance);
        // SOLUTION-END
    }

    static final class ConsistentHashRing {

        private final TreeMap<Integer, String> ring;
        private final int virtualNodesPerNode;
        private final Set<String> activeNodes;

        ConsistentHashRing(List<String> nodes, int virtualNodesPerNode) {
            // SOLUTION-BEGIN throw B1
            Objects.requireNonNull(nodes, "nodes");
            if (nodes.isEmpty() || virtualNodesPerNode <= 0) {
                throw new IllegalArgumentException("nodes must be non-empty and virtualNodesPerNode > 0");
            }
            this.ring = new TreeMap<>();
            this.virtualNodesPerNode = virtualNodesPerNode;
            this.activeNodes = new HashSet<>();
            for (String node : nodes) {
                if (node == null || node.isBlank()) {
                    throw new IllegalArgumentException("node name must be non-blank");
                }
                if (!activeNodes.add(node)) {
                    throw new IllegalArgumentException("Duplicate node: " + node);
                }
                for (int v = 0; v < virtualNodesPerNode; v++) {
                    ring.put(fnv1a32(node + "#" + v), node);
                }
            }
            // SOLUTION-END
        }

        String routeNode(String key) {
            // SOLUTION-BEGIN throw B1
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("key must be non-blank");
            }
            if (ring.isEmpty()) {
                throw new IllegalStateException("Hash ring has no nodes");
            }
            int hash = fnv1a32(key);
            Map.Entry<Integer, String> entry = ring.ceilingEntry(hash);
            return entry != null ? entry.getValue() : ring.firstEntry().getValue();
            // SOLUTION-END
        }

        void removeNode(String node) {
            // SOLUTION-BEGIN throw B1
            if (node == null || node.isBlank()) {
                throw new IllegalArgumentException("node must be non-blank");
            }
            if (!activeNodes.remove(node)) {
                return;
            }
            for (int v = 0; v < virtualNodesPerNode; v++) {
                ring.remove(fnv1a32(node + "#" + v), node);
            }
            // SOLUTION-END
        }

        static int fnv1a32(String input) {
            // SOLUTION-BEGIN throw B1
            Objects.requireNonNull(input, "input");
            int hash = 0x811c9dc5;
            for (byte b : input.getBytes(StandardCharsets.UTF_8)) {
                hash ^= (b & 0xff);
                hash *= 0x01000193;
            }
            return hash;
            // SOLUTION-END
        }
    }

    static String twoInstanceFailureTemplate() {
        return "Instance A failure:\nInstance B behavior:\nSession state:\n"
                + "Database pool/quota:\nDownstream capacity budget:\n"
                + "First bottleneck to measure:\nEvidence before adding instances:\n";
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Request kế tiếp có thể đến instance không giữ session nên mất state hoặc người dùng không nhất quán.
 * Chuyển state sang nơi dùng chung phù hợp; affinity chỉ giữ routing và không chịu được mọi failure.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Sticky session giảm đổi instance giữa request khi instance còn sống; nó không chia sẻ hay bảo vệ state.
 * Instance chết/rebalance vẫn mất affinity; state cần nơi bền vững/chia sẻ theo requirement.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Mỗi instance có pool riêng; tổng connection/concurrency tăng theo instance và có thể vượt DB quota.
 * Thêm app capacity khi DB đang bão hòa khuếch đại contention, query load và latency.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * DB connections/query rate, cache, payment/downstream quota, thread/queue và bandwidth cần budget tổng.
 * Giới hạn per-instance phải phù hợp số replica dự kiến và tổng quota; theo dõi saturation thực tế.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Đo khi chưa rõ app hay dependency là bottleneck, hoặc cần biết giới hạn hiện tại trước scale.
 * So throughput, latency/error, CPU và DB pool wait/quota trong cùng workload; không coi thêm instance là bằng chứng.
 * SOLUTION-END
 */
