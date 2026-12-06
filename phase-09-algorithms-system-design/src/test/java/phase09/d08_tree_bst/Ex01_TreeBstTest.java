package phase09.d08_tree_bst;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_TreeBstTest {

    @Test
    @DisplayName("Q3 dự đoán: chiều cao theo cạnh và số lần so sánh khi chèn [1,2,3,4,5] vào BST không cân bằng")
    void q03_skewedBstHeightAndComparisons() {
        Ex01_TreeBst.Node root = new Ex01_TreeBst.Node(1);
        Ex01_TreeBst.Node curr = root;
        for (int v = 2; v <= 5; v++) {
            curr.right = new Ex01_TreeBst.Node(v);
            curr = curr.right;
        }
        int edges = 0;
        int comparisons = 0;
        Ex01_TreeBst.Node probe = root;
        while (probe != null) {
            comparisons++;
            if (probe.value == 5) break;
            edges++;
            probe = probe.right;
        }
        assertPrediction("Q3_SKEWED_BST_HEIGHT_EDGES",
                edges, Ex01_TreeBst.Q3_SKEWED_BST_HEIGHT_EDGES,
                "5 node nối thẳng thành 1 nhánh có 4 cạnh nối từ root (1) tới leaf (5).");
        assertPrediction("Q3_SKEWED_BST_COMPARISONS_TO_FIND_5",
                comparisons, Ex01_TreeBst.Q3_SKEWED_BST_COMPARISONS_TO_FIND_5,
                "Tìm 5 phải đi qua lần lượt 1, 2, 3, 4, 5 nên cần 5 lần so sánh.");
    }

    @Test
    @DisplayName("Q5 dự đoán: min-heap [1, 3, 2] có phải BST hợp lệ không")
    void q05_minHeapIsNotValidBst() {
        assertPrediction("Q5_MIN_HEAP_IS_VALID_BST",
                false, Ex01_TreeBst.Q5_MIN_HEAP_IS_VALID_BST,
                "Trong min-heap [1, 3, 2], con trái = 3 > root = 1 nên vi phạm left < root < right.");
    }

    @Test
    @DisplayName("B1 inorder iterative trả thứ tự trái-gốc-phải, List bất biến và xử lý null")
    void b01_inorderOrderImmutabilityAndNull() {
        Ex01_TreeBst.Node root = new Ex01_TreeBst.Node(4);
        root.left = new Ex01_TreeBst.Node(2);
        root.right = new Ex01_TreeBst.Node(7);
        root.left.left = new Ex01_TreeBst.Node(1);
        root.left.right = new Ex01_TreeBst.Node(3);

        List<Integer> result = Ex01_TreeBst.inorder(root);
        assertEquals(List.of(1, 2, 3, 4, 7), result);
        assertEquals(List.of(), Ex01_TreeBst.inorder(null));
        assertThrows(UnsupportedOperationException.class, () -> result.add(8));
    }

    @Test
    @DisplayName("B1 isBst và inorder xử lý cây rỗng, trùng khóa, giá trị int biên, min-heap và cycle/DAG")
    void b01_isBstBoundariesDuplicatesAndCycles() {
        assertTrue(Ex01_TreeBst.isBst(null));
        Ex01_TreeBst.Node extremes = new Ex01_TreeBst.Node(0);
        extremes.left = new Ex01_TreeBst.Node(Integer.MIN_VALUE);
        extremes.right = new Ex01_TreeBst.Node(Integer.MAX_VALUE);
        assertTrue(Ex01_TreeBst.isBst(extremes));
        assertEquals(List.of(Integer.MIN_VALUE, 0, Integer.MAX_VALUE), Ex01_TreeBst.inorder(extremes));

        Ex01_TreeBst.Node duplicate = new Ex01_TreeBst.Node(2);
        duplicate.left = new Ex01_TreeBst.Node(2);
        assertFalse(Ex01_TreeBst.isBst(duplicate));

        Ex01_TreeBst.Node invalidSubtree = new Ex01_TreeBst.Node(10);
        invalidSubtree.left = new Ex01_TreeBst.Node(5);
        invalidSubtree.left.right = new Ex01_TreeBst.Node(12);
        assertFalse(Ex01_TreeBst.isBst(invalidSubtree));

        Ex01_TreeBst.Node minHeap = new Ex01_TreeBst.Node(1);
        minHeap.left = new Ex01_TreeBst.Node(3);
        minHeap.right = new Ex01_TreeBst.Node(2);
        assertFalse(Ex01_TreeBst.isBst(minHeap));

        Ex01_TreeBst.Node sharedChild = new Ex01_TreeBst.Node(3);
        Ex01_TreeBst.Node dag = new Ex01_TreeBst.Node(5);
        dag.left = sharedChild;
        dag.right = sharedChild;
        assertFalse(Ex01_TreeBst.isBst(dag));
        assertThrows(IllegalArgumentException.class, () -> Ex01_TreeBst.inorder(dag));

        Ex01_TreeBst.Node cyclic = new Ex01_TreeBst.Node(1);
        cyclic.left = cyclic;
        assertFalse(Ex01_TreeBst.isBst(cyclic));
        assertThrows(IllegalArgumentException.class, () -> Ex01_TreeBst.inorder(cyclic));
    }

    @Test
    @DisplayName("B1 traversal iterative xử lý cây lệch sâu hai mươi nghìn node")
    void b01_deepSkewedTreeTwentyThousandNodes() {
        int size = 20_000;
        Ex01_TreeBst.Node root = new Ex01_TreeBst.Node(size - 1);
        Ex01_TreeBst.Node current = root;
        for (int value = size - 2; value >= 0; value--) {
            current.left = new Ex01_TreeBst.Node(value);
            current = current.left;
        }
        List<Integer> expected = new ArrayList<>(size);
        for (int value = 0; value < size; value++) {
            expected.add(value);
        }
        assertEquals(expected, Ex01_TreeBst.inorder(root));
        assertTrue(Ex01_TreeBst.isBst(root));
    }
}
