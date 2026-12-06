package phase09.d06_stack_queue_deque;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Objects;
import java.util.Queue;

/**
 * Stack, Queue và Deque.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 6 (Stack, Queue và Deque), câu 1–5.
 * Cần làm trước: mục 2 (Array và String), mục 4 (Two Pointers và Sliding Window).
 * Cách làm: điền hằng số dự đoán, cài đặt TODO, trả lời từng câu trong ANSWER tương ứng; chạy toàn bộ test trong Ex01_StackQueueDequeTest.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Bài toán nào tự nhiên dùng LIFO, bài toán nào dùng FIFO?
 *   Bắt đầu   : viết ANSWER Q1; so sánh undo với xử lý theo thứ tự đến.
 *   Tra cứu   : thứ tự lấy phần tử của stack và queue.
 *   Hoàn thành khi: ANSWER Q1 liên hệ đúng thứ tự xử lý với hai loại bài toán.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Vì sao `ArrayDeque` thường phù hợp hơn `Stack`?
 *   Bắt đầu   : viết ANSWER Q2; xét API và cấu trúc đồng bộ.
 *   Tra cứu   : Java Collections Framework.
 *   Hoàn thành khi: ANSWER Q2 nêu API hiện đại và lựa chọn cấu trúc theo yêu cầu đồng bộ.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE + TỰ TRẢ LỜI] Monotonic stack duy trì invariant gì?
 *   Bắt đầu   : điền {@code Q3_POP_COUNT_WHEN_4_ARRIVES} và {@code Q3_RESULT_AT_0_FOR_2_2_3},
 *               rồi cài đặt {@link #nextGreaterElements(int[])} bằng {@link ArrayDeque} giảm dần.
 *   Tra cứu   : điều kiện pop {@code nums[stack.peek()] < nums[i]} (lớn hơn hẳn).
 *   Hoàn thành khi: các test q03_* xanh; nêu được thứ tự đơn điệu của stack và lý do chỉ pop khi gặp phần tử lớn hơn hẳn.
 * <p>
 * Q4 [TỰ TRẢ LỜI] BFS cần queue để bảo đảm đặc tính nào?
 *   Bắt đầu   : viết ANSWER Q4; xét thứ tự xử lý theo từng lớp.
 *   Tra cứu   : shortest path trong graph không trọng số.
 *   Hoàn thành khi: ANSWER Q4 giải thích vì sao node gần hơn được xử lý trước.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Hành vi khi deque rỗng cần được thiết kế thế nào?
 *   Bắt đầu   : viết ANSWER Q5; phân biệt thao tác kiểm tra và lấy phần tử.
 *   Tra cứu   : cặp phương thức offer/poll và add/remove.
 *   Hoàn thành khi: ANSWER Q5 nêu rõ sentinel hoặc exception của API được chọn.
 * <p>
 * B1 [CODE]: cài {@link #balancedBrackets(String)} và {@link #shortestGridPath(char[][])}; chạy test b01_*.
 */
class Ex01_StackQueueDeque {

    // Q3 — kịch bản 1: duyệt {5, 3, 2, 4} bằng monotonic decreasing stack.
    // Khi xử lý phần tử 4 ở cuối mảng, có bao nhiêu phần tử bị pop khỏi stack?
    static final Integer Q3_POP_COUNT_WHEN_4_ARRIVES = null;

    // Q3 — kịch bản 2: nextGreaterElements(new int[]{2, 2, 3}) — chú ý phần tử bằng nhau KHÔNG pop nhau.
    // Dự đoán giá trị kết quả tại chỉ số 0.
    static final Integer Q3_RESULT_AT_0_FOR_2_2_3 = null;

    /**
     * Tìm phần tử lớn hơn hẳn đầu tiên ở bên phải mỗi vị trí trong {@code nums}
     * bằng {@link ArrayDeque} duy trì monotonic decreasing stack các chỉ số chưa tìm được đáp án.
     * {@code result[i]} là {@code nums[j]} tại chỉ số nhỏ nhất {@code j > i} thỏa {@code nums[j] > nums[i]},
     * hoặc {@code -1} nếu không tồn tại.
     *
     * @throws NullPointerException nếu {@code nums == null}
     */
    static int[] nextGreaterElements(int[] nums) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    /**
     * Kiểm tra chuỗi ngoặc cân bằng. Chỉ các ký tự {@code '('}, {@code ')'}, {@code '['}, {@code ']'},
     * {@code '{'}, {@code '}'} là hợp lệ — bất kỳ ký tự nào khác đều khiến hàm trả về {@code false}.
     * Chuỗi rỗng {@code ""} trả về {@code true}.
     *
     * @throws NullPointerException nếu {@code input == null}
     */
    static boolean balancedBrackets(String input) {
        throw new UnsupportedOperationException("TODO B1");
    }

    /**
     * Tìm số bước ngắn nhất từ {@code 'S'} tới {@code 'E'} trên lưới chữ nhật theo 4 hướng
     * (lên, xuống, trái, phải; không đi chéo, không xuyên tường {@code '#'}).
     * Các ô hợp lệ chỉ gồm {@code 'S'}, {@code 'E'}, {@code '.'} và {@code '#'};
     * lưới phải khác rỗng, hình chữ nhật đều các hàng, có đúng một {@code 'S'} và đúng một {@code 'E'}.
     * Trả về {@code -1} nếu không thể tới {@code 'E'}.
     *
     * @throws NullPointerException nếu {@code grid == null}
     * @throws IllegalArgumentException nếu lưới rỗng, hàng {@code null}, độ dài các hàng không đều,
     *                                  chứa ký tự không hợp lệ, hoặc số lượng {@code 'S'}/{@code 'E'} khác 1
     */
    static int shortestGridPath(char[][] grid) {
        throw new UnsupportedOperationException("TODO B1");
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
