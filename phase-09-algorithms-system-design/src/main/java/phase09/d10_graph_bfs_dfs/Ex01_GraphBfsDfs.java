package phase09.d10_graph_bfs_dfs;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Graph: BFS, DFS và đường đi.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 10 (Graph: BFS, DFS và đường đi), câu 1–5.
 * Cần làm trước: mục 6 (Stack, Queue và Deque), mục 9 (Heap và Top-K).
 * Cách làm: trả lời từng câu, điền hằng số dự đoán, cài đặt code và chạy test trong
 * {@code Ex01_GraphBfsDfsTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [TỰ TRẢ LỜI] Vì sao BFS cho shortest path trên graph không trọng số?
 *   Bắt đầu   : viết ANSWER Q1; xét thứ tự duyệt theo từng lớp.
 *   Tra cứu   : BFS và khoảng cách theo số cạnh.
 *   Hoàn thành khi: ANSWER Q1 giải thích lần đầu gặp node là khoảng cách ngắn nhất.
 * <p>
 * Q2 [DỰ ĐOÁN] BFS có giải đúng shortest path với trọng số khác nhau không?
 *   Bắt đầu   : xét đồ thị có hướng trọng số: cạnh {@code 0 -> 2} (1 cạnh, trọng số {@code 10})
 *               và đường {@code 0 -> 1 -> 2} (2 cạnh, trọng số {@code 1 + 1 = 2}).
 *               Điền {@code Q2_BFS_PICKED_PATH_WEIGHT} (tổng trọng số của đường ít cạnh nhất mà BFS chọn)
 *               và {@code Q2_TRUE_SHORTEST_WEIGHT} (tổng trọng số nhỏ nhất thực sự), cùng ANSWER Q2.
 *   Kiểm chứng: chạy {@code q02_bfsCounterexampleOnWeightedGraph}.
 *   Hoàn thành khi: test q02 xanh và ANSWER Q2 phân biệt số cạnh với tổng trọng số.
 * <p>
 * Q3 [CODE] Làm sao phát hiện cycle trong directed graph khác với undirected graph?
 *   Bắt đầu   : cài đặt {@code hasDirectedCycle(Graph graph)} bằng thuật toán không đệ quy
 *               (Kahn in-degree topological sort hoặc 3-color iterative DFS) để đồ thị sâu không tràn stack,
 *               và viết ANSWER Q3 ở cuối file.
 *   Kiểm chứng: chạy {@code q03_*}; chú ý phân biệt diamond DAG {@code 1->2, 1->3, 2->4, 3->4} (không cycle)
 *               với cycle thật {@code 1->2->3->1} hoặc self-loop {@code 1->1}.
 *   Hoàn thành khi: mọi test q03 xanh và ANSWER Q3 phân biệt node đang active/in-degree với visited ở undirected.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Vì sao cần khởi động traversal từ mọi node chưa thăm?
 *   Bắt đầu   : viết ANSWER Q4; xét graph disconnected.
 *   Tra cứu   : connected components.
 *   Hoàn thành khi: ANSWER Q4 giải thích node không thể tới từ component đã duyệt.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Dijkstra cần điều kiện gì về trọng số?
 *   Bắt đầu   : viết ANSWER Q5; kiểm tra trọng số âm.
 *   Tra cứu   : greedy relaxation.
 *   Hoàn thành khi: ANSWER Q5 nêu trọng số không âm.
 * <p>
 * B1 [CODE] Hoàn thiện validation phòng thủ trong {@code Graph}, {@code componentCount} và {@code shortestPath}.
 */
class Ex01_GraphBfsDfs {

    // Q2 — phản ví dụ đồ thị có trọng số: 0->2 (weight 10) vs 0->1->2 (weights 1 + 1 = 2)
    static final Integer Q2_BFS_PICKED_PATH_WEIGHT = 10; // SOLUTION-VALUE
    static final Integer Q2_TRUE_SHORTEST_WEIGHT = 2; // SOLUTION-VALUE

    /**
     * Biểu diễn đồ thị bất biến với danh sách kề.
     * <p>
     * Compact constructor sao chép sâu và đóng băng {@code vertices} và {@code edges}:
     * thay đổi collection nguồn sau khi khởi tạo không ảnh hưởng tới {@code Graph}, và các collection
     * trả về từ accessor ném {@code UnsupportedOperationException} nếu bị sửa đổi.
     *
     * @param vertices tập đỉnh khác {@code null}, không chứa phần tử {@code null}
     * @param edges ánh xạ đỉnh nguồn tới danh sách đỉnh kề, khác {@code null}; mọi key, danh sách kề
     *     và phần tử trong danh sách kề phải khác {@code null}; mọi đầu mút cạnh phải nằm trong {@code vertices}
     * @param directed {@code true} nếu là đồ thị có hướng, {@code false} nếu vô hướng
     * @throws NullPointerException nếu {@code vertices == null}, {@code edges == null}, hoặc {@code vertices}/danh sách kề chứa {@code null}
     * @throws IllegalArgumentException nếu key/value trong {@code edges} là {@code null} hoặc có đầu mút không thuộc {@code vertices}
     */
    record Graph(Set<Integer> vertices, Map<Integer, List<Integer>> edges, boolean directed) {
        Graph {
            // SOLUTION-BEGIN throw B1
            if (vertices == null || edges == null) throw new NullPointerException();
            vertices = Set.copyOf(vertices);
            Map<Integer, List<Integer>> copied = new HashMap<>();
            for (var entry : edges.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    throw new IllegalArgumentException("edge source and adjacency list must be non-null");
                }
                copied.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
            edges = Map.copyOf(copied);
            for (var entry : edges.entrySet()) {
                if (!vertices.contains(entry.getKey()) || !vertices.containsAll(entry.getValue())) {
                    throw new IllegalArgumentException("edge endpoints must be declared vertices");
                }
            }
            // SOLUTION-END
        }
    }

    /**
     * Đếm số thành phần liên thông của đồ thị.
     * <p>
     * Mọi cạnh được xem như đối xứng (tức tính thành phần liên thông yếu nếu {@code graph.directed() == true}).
     * Đỉnh cô lập tính 1 thành phần; self-loop không tạo thêm thành phần mới; đồ thị rỗng trả về {@code 0}.
     *
     * @param graph đồ thị đầu vào khác {@code null}
     * @return số thành phần liên thông ({@code 0} nếu {@code graph.vertices().isEmpty()})
     * @throws NullPointerException nếu {@code graph == null}
     */
    static int componentCount(Graph graph) {
        // SOLUTION-BEGIN throw B1
        if (graph == null) throw new NullPointerException("graph");
        Map<Integer, List<Integer>> undirected = new HashMap<>();
        graph.vertices().forEach(vertex -> undirected.put(vertex, new ArrayList<>()));
        graph.edges().forEach((source, neighbors) -> neighbors.forEach(destination -> {
            undirected.get(source).add(destination);
            undirected.get(destination).add(source);
        }));
        Set<Integer> visited = new HashSet<>();
        int count = 0;
        for (int start : graph.vertices()) {
            if (!visited.add(start)) continue;
            count++;
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(start);
            while (!queue.isEmpty()) {
                for (int neighbor : undirected.get(queue.remove())) {
                    if (visited.add(neighbor)) queue.add(neighbor);
                }
            }
        }
        return count;
        // SOLUTION-END
    }

    /**
     * Tìm độ dài đường đi ngắn nhất theo số cạnh giữa {@code start} và {@code end} bằng BFS
     * trên đồ thị vô hướng, không trọng số.
     *
     * @param graph đồ thị vô hướng ({@code graph.directed() == false}), khác {@code null}
     * @param start đỉnh bắt đầu phải thuộc {@code graph.vertices()}
     * @param end đỉnh đích phải thuộc {@code graph.vertices()}
     * @return {@code 0} nếu {@code start == end}; số cạnh ngắn nhất nếu đi tới được; {@code -1} nếu không tới được
     * @throws NullPointerException nếu {@code graph == null}
     * @throws IllegalArgumentException nếu {@code graph.directed() == true} hoặc {@code start}/{@code end} không thuộc {@code graph.vertices()}
     */
    static int shortestPath(Graph graph, int start, int end) {
        // SOLUTION-BEGIN throw B1
        if (graph == null) throw new NullPointerException("graph");
        if (graph.directed()) throw new IllegalArgumentException("shortestPath requires an undirected graph");
        if (!graph.vertices().contains(start) || !graph.vertices().contains(end)) {
            throw new IllegalArgumentException("start and end must be declared vertices");
        }
        Map<Integer, List<Integer>> undirected = new HashMap<>();
        graph.vertices().forEach(vertex -> undirected.put(vertex, new ArrayList<>()));
        graph.edges().forEach((source, neighbors) -> neighbors.forEach(destination -> {
            undirected.get(source).add(destination);
            undirected.get(destination).add(source);
        }));
        Map<Integer, Integer> distances = new HashMap<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        distances.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty()) {
            int current = queue.remove();
            if (current == end) return distances.get(current);
            for (int neighbor : undirected.get(current)) {
                if (distances.putIfAbsent(neighbor, distances.get(current) + 1) == null) queue.add(neighbor);
            }
        }
        return -1;
        // SOLUTION-END
    }

    /**
     * Kiểm tra đồ thị có hướng có chứa chu trình (bao gồm self-loop) hay không.
     * <p>
     * Dùng thuật toán iterative (Kahn in-degree topological sort với {@code ArrayDeque}) nên hỗ trợ
     * đồ thị sâu {@code >= 20_000} đỉnh mà không tràn call stack. Đồ thị dạng diamond DAG vẫn trả về {@code false}.
     *
     * @param graph đồ thị có hướng ({@code graph.directed() == true}), khác {@code null}
     * @return {@code true} nếu tồn tại ít nhất một cycle hoặc self-loop; {@code false} nếu là DAG (hoặc rỗng)
     * @throws NullPointerException nếu {@code graph == null}
     * @throws IllegalArgumentException nếu {@code graph.directed() == false}
     */
    static boolean hasDirectedCycle(Graph graph) {
        // SOLUTION-BEGIN throw Q3
        Objects.requireNonNull(graph, "graph");
        if (!graph.directed()) {
            throw new IllegalArgumentException("hasDirectedCycle requires a directed graph");
        }
        Map<Integer, Integer> inDegree = new HashMap<>();
        for (int vertex : graph.vertices()) {
            inDegree.put(vertex, 0);
        }
        for (List<Integer> neighbors : graph.edges().values()) {
            for (int target : neighbors) {
                inDegree.merge(target, 1, Integer::sum);
            }
        }
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (Map.Entry<Integer, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.addLast(entry.getKey());
            }
        }
        int processed = 0;
        while (!queue.isEmpty()) {
            int current = queue.removeFirst();
            processed++;
            for (int neighbor : graph.edges().getOrDefault(current, List.of())) {
                int remaining = inDegree.get(neighbor) - 1;
                inDegree.put(neighbor, remaining);
                if (remaining == 0) {
                    queue.addLast(neighbor);
                }
            }
        }
        return processed != graph.vertices().size();
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * BFS duyệt các node theo lớp khoảng cách tính bằng số cạnh từ nguồn.
 * Vì mọi cạnh có cùng trọng số đơn vị, lần đầu thăm node đã cho đường đi ít cạnh nhất.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Không. BFS tối thiểu số cạnh nên với 0->2 (weight 10) và 0->1->2 (weight 1+1=2),
 * BFS chọn 0->2 vì chỉ có 1 cạnh (tổng trọng số 10), bỏ qua đường tối ưu thực sự trọng số 2.
 * Với trọng số không âm khác nhau, dùng Dijkstra thay vì BFS.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Directed graph không thể chỉ kiểm tra "đã visited" vì một node ở diamond DAG (1->2, 1->3, 2->4, 3->4)
 * có thể được thăm lại từ nhánh khác mà không tạo cycle.
 * Cần phân biệt node đang ở trạng thái VISITING trên stack hiện tại (3-color DFS) hoặc dùng Kahn in-degree:
 * nếu vẫn còn đỉnh không bao giờ giảm in-degree về 0 thì tồn tại cycle.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Một traversal chỉ tới được các node trong component của node bắt đầu.
 * Lặp qua mọi node chưa thăm bảo đảm xử lý cả component disconnected và đếm đủ chúng.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Dijkstra cần trọng số cạnh không âm để node có khoảng cách nhỏ nhất được chốt an toàn.
 * Cạnh âm có thể làm giảm đường đi sau khi node đã bị chốt nên vi phạm greedy invariant.
 * SOLUTION-END
 */
