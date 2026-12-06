package phase09.d12_dynamic_programming;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Dynamic Programming.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 12 (Dynamic Programming), câu 1–5.
 * Cần làm trước: mục 1 (Độ phức tạp và cách kiểm chứng), mục 5 (Binary Search).
 * Cách làm: trả lời từng câu, điền hằng số dự đoán, cài đặt code và chạy test trong
 * {@code Ex01_DynamicProgrammingTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [TỰ TRẢ LỜI] State biểu diễn điều gì và làm sao biết state đủ thông tin?
 *   Bắt đầu   : viết ANSWER Q1; đề xuất ý nghĩa của mỗi state.
 *   Tra cứu   : recurrence và điều kiện chuyển tiếp.
 *   Hoàn thành khi: ANSWER Q1 nêu state phải đủ xác định transition và kết quả tối ưu.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Base case sai thường tạo lỗi kiểu nào?
 *   Bắt đầu   : viết ANSWER Q2; lần theo input nhỏ nhất.
 *   Tra cứu   : khởi tạo recurrence và sentinel.
 *   Hoàn thành khi: ANSWER Q2 liên hệ base case với sai lệch hoặc truy cập ngoài biên.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Khi memoization tốt hơn tabulation, hoặc ngược lại?
 *   Bắt đầu   : viết ANSWER Q3; xét số state thực sự được yêu cầu.
 *   Tra cứu   : call stack và thứ tự tính state.
 *   Hoàn thành khi: ANSWER Q3 nêu trade-off về state thưa, overhead và stack.
 * <p>
 * Q4 [CODE] Điều kiện nào cho phép giảm bộ nhớ từ O(n²) xuống O(n)?
 *   Bắt đầu   : cài đặt {@code minPathCostGrid(int[][] costGrid)} dùng mảng 1 chiều {@code long[cols]}
 *               để tối ưu không gian xuống {@code O(cols)} và chống tràn số {@code int} khi cộng chi phí;
 *               viết thêm ANSWER Q4 ở cuối file.
 *   Kiểm chứng: chạy {@code q04_*}.
 *   Hoàn thành khi: mọi test q04 xanh (bao gồm trường hợp tổng vượt {@code Integer.MAX_VALUE})
 *               và ANSWER Q4 nêu rõ thứ tự duyệt giữ lại state cần thiết trước khi ghi đè.
 * <p>
 * Q5 [DỰ ĐOÁN] Làm sao tránh overflow khi cộng chi phí hoặc điểm số?
 *   Bắt đầu   : xét DP dùng sentinel {@code Integer.MAX_VALUE} cho trạng thái unreachable rồi cộng mù
 *               {@code dp[i - c] + 1} mà không kiểm tra sentinel; điền
 *               {@code Q5_SENTINEL_PLUS_ONE_OVERFLOW} và {@code Q5_UNREACHABLE_MISTAKEN_AS_SMALLER},
 *               cùng ANSWER Q5 ở cuối file.
 *   Kiểm chứng: chạy {@code q05_unreachableSentinelOverflowPrediction}.
 *   Hoàn thành khi: test q05 xanh và ANSWER Q5 nêu kiểm tra sentinel/range trước phép cộng.
 * <p>
 * B1 [CODE] Cài {@code minCoins(int[] denominations, int amount)} theo đầy đủ contract trong Javadoc.
 */
class Ex01_DynamicProgramming {

    // Q5 — nếu dùng Integer.MAX_VALUE làm sentinel unreachable và tính Integer.MAX_VALUE + 1:
    // kết quả int là gì, và nó có nhỏ hơn giá trị hợp lệ (như 10) trong Math.min không?
    static final Integer Q5_SENTINEL_PLUS_ONE_OVERFLOW = Integer.MIN_VALUE; // SOLUTION-VALUE
    static final Boolean Q5_UNREACHABLE_MISTAKEN_AS_SMALLER = true; // SOLUTION-VALUE

    /**
     * Tìm tổ hợp ít coin nhất để tạo đúng {@code amount} bằng tabulation; nếu hòa số coin,
     * trả về danh sách coin tăng dần nhỏ nhất theo thứ tự từ điển.
     * <p>
     * Kiểm tra toàn bộ precondition <b>trước khi cấp phát bảng DP</b>:
     * {@code denominations} không được {@code null}, độ dài {@code <= 32}, mọi mệnh giá phải
     * {@code > 0} và không trùng nhau; {@code 0 <= amount <= 10_000}.
     * An toàn trước overflow ngay cả khi mệnh giá là {@code Integer.MAX_VALUE} (bỏ qua {@code coin > value}
     * và không cộng mù vào sentinel {@code unreachable = amount + 1}).
     *
     * @param denominations mảng mệnh giá coin dương, phân biệt, độ dài {@code <= 32}
     * @param amount số tiền mục tiêu ({@code 0 <= amount <= 10_000})
     * @return {@code Optional.of(List.of())} nếu {@code amount == 0};
     *     {@code Optional.of(danh sách bất biến tăng dần nhỏ nhất theo từ điển)} nếu ghép được;
     *     {@code Optional.empty()} nếu không thể ghép thành {@code amount}
     * @throws NullPointerException nếu {@code denominations == null}
     * @throws IllegalArgumentException nếu {@code amount < 0 || amount > 10_000},
     *     {@code denominations.length > 32}, có mệnh giá {@code <= 0}, hoặc có mệnh giá trùng nhau
     */
    static Optional<List<Integer>> minCoins(int[] denominations, int amount) {
        // SOLUTION-BEGIN throw B1
        if (denominations == null) throw new NullPointerException("denominations");
        if (amount < 0 || amount > 10_000) throw new IllegalArgumentException("amount out of range");
        if (denominations.length > 32) throw new IllegalArgumentException("too many denominations");
        int[] coins = denominations.clone();
        Arrays.sort(coins);
        for (int i = 0; i < coins.length; i++) {
            if (coins[i] <= 0 || (i > 0 && coins[i] == coins[i - 1])) {
                throw new IllegalArgumentException("denominations must be positive and unique");
            }
        }
        int unreachable = amount + 1;
        int[] count = new int[amount + 1];
        Arrays.fill(count, unreachable);
        count[0] = 0;
        for (int value = 1; value <= amount; value++) {
            for (int coin : coins) {
                if (coin > value) break;
                if (count[value - coin] == unreachable) continue;
                int candidate = count[value - coin] + 1;
                if (candidate < count[value]) {
                    count[value] = candidate;
                }
            }
        }
        if (count[amount] == unreachable) return Optional.empty();
        ArrayList<Integer> result = new ArrayList<>(count[amount]);
        for (int remaining = amount; remaining > 0; ) {
            int selected = 0;
            for (int coin : coins) {
                if (coin <= remaining && count[remaining - coin] == count[remaining] - 1) {
                    selected = coin;
                    break;
                }
            }
            result.add(selected);
            remaining -= selected;
        }
        return Optional.of(List.copyOf(result));
        // SOLUTION-END
    }

    /**
     * Tính tổng chi phí nhỏ nhất để đi từ {@code (0, 0)} tới {@code (rows - 1, cols - 1)}
     * trên lưới chi phí không âm, mỗi bước chỉ được đi sang phải hoặc xuống dưới.
     * <p>
     * Dùng mảng DP 1 chiều {@code long[cols]} ({@code O(cols)} bộ nhớ phụ) và phép cộng {@code long}
     * để tránh tràn số {@code int} khi tổng chi phí vượt {@code Integer.MAX_VALUE}.
     * Kiểm tra toàn bộ tính hợp lệ của lưới trước khi cấp phát buffer DP.
     *
     * @param costGrid lưới chữ nhật không rỗng, mọi ô có giá trị {@code >= 0}
     * @return tổng chi phí đường đi nhỏ nhất kiểu {@code long}
     * @throws NullPointerException nếu {@code costGrid == null} hoặc có hàng {@code null}
     * @throws IllegalArgumentException nếu lưới rỗng ({@code rows == 0 || cols == 0}),
     *     không đều (ragged), hoặc có ô mang giá trị âm
     */
    static long minPathCostGrid(int[][] costGrid) {
        // SOLUTION-BEGIN throw Q4
        if (costGrid == null) throw new NullPointerException("costGrid");
        if (costGrid.length == 0) throw new IllegalArgumentException("costGrid must not be empty");
        int[] firstRow = costGrid[0];
        if (firstRow == null) throw new NullPointerException("costGrid row");
        int cols = firstRow.length;
        if (cols == 0) throw new IllegalArgumentException("costGrid must have at least one column");
        for (int[] row : costGrid) {
            if (row == null) throw new NullPointerException("costGrid row");
            if (row.length != cols) throw new IllegalArgumentException("costGrid must be rectangular");
            for (int cell : row) {
                if (cell < 0) throw new IllegalArgumentException("costGrid cells must be non-negative");
            }
        }
        long[] dp = new long[cols];
        dp[0] = costGrid[0][0];
        for (int c = 1; c < cols; c++) {
            dp[c] = dp[c - 1] + costGrid[0][c];
        }
        for (int r = 1; r < costGrid.length; r++) {
            dp[0] += costGrid[r][0];
            for (int c = 1; c < cols; c++) {
                dp[c] = Math.min(dp[c], dp[c - 1]) + costGrid[r][c];
            }
        }
        return dp[cols - 1];
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * State dp[x] biểu diễn số coin ít nhất cần để tạo amount x từ các denomination đã cho.
 * State đủ khi recurrence xét mọi coin cuối cùng và trạng thái nhỏ hơn chứa đủ thông tin cho lựa chọn đó.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Base case sai làm recurrence khởi đầu từ giá trị sai, gây kết quả lệch hoặc coi trạng thái unreachable là reachable.
 * Với bài coin, dp[0] phải bằng 0; mọi giá trị khác ban đầu unreachable.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Memoization hợp với state space thưa khi chỉ một phần nhỏ state được yêu cầu, nhưng dùng call stack và lookup overhead.
 * Tabulation tránh recursion, dễ kiểm soát thứ tự và bộ nhớ, phù hợp khi cần tính phần lớn state.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Có thể giảm bộ nhớ từ O(rows * cols) xuống O(cols) khi mỗi state hàng hiện tại chỉ phụ thuộc vào
 * giá trị hàng trước ngay phía trên (dp[c]) và giá trị bên trái cùng hàng (dp[c - 1]).
 * Duyệt c từ trái sang phải giữ đúng dp[c] của hàng trước trước khi ghi đè bằng giá trị hàng hiện tại.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Nếu dùng Integer.MAX_VALUE làm sentinel unreachable và cộng mù dp[i - c] + 1, phép cộng tràn sang
 * Integer.MIN_VALUE và bị Math.min chọn nhầm là chi phí nhỏ nhất.
 * Cần kiểm tra sentinel unreachable trước phép cộng, tránh cộng mù và nâng kiểu sang long khi tổng có thể vượt int.
 * SOLUTION-END
 */
