package phase09.d10_graph_bfs_dfs;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_GraphBfsDfsTest {

    @Test
    @DisplayName("Q2 dự đoán: BFS chọn đường 1 cạnh trọng số 10 thay vì đường 2 cạnh tổng trọng số 2")
    void q02_bfsCounterexampleOnWeightedGraph() {
        record WeightedEdge(int to, int weight) {
        }
        Map<Integer, List<WeightedEdge>> weighted = Map.of(
                0, List.of(new WeightedEdge(2, 10), new WeightedEdge(1, 1)),
                1, List.of(new WeightedEdge(2, 1)),
                2, List.of()
        );
        // BFS chỉ tính theo số cạnh (1 cạnh: 0 -> 2)
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        Map<Integer, Integer> pathWeightOnFirstVisit = new HashMap<>();
        queue.add(0);
        pathWeightOnFirstVisit.put(0, 0);
        while (!queue.isEmpty()) {
            int cur = queue.remove();
            for (WeightedEdge edge : weighted.get(cur)) {
                if (!pathWeightOnFirstVisit.containsKey(edge.to())) {
                    pathWeightOnFirstVisit.put(edge.to(), pathWeightOnFirstVisit.get(cur) + edge.weight());
                    queue.add(edge.to());
                }
            }
        }
        int bfsWeight = pathWeightOnFirstVisit.get(2);
        int trueShortest = Math.min(10, 1 + 1);
        assertPrediction("Q2_BFS_PICKED_PATH_WEIGHT",
                bfsWeight, Ex01_GraphBfsDfs.Q2_BFS_PICKED_PATH_WEIGHT,
                "BFS thăm đỉnh 2 ngay ở lớp khoảng cách 1 cạnh theo cạnh 0->2 có trọng số 10.");
        assertPrediction("Q2_TRUE_SHORTEST_WEIGHT",
                trueShortest, Ex01_GraphBfsDfs.Q2_TRUE_SHORTEST_WEIGHT,
                "Đường đi 0 -> 1 -> 2 tuy 2 cạnh nhưng tổng trọng số chỉ là 1 + 1 = 2.");
    }

    @Test
    @DisplayName("Q3 hasDirectedCycle: phân biệt diamond DAG với cycle, self-loop và đồ thị sâu")
    void q03_hasDirectedCycleDagCycleSelfLoopAndDeepGraph() {
        var diamondDag = new Ex01_GraphBfsDfs.Graph(
                Set.of(1, 2, 3, 4),
                Map.of(1, List.of(2, 3), 2, List.of(4), 3, List.of(4)),
                true);
        assertFalse(Ex01_GraphBfsDfs.hasDirectedCycle(diamondDag));

        var emptyDirected = new Ex01_GraphBfsDfs.Graph(Set.of(), Map.of(), true);
        assertFalse(Ex01_GraphBfsDfs.hasDirectedCycle(emptyDirected));

        var threeCycle = new Ex01_GraphBfsDfs.Graph(
                Set.of(1, 2, 3),
                Map.of(1, List.of(2), 2, List.of(3), 3, List.of(1)),
                true);
        assertTrue(Ex01_GraphBfsDfs.hasDirectedCycle(threeCycle));

        var selfLoop = new Ex01_GraphBfsDfs.Graph(
                Set.of(1, 2),
                Map.of(1, List.of(1), 2, List.of()),
                true);
        assertTrue(Ex01_GraphBfsDfs.hasDirectedCycle(selfLoop));

        int n = 20_000;
        Set<Integer> vertices = new HashSet<>(n);
        Map<Integer, List<Integer>> edges = new HashMap<>(n);
        for (int i = 0; i < n; i++) {
            vertices.add(i);
            if (i + 1 < n) {
                edges.put(i, List.of(i + 1));
            }
        }
        var deepDag = new Ex01_GraphBfsDfs.Graph(vertices, edges, true);
        assertFalse(Ex01_GraphBfsDfs.hasDirectedCycle(deepDag));

        var undirected = new Ex01_GraphBfsDfs.Graph(Set.of(1, 2), Map.of(1, List.of(2)), false);
        assertThrows(NullPointerException.class, () -> Ex01_GraphBfsDfs.hasDirectedCycle(null));
        assertThrows(IllegalArgumentException.class, () -> Ex01_GraphBfsDfs.hasDirectedCycle(undirected));
    }

    @Test
    @DisplayName("B1 componentCount: đếm đúng đồ thị rỗng, cô lập, self-loop và weak components")
    void b01_countsUndirectedComponentsIncludingIsolatesAndSelfLoops() {
        var graph = new Ex01_GraphBfsDfs.Graph(Set.of(1, 2, 3, 4),
                Map.of(1, List.of(2, 1)), false);
        assertEquals(3, Ex01_GraphBfsDfs.componentCount(graph));
        assertEquals(0, Ex01_GraphBfsDfs.componentCount(
                new Ex01_GraphBfsDfs.Graph(Set.of(), Map.of(), false)));
        assertEquals(1, Ex01_GraphBfsDfs.componentCount(
                new Ex01_GraphBfsDfs.Graph(Set.of(8), Map.of(), false)));
        var directedWeak = new Ex01_GraphBfsDfs.Graph(Set.of(1, 2, 3), Map.of(1, List.of(2)), true);
        assertEquals(2, Ex01_GraphBfsDfs.componentCount(directedWeak));
        assertThrows(NullPointerException.class, () -> Ex01_GraphBfsDfs.componentCount(null));
    }

    @Test
    @DisplayName("B1 shortestPath: xử lý đường đi ngắn nhất, không tới được, cùng đỉnh và validation")
    void b01_shortestPathHandlesDisconnectedAndSameVertex() {
        var graph = new Ex01_GraphBfsDfs.Graph(Set.of(1, 2, 3, 4),
                Map.of(1, List.of(2), 2, List.of(1, 3), 3, List.of(2)), false);
        assertEquals(2, Ex01_GraphBfsDfs.shortestPath(graph, 1, 3));
        assertEquals(-1, Ex01_GraphBfsDfs.shortestPath(graph, 1, 4));
        assertEquals(0, Ex01_GraphBfsDfs.shortestPath(graph, 2, 2));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_GraphBfsDfs.shortestPath(graph, 1, 99));
        var directed = new Ex01_GraphBfsDfs.Graph(Set.of(1, 2), Map.of(1, List.of(2)), true);
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_GraphBfsDfs.shortestPath(directed, 1, 2));
        assertThrows(NullPointerException.class,
                () -> Ex01_GraphBfsDfs.shortestPath(null, 1, 2));
    }

    @Test
    @DisplayName("B1 Graph record: sao chép sâu bất biến và từ chối endpoint chưa khai báo")
    void b01_graphDeepCopiesInputsAndRejectsUndeclaredEndpoints() {
        Set<Integer> vertices = new HashSet<>(Set.of(1, 2));
        List<Integer> neighbors = new ArrayList<>(List.of(2));
        Map<Integer, List<Integer>> edges = new HashMap<>();
        edges.put(1, neighbors);
        var graph = new Ex01_GraphBfsDfs.Graph(vertices, edges, false);
        vertices.clear();
        neighbors.clear();
        edges.clear();
        assertEquals(Set.of(1, 2), graph.vertices());
        assertEquals(Map.of(1, List.of(2)), graph.edges());
        assertEquals(1, Ex01_GraphBfsDfs.componentCount(graph));
        assertThrows(UnsupportedOperationException.class, () -> graph.vertices().clear());
        assertThrows(UnsupportedOperationException.class, () -> graph.edges().get(1).clear());
        assertThrows(IllegalArgumentException.class, () -> new Ex01_GraphBfsDfs.Graph(
                Set.of(1), Map.of(1, List.of(2)), false));
    }
}
