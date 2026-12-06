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

    static final Integer Q3_TEN_INSTANCES_POOL_20_TOTAL_CONNS = null;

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
        throw new UnsupportedOperationException("TODO B1");
    }

    static final class ConsistentHashRing {

        private final TreeMap<Integer, String> ring;
        private final int virtualNodesPerNode;
        private final Set<String> activeNodes;

        ConsistentHashRing(List<String> nodes, int virtualNodesPerNode) {
            throw new UnsupportedOperationException("TODO B1");
        }

        String routeNode(String key) {
            throw new UnsupportedOperationException("TODO B1");
        }

        void removeNode(String node) {
            throw new UnsupportedOperationException("TODO B1");
        }

        static int fnv1a32(String input) {
            throw new UnsupportedOperationException("TODO B1");
        }
    }

    static String twoInstanceFailureTemplate() {
        return "Instance A failure:\nInstance B behavior:\nSession state:\n"
                + "Database pool/quota:\nDownstream capacity budget:\n"
                + "First bottleneck to measure:\nEvidence before adding instances:\n";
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

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
