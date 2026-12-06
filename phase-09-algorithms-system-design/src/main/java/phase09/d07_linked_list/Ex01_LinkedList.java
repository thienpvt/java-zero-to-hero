package phase09.d07_linked_list;

/**
 * Linked List.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 7 (Linked List), câu 1–5.
 * Cần làm trước: mục 2 (Array và String), mục 6 (Stack, Queue và Deque).
 * Cách làm: điền hằng số dự đoán, cài đặt TODO, trả lời từng câu trong ANSWER tương ứng; chạy toàn bộ test trong Ex01_LinkedListTest.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Chèn O(1) trong linked list có bao gồm chi phí tìm vị trí không?
 *   Bắt đầu   : viết ANSWER Q1; tách tìm node khỏi cập nhật liên kết.
 *   Tra cứu   : truy cập theo index của linked list.
 *   Hoàn thành khi: ANSWER Q1 phân biệt tìm vị trí với thay đổi liên kết.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Fast/slow pointer phát hiện cycle dựa trên lý do gì?
 *   Bắt đầu   : lần theo {@code n0 -> n1 -> n2 -> n3 -> n1} khi {@code slow} đi 1 bước, {@code fast} đi 2 bước từ {@code n0}.
 *               Điền chỉ số node nơi {@code slow == fast} lần đầu ({@code Q2_FLOYD_MEETING_INDEX})
 *               và chỉ số node entry của cycle ({@code Q2_FLOYD_ENTRY_INDEX}).
 *   Tra cứu   : Floyd cycle detection (pha 1 tìm điểm gặp, pha 2 tìm entry).
 *   Hoàn thành khi: test q02_* xanh; giải thích được vì sao điểm gặp đầu tiên không nhất thiết là entry của cycle.
 * <p>
 * Q3 [CODE + TỰ TRẢ LỜI] Dummy node giảm trường hợp biên nào?
 *   Bắt đầu   : cài đặt {@link #removeAllOccurrences(Node, int)} bằng dummy/sentinel node đứng trước {@code head}.
 *   Tra cứu   : xóa các node liên tiếp ở ngay đầu danh sách và khi toàn bộ danh sách bị xóa.
 *   Hoàn thành khi: test q03_* xanh; nêu được cách dummy node thống nhất xử lý {@code head}.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Vì sao linked list thường kém cache locality hơn array?
 *   Bắt đầu   : viết ANSWER Q4; so sánh vùng nhớ liên tục với node phân tán.
 *   Tra cứu   : cache line và con trỏ next.
 *   Hoàn thành khi: ANSWER Q4 liên hệ truy cập con trỏ với cache miss.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Khi nào dùng collection chuẩn thay vì tự cài linked list?
 *   Bắt đầu   : viết ANSWER Q5; xét nhu cầu API và quyền kiểm soát node.
 *   Tra cứu   : Java Collections Framework.
 *   Hoàn thành khi: ANSWER Q5 nêu lợi ích bảo trì và trường hợp cần cấu trúc tùy chỉnh.
 * <p>
 * B1 [CODE]: cài {@link #reverse(Node)} và {@link #cycleEntry(Node)}; chạy test b01_*.
 */
class Ex01_LinkedList {

    // Q2 — kịch bản: danh sách 4 node chỉ số 0..3 với n0 -> n1 -> n2 -> n3 -> n1.
    // Bắt đầu từ n0, slow đi 1 bước/vòng, fast đi 2 bước/vòng.
    // Dự đoán chỉ số node gặp nhau đầu tiên (pha 1) và chỉ số cycle entry (pha 2).
    static final Integer Q2_FLOYD_MEETING_INDEX = 3; // SOLUTION-VALUE
    static final Integer Q2_FLOYD_ENTRY_INDEX = 1; // SOLUTION-VALUE

    static final class Node {
        final int value;
        Node next;

        Node(int value) {
            this.value = value;
        }
    }

    /**
     * Xóa mọi {@link Node} có {@code value == target} khỏi danh sách bằng dummy/sentinel node,
     * giữ nguyên tham chiếu các {@code Node} còn lại theo đúng thứ tự.
     * Nếu danh sách có cycle, phải phát hiện trước và ném {@link IllegalArgumentException}
     * mà không làm thay đổi bất kỳ con trỏ {@code next} nào.
     *
     * @return head mới của danh sách, hoặc {@code null} nếu danh sách rỗng hoặc mọi node đều bị xóa
     * @throws IllegalArgumentException nếu danh sách chứa cycle
     */
    static Node removeAllOccurrences(Node head, int target) {
        // SOLUTION-BEGIN throw Q3
        if (cycleEntry(head) != null) throw new IllegalArgumentException("cannot remove from a cyclic list");
        Node dummy = new Node(0);
        dummy.next = head;
        Node prev = dummy;
        while (prev.next != null) {
            if (prev.next.value == target) {
                prev.next = prev.next.next;
            } else {
                prev = prev.next;
            }
        }
        return dummy.next;
        // SOLUTION-END
    }

    /**
     * Đảo ngược tại chỗ danh sách liên kết đơn không cycle, bảo toàn tham chiếu từng đối tượng {@link Node}
     * ({@code null -> null}). Phải kiểm tra cycle trước và ném {@link IllegalArgumentException}
     * TRƯỚC KHI thay đổi bất kỳ con trỏ {@code next} nào.
     *
     * @throws IllegalArgumentException nếu danh sách có cycle
     */
    static Node reverse(Node head) {
        // SOLUTION-BEGIN throw B1
        if (cycleEntry(head) != null) throw new IllegalArgumentException("cannot reverse a cyclic list");
        Node previous = null;
        Node current = head;
        while (current != null) {
            Node next = current.next;
            current.next = previous;
            previous = current;
            current = next;
        }
        return previous;
        // SOLUTION-END
    }

    /**
     * Tìm node bắt đầu của cycle bằng thuật toán Floyd rùa và thỏ, trả về đúng đối tượng {@link Node}
     * theo tham chiếu ({@code ==}), hoặc {@code null} nếu {@code head == null} hoặc danh sách không có cycle.
     */
    static Node cycleEntry(Node head) {
        // SOLUTION-BEGIN throw B1
        Node slow = head, fast = head;
        do {
            if (fast == null || fast.next == null) return null;
            slow = slow.next;
            fast = fast.next.next;
        } while (slow != fast);
        Node fromHead = head;
        while (fromHead != slow) {
            fromHead = fromHead.next;
            slow = slow.next;
        }
        return fromHead;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Cập nhật liên kết có thể là O(1) khi đã có node cần thiết.
 * Tìm node theo vị trí thường tốn O(n), nên chi phí tìm kiếm không nằm trong nhận xét O(1) của thao tác chèn.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Trong cycle, fast tiến hai bước còn slow tiến một bước mỗi vòng, nên khoảng cách tương đối thay đổi một đơn vị.
 * Khoảng cách đó xét modulo độ dài cycle nên cuối cùng bằng không; hai con trỏ gặp nhau tại một node trong cycle (không nhất thiết là entry).
 * Sau đó đặt một con trỏ về head rồi cùng tiến một bước mỗi vòng sẽ gặp nhau đúng tại entry.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Dummy node đứng trước head thật, nhờ đó thao tác đầu danh sách cũng có node predecessor.
 * Cùng một cách cập nhật liên kết có thể dùng cho head và các vị trí khác, giảm nhánh xử lý riêng.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Array thường lưu phần tử liền nhau, còn linked list phải theo con trỏ next tới node có thể nằm xa trong bộ nhớ.
 * Truy cập tuần tự vì thế dễ bỏ lỡ cache line hơn và cần nhiều lần phụ thuộc vào việc đọc con trỏ.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Dùng collection chuẩn khi API thông thường đủ dùng để giảm mã tự quản lý và lỗi biên.
 * Tự cài linked list khi cần kiểm soát node hoặc invariant đặc thù mà collection chuẩn không biểu đạt được.
 * SOLUTION-END
 */
