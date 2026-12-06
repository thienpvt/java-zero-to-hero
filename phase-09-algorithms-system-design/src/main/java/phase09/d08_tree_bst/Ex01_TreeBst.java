package phase09.d08_tree_bst;

import java.util.List;

/**
 * Tree và Binary Search Tree.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 8 (Tree và Binary Search Tree), câu 1–5.
 * Cần làm trước: mục 4 (Two Pointers và Sliding Window), mục 6 (Stack, Queue và Deque).
 * Cách làm: trả lời từng câu, điền hằng số dự đoán, cài đặt phần code và chạy test trong
 * {@code Ex01_TreeBstTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [TỰ TRẢ LỜI] Inorder traversal của BST có đặc tính gì?
 *   Bắt đầu   : viết ANSWER Q1; theo thứ tự node trái, gốc, phải.
 *   Tra cứu   : invariant của BST.
 *   Hoàn thành khi: ANSWER Q1 nêu thứ tự giá trị thu được khi khóa không trùng.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Tại sao BST thường không đảm bảo O(log n)?
 *   Bắt đầu   : viết ANSWER Q2; xét node được chèn theo thứ tự tăng.
 *   Tra cứu   : chiều cao cây và chi phí tìm kiếm.
 *   Hoàn thành khi: ANSWER Q2 liên hệ chiều cao với thời gian thao tác.
 * <p>
 * Q3 [DỰ ĐOÁN] Cây lệch có chiều cao và chi phí tìm kiếm thế nào?
 *   Bắt đầu   : chèn lần lượt {@code [1, 2, 3, 4, 5]} vào BST không tự cân bằng;
 *               điền {@code Q3_SKEWED_BST_HEIGHT_EDGES} (chiều cao tính theo số cạnh từ root tới leaf)
 *               và {@code Q3_SKEWED_BST_COMPARISONS_TO_FIND_5} (số node phải so sánh để tìm thấy {@code 5}),
 *               cùng ANSWER Q3 ở cuối file.
 *   Kiểm chứng: chạy {@code q03_skewedBstHeightAndComparisons}.
 *   Hoàn thành khi: test q03 xanh và ANSWER Q3 nêu rõ chiều cao tuyến tính theo số node.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Khi nào traversal iterative an toàn hơn recursive?
 *   Bắt đầu   : viết ANSWER Q4; xét chiều sâu không kiểm soát.
 *   Tra cứu   : call stack và explicit stack.
 *   Hoàn thành khi: ANSWER Q4 giải thích cách tránh giới hạn call stack.
 * <p>
 * Q5 [DỰ ĐOÁN] Heap có thỏa tính chất BST không?
 *   Bắt đầu   : xét min-heap hợp lệ dạng mảng {@code [1, 3, 2]} (root {@code 1}, trái {@code 3}, phải {@code 2});
 *               điền {@code Q5_MIN_HEAP_IS_VALID_BST} và viết ANSWER Q5 ở cuối file.
 *   Kiểm chứng: chạy {@code q05_minHeapIsNotValidBst}.
 *   Hoàn thành khi: test q05 xanh và ANSWER Q5 phân biệt heap property với BST ordering.
 * <p>
 * B1 [CODE] Cài {@code inorder} iterative và {@code isBst} iterative theo đầy đủ contract trong Javadoc.
 */
class Ex01_TreeBst {

    // Q3 — chèn tuần tự [1, 2, 3, 4, 5] vào BST không cân bằng (tạo chuỗi lệch phải 1 -> 2 -> 3 -> 4 -> 5).
    static final Integer Q3_SKEWED_BST_HEIGHT_EDGES = 4; // SOLUTION-VALUE
    static final Integer Q3_SKEWED_BST_COMPARISONS_TO_FIND_5 = 5; // SOLUTION-VALUE

    // Q5 — min-heap hợp lệ [1, 3, 2] (root=1, left=3, right=2) có phải BST hợp lệ không?
    static final Boolean Q5_MIN_HEAP_IS_VALID_BST = false; // SOLUTION-VALUE

    static final class Node {
        final int value;
        Node left;
        Node right;

        Node(int value) {
            this.value = value;
        }
    }

    /**
     * Duyệt inorder (trái-gốc-phải) theo cách iterative dùng explicit stack ({@code ArrayDeque}).
     *
     * @param root node gốc, có thể {@code null}
     * @return {@code List<Integer>} bất biến chứa giá trị theo thứ tự inorder; trả về {@code List.of()}
     *     nếu {@code root == null}; hỗ trợ cây sâu {@code >= 20_000} node mà không tràn stack
     * @throws IllegalArgumentException nếu cấu trúc có cycle hoặc node được trỏ chung (DAG không phải tree)
     */
    static List<Integer> inorder(Node root) {
        // SOLUTION-BEGIN throw B1
        java.util.ArrayList<Integer> result = new java.util.ArrayList<>();
        java.util.ArrayDeque<Node> stack = new java.util.ArrayDeque<>();
        java.util.Set<Node> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        Node current = root;
        while (current != null || !stack.isEmpty()) {
            while (current != null) {
                if (!seen.add(current)) {
                    throw new IllegalArgumentException("input must be a tree");
                }
                stack.push(current);
                current = current.left;
            }
            current = stack.pop();
            result.add(current.value);
            current = current.right;
        }
        return List.copyOf(result);
        // SOLUTION-END
    }

    /**
     * Kiểm tra cây nhị phân có phải BST nghiêm ngặt ({@code left < node.value < right}) theo cách iterative.
     * <p>
     * Dùng cận kiểu {@code long} ({@code Long.MIN_VALUE..Long.MAX_VALUE}) nên {@code Integer.MIN_VALUE}
     * và {@code Integer.MAX_VALUE} vẫn hợp lệ ở root hoặc leaf. Hỗ trợ cây sâu {@code >= 20_000} node.
     *
     * @param root node gốc, có thể {@code null}
     * @return {@code true} nếu {@code root == null} hoặc mọi node thỏa BST nghiêm ngặt (không trùng khóa)
     *     và không có cycle/shared node; trả về {@code false} nếu vi phạm thứ tự, trùng giá trị,
     *     có cycle hoặc node trỏ chung (không ném exception)
     */
    static boolean isBst(Node root) {
        // SOLUTION-BEGIN throw B1
        record Entry(Node node, long minimum, long maximum) {
        }
        java.util.ArrayDeque<Entry> stack = new java.util.ArrayDeque<>();
        java.util.Set<Node> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        if (root != null) {
            stack.push(new Entry(root, Long.MIN_VALUE, Long.MAX_VALUE));
        }
        while (!stack.isEmpty()) {
            Entry entry = stack.pop();
            Node node = entry.node();
            if (!seen.add(node) || node.value <= entry.minimum() || node.value >= entry.maximum()) {
                return false;
            }
            if (node.right != null) {
                stack.push(new Entry(node.right, node.value, entry.maximum()));
            }
            if (node.left != null) {
                stack.push(new Entry(node.left, entry.minimum(), node.value));
            }
        }
        return true;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Với BST không có khóa trùng, mọi giá trị nhánh trái nhỏ hơn node và mọi giá trị nhánh phải lớn hơn node.
 * Inorder đi trái, thăm gốc, rồi đi phải nên tạo dãy tăng dần.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * BST không tự cân bằng có thể trở thành cây lệch khi thứ tự chèn không thuận lợi.
 * Khi đó chiều cao tăng tuyến tính theo số node và tìm kiếm có thể tốn O(n), không phải O(log n).
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Cây lệch có một node trên mỗi mức, nên với 5 node chiều cao theo số cạnh là 4 (5 node trên đường đi).
 * Tìm kiếm phần tử 5 ở cuối nhánh phải thăm và so sánh cả 5 node — chi phí O(n).
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Đệ quy dùng call stack nên cây sâu tùy ý có thể làm tràn stack.
 * Traversal iterative lưu node cần xử lý trong cấu trúc dữ liệu tường minh, tránh phụ thuộc độ sâu đệ quy.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Heap chỉ yêu cầu quan hệ thứ tự giữa cha và con, không sắp thứ tự trái với phải.
 * Min-heap [1, 3, 2] có con trái 3 > cha 1 nên vi phạm invariant BST (trái < cha < phải).
 * Vì vậy heap lấy cực trị hiệu quả nhưng không thay BST cho truy vấn tìm kiếm có thứ tự.
 * SOLUTION-END
 */
