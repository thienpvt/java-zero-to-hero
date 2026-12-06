package phase09.d11_backtracking;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Backtracking.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 11 (Backtracking), câu 1–5.
 * Cần làm trước: mục 4 (Two Pointers và Sliding Window), mục 10 (Graph: BFS, DFS và đường đi).
 * Cách làm: trả lời từng câu, điền hằng số dự đoán, cài đặt code và chạy test trong
 * {@code Ex01_BacktrackingTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [TỰ TRẢ LỜI] State của backtracking cần chứa thông tin gì?
 *   Bắt đầu   : viết ANSWER Q1; liệt kê quyết định đã chọn và tiến độ.
 *   Tra cứu   : invariant và điều kiện dừng.
 *   Hoàn thành khi: ANSWER Q1 nêu thông tin cần để tiếp tục và kiểm tra constraint.
 * <p>
 * Q2 [CODE] Pruning bảo toàn tính đúng ra sao?
 *   Bắt đầu   : cài đặt {@code combinationSumTarget(int[] candidates, int target)} với các ứng viên
 *               dương phân biệt (mỗi ứng viên dùng lại không giới hạn lần), sort tăng dần và cắt nhánh
 *               ngay khi {@code remaining < sorted[i]}, cùng ANSWER Q2 ở cuối file.
 *   Kiểm chứng: chạy {@code q02_*}; kiểm tra thử trên bộ ứng viên nhỏ và đối chiếu với oracle.
 *   Hoàn thành khi: mọi test q02 xanh và ANSWER Q2 giải thích vì sao cắt nhánh không bỏ sót nghiệm.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Vì sao phải hoàn tác state sau mỗi nhánh?
 *   Bắt đầu   : viết ANSWER Q3; theo dõi ảnh hưởng của lựa chọn trước.
 *   Tra cứu   : mutable path và sibling branch.
 *   Hoàn thành khi: ANSWER Q3 giải thích việc cô lập các nhánh.
 * <p>
 * Q4 [DỰ ĐOÁN] Duplicate đầu vào có thể tạo output trùng thế nào?
 *   Bắt đầu   : với mảng {@code [1, 1, 2]} và {@code k = 2}, so sánh số tổ hợp sinh ra khi chọn theo index
 *               ngây thơ (chưa skip phần tử lặp) vào {@code Q4_NAIVE_PAIR_COUNT_WITH_DUPLICATES} và khi có
 *               skip {@code i > start && sorted[i] == sorted[i - 1]} vào {@code Q4_UNIQUE_PAIR_COUNT_WITH_PRUNING};
 *               đồng thời viết ANSWER Q4 ở cuối file.
 *   Kiểm chứng: chạy {@code q04_duplicateInputPruningPrediction}.
 *   Hoàn thành khi: test q04 xanh và ANSWER Q4 nêu rõ quy tắc skip phần tử trùng ở cùng độ sâu.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Liệt kê mọi nghiệm có thể tránh chi phí phụ thuộc output không?
 *   Bắt đầu   : viết ANSWER Q5; xét số lượng nghiệm được trả về.
 *   Tra cứu   : output-sensitive complexity.
 *   Hoàn thành khi: ANSWER Q5 giải thích cận dưới theo kích thước output.
 * <p>
 * B1 [CODE] Cài {@code combinations(int n, int k)} và {@code combinations(int[] values, int k)}
 * theo đúng đầy đủ contract trong Javadoc.
 */
class Ex01_Backtracking {

    // Q4 — với values = [1, 1, 2], k = 2:
    // chọn theo index (0,1), (0,2), (1,2) sinh ra mấy cặp vs mấy tổ hợp duy nhất?
    static final Integer Q4_NAIVE_PAIR_COUNT_WITH_DUPLICATES = 3; // SOLUTION-VALUE
    static final Integer Q4_UNIQUE_PAIR_COUNT_WITH_PRUNING = 2; // SOLUTION-VALUE

    /**
     * Sinh tất cả tổ hợp {@code k} phần tử phân biệt từ {@code 1..n} theo thứ tự từ điển tăng dần.
     *
     * @param n cận trên không âm ({@code n >= 0})
     * @param k số phần tử cần chọn ({@code 0 <= k <= n})
     * @return danh sách bất biến các tổ hợp bất biến theo thứ tự từ điển;
     *     khi {@code n == 0 && k == 0} (hoặc {@code k == 0}) trả về {@code List.of(List.of())}
     * @throws IllegalArgumentException nếu {@code n < 0}, {@code k < 0} hoặc {@code k > n}
     */
    static List<List<Integer>> combinations(int n, int k) {
        // SOLUTION-BEGIN throw B1
        if (n < 0 || k < 0) throw new IllegalArgumentException("n and k must be non-negative");
        if (k > n) throw new IllegalArgumentException("k must not exceed n");
        List<List<Integer>> result = new ArrayList<>();
        collectRange(n, k, 1, new ArrayList<>(), result);
        return result.stream().map(List::copyOf).toList();
        // SOLUTION-END
    }

    /**
     * Sinh mọi tổ hợp duy nhất kích thước {@code k} từ mảng {@code values} theo thứ tự từ điển tăng dần.
     * <p>
     * Sắp xếp trên bản sao nội bộ nên không thay đổi mảng {@code values} của người gọi.
     * Loại bỏ tổ hợp trùng khi đầu vào có phần tử lặp bằng cách bỏ qua {@code i > start && sorted[i] == sorted[i - 1]}.
     *
     * @param values mảng đầu vào khác {@code null}
     * @param k số phần tử cần chọn ({@code 0 <= k <= values.length})
     * @return danh sách bất biến các tổ hợp duy nhất (mỗi tổ hợp con cũng bất biến);
     *     khi {@code k == 0} trả về {@code List.of(List.of())}
     * @throws NullPointerException nếu {@code values == null}
     * @throws IllegalArgumentException nếu {@code k < 0 || k > values.length}
     */
    static List<List<Integer>> combinations(int[] values, int k) {
        // SOLUTION-BEGIN throw B1
        if (values == null) throw new NullPointerException("values");
        if (k < 0) throw new IllegalArgumentException("k must be non-negative");
        int[] sorted = values.clone();
        Arrays.sort(sorted);
        if (k > sorted.length) throw new IllegalArgumentException("k must not exceed input size");
        List<List<Integer>> result = new ArrayList<>();
        collectValues(sorted, k, 0, new ArrayList<>(), result);
        return result.stream().map(List::copyOf).toList();
        // SOLUTION-END
    }

    /**
     * Liệt kê mọi tổ hợp có tổng bằng {@code target} từ các ứng viên dương phân biệt,
     * trong đó mỗi ứng viên có thể được chọn lại nhiều lần không giới hạn.
     * <p>
     * Không làm thay đổi mảng {@code candidates} của người gọi. Sắp xếp ứng viên tăng dần và cắt nhánh
     * ngay khi {@code remaining < sorted[i]}. Mỗi tổ hợp trả về có phần tử theo thứ tự không giảm
     * và danh sách ngoài theo thứ tự từ điển.
     *
     * @param candidates mảng các số nguyên dương phân biệt, khác {@code null}
     * @param target tổng mục tiêu không âm ({@code target >= 0})
     * @return danh sách bất biến các tổ hợp bất biến có tổng bằng {@code target};
     *     trả về {@code List.of(List.of())} nếu {@code target == 0}
     * @throws NullPointerException nếu {@code candidates == null}
     * @throws IllegalArgumentException nếu {@code target < 0}, có ứng viên {@code <= 0}, hoặc có ứng viên trùng lặp
     */
    static List<List<Integer>> combinationSumTarget(int[] candidates, int target) {
        // SOLUTION-BEGIN throw Q2
        if (candidates == null) throw new NullPointerException("candidates");
        if (target < 0) throw new IllegalArgumentException("target must be non-negative");
        int[] sorted = candidates.clone();
        Arrays.sort(sorted);
        for (int i = 0; i < sorted.length; i++) {
            if (sorted[i] <= 0 || (i > 0 && sorted[i] == sorted[i - 1])) {
                throw new IllegalArgumentException("candidates must be distinct positive integers");
            }
        }
        List<List<Integer>> result = new ArrayList<>();
        collectCombinationSum(sorted, target, 0, new ArrayList<>(), result);
        return result.stream().map(List::copyOf).toList();
        // SOLUTION-END
    }

    // SOLUTION-BEGIN
    private static void collectRange(int n, int k, int next, List<Integer> path, List<List<Integer>> result) {
        if (path.size() == k) {
            result.add(new ArrayList<>(path));
            return;
        }
        int needed = k - path.size();
        for (int value = next; value <= n - needed + 1; value++) {
            path.add(value);
            collectRange(n, k, value + 1, path, result);
            path.remove(path.size() - 1);
        }
    }

    private static void collectValues(int[] values, int k, int start,
                                      List<Integer> path, List<List<Integer>> result) {
        if (path.size() == k) {
            result.add(new ArrayList<>(path));
            return;
        }
        int needed = k - path.size();
        for (int i = start; i <= values.length - needed; i++) {
            if (i > start && values[i] == values[i - 1]) continue;
            path.add(values[i]);
            collectValues(values, k, i + 1, path, result);
            path.remove(path.size() - 1);
        }
    }

    private static void collectCombinationSum(int[] sorted, int remaining, int start,
                                              List<Integer> path, List<List<Integer>> result) {
        if (remaining == 0) {
            result.add(new ArrayList<>(path));
            return;
        }
        for (int i = start; i < sorted.length; i++) {
            if (sorted[i] > remaining) break;
            path.add(sorted[i]);
            collectCombinationSum(sorted, remaining - sorted[i], i, path, result);
            path.remove(path.size() - 1);
        }
    }
    // SOLUTION-END
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * State gồm các lựa chọn đã đưa vào path và vị trí/lựa chọn kế tiếp có thể xét.
 * Nó cần đủ để kiểm tra constraint, tiến tới điều kiện dừng và khôi phục nhánh cha.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Pruning chỉ loại nhánh khi chứng minh không phần mở rộng nào của nhánh có thể hợp lệ.
 * Khi ứng viên đã sắp tăng dần và dương, nếu sorted[i] > remaining thì mọi phần tử từ i trở đi
 * cũng > remaining và không thể ghép thành tổng bằng target, nên break bảo toàn đầy đủ nghiệm.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Nếu không undo, lựa chọn của nhánh trước rò sang nhánh sibling và làm sai state.
 * Thêm lựa chọn trước khi đệ quy rồi gỡ nó sau khi trở về giữ path đúng với từng nhánh.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Chọn các occurrence giống nhau ở vị trí khác nhau sinh ra cùng một tổ hợp nhiều lần
 * (ví dụ [1, 1, 2] với k = 2 tạo 3 cặp theo index: [1,1], [1,2], [1,2] thay vì 2 tổ hợp duy nhất).
 * Sort mảng rồi bỏ qua i > start && sorted[i] == sorted[i - 1] chỉ giữ một nhánh cho mỗi giá trị ở cùng độ sâu.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không. Nếu có R nghiệm và output chứa tổng cộng L phần tử, chỉ ghi output đã cần Ω(L) thời gian.
 * Thuật toán có thể giảm phần tìm kiếm thừa, nhưng không thể tránh chi phí tạo và trả mọi nghiệm.
 * SOLUTION-END
 */
