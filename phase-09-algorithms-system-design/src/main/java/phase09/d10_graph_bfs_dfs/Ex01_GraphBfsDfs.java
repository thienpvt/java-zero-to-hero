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
    static final Integer Q2_BFS_PICKED_PATH_WEIGHT = null;
    static final Integer Q2_TRUE_SHORTEST_WEIGHT = null;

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
            throw new UnsupportedOperationException("TODO B1");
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
        throw new UnsupportedOperationException("TODO B1");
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
        throw new UnsupportedOperationException("TODO B1");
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
        throw new UnsupportedOperationException("TODO Q3");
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
