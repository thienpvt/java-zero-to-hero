package phase09.d04_two_pointers;

import java.util.Objects;

/**
 * Two Pointers và Sliding Window.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 4, câu 1–5.
 * Cần làm trước: ôn mảng đã sắp xếp, vòng lặp và tính chất số không âm.
 * Cách làm: điền hằng số dự đoán, cài đặt TODO, trả lời từng câu trong ANSWER tương ứng; chạy toàn bộ test trong Ex01_TwoPointersTest.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Điều kiện nào giúp sliding window duy trì được kết quả khi co/mở cửa sổ?
 *   Bắt đầu: xác định cách thay đổi cửa sổ ảnh hưởng đơn điệu đến điều kiện cần đạt.
 *   Tra cứu: mục 4 tài liệu nguồn; thử mở rộng/co cửa sổ trên dữ liệu có điều kiện.
 *   Hoàn thành khi: nêu được invariant và vì sao mỗi lần co/mở không bỏ qua nghiệm tốt hơn.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao tổng đoạn con với số âm có thể không dùng được cách co cửa sổ thông thường?
 *   Bắt đầu: xét mảng {@code {2, -1, 2}} với {@code target = 3} và {@code {3, -1, 2, 2}} với {@code target = 4};
 *            so sánh độ dài ngắn nhất thực tế (khi không bỏ sót đoạn chứa số âm hay đoạn sau nó) với cách co cửa sổ tham lam.
 *            Điền {@code Q2_SHORTEST_LEN_ON_2_NEG1_2} và {@code Q2_SHORTEST_LEN_ON_3_NEG1_2_2}.
 *   Tra cứu: mục 4 tài liệu nguồn; chạy test q02_* để kiểm chứng qua vét cạn.
 *   Hoàn thành khi: test q02_* xanh; giải thích được tổng không còn đơn điệu theo thao tác co/mở khi có số âm.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Trong two pointers trên array đã sort, vì sao có thể di chuyển một pointer mà không bỏ sót nghiệm?
 *   Bắt đầu: xét tổng hai đầu khi tổng nhỏ hơn hoặc lớn hơn target.
 *   Tra cứu: mục 4 tài liệu nguồn; chứng minh bằng thứ tự tăng của array.
 *   Hoàn thành khi: chứng minh được dịch đầu trái lên hoặc đầu phải xuống loại bỏ vùng không thể có nghiệm.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Invariant của cửa sổ là gì?
 *   Bắt đầu: viết điều kiện luôn đúng sau mỗi bước mở/co cửa sổ.
 *   Tra cứu: định nghĩa loop invariant và mục 4 tài liệu nguồn.
 *   Hoàn thành khi: phát biểu được invariant cụ thể cho bài cửa sổ đang xét.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Cần kiểm tra trường hợp input rỗng nào?
 *   Bắt đầu: xác định kết quả hợp lệ khi không có phần tử để xét.
 *   Tra cứu: contract của {@link #pairSumSorted(int[], int)}/{@link #minWindowLength(int[], long)} và test b01_*.
 *   Hoàn thành khi: nêu được kết quả rỗng đúng contract và không truy cập phần tử ngoài biên.
 * <p>
 * B1 [CODE]: cài {@link #pairSumSorted(int[], int)} và {@link #minWindowLength(int[], long)}; chạy test b01_*.
 */
class Ex01_TwoPointers {

    // Q2 — kịch bản 1: mảng {2, -1, 2}, target = 3 (tổng đoạn con >= 3).
    // Một thuật toán tham lam dừng sớm hoặc reset khi tổng giảm qua số âm sẽ bỏ lỡ cả mảng.
    // Dự đoán độ dài ngắn nhất hợp lệ thực sự.
    static final Integer Q2_SHORTEST_LEN_ON_2_NEG1_2 = 3; // SOLUTION-VALUE

    // Q2 — kịch bản 2: mảng {3, -1, 2, 2}, target = 4 (tổng đoạn con >= 4).
    // Co cửa sổ tham lam dừng sau khi bỏ 3 vì tổng về 1 < 4, rồi kết thúc với độ dài 3;
    // dự đoán độ dài ngắn nhất hợp lệ thực sự của đoạn con liên tiếp có tổng >= 4.
    static final Integer Q2_SHORTEST_LEN_ON_3_NEG1_2_2 = 2; // SOLUTION-VALUE

    /**
     * Tìm cặp chỉ số {@code (i, j)} nhỏ nhất theo thứ tự từ điển với {@code 0 <= i < j < sorted.length}
     * sao cho {@code (long) sorted[i] + sorted[j] == target} trên mảng không giảm.
     * Ví dụ: {@code [1, 2, 2, 3], target = 3 -> [0, 1]}; {@code [1, 1, 5], target = 6 -> [0, 2]};
     * không có cặp thỏa mãn trả về {@code {-1, -1}}.
     *
     * @throws NullPointerException nếu {@code sorted == null}
     * @throws IllegalArgumentException nếu {@code sorted} không được sắp thứ tự không giảm
     */
    static int[] pairSumSorted(int[] sorted, int target) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(sorted, "sorted");
        for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] < sorted[i - 1]) throw new IllegalArgumentException("sorted must be nondecreasing");
        }
        int left = 0, right = sorted.length - 1;
        while (left < right) {
            long sum = (long) sorted[left] + sorted[right];
            if (sum == target) {
                int first = left + 1;
                while ((long) sorted[left] + sorted[first] < target) first++;
                return new int[]{left, first};
            }
            if (sum < target) left++;
            else right--;
        }
        return new int[]{-1, -1};
        // SOLUTION-END
    }

    /**
     * Tìm độ dài ngắn nhất của đoạn con liên tiếp khác rỗng có tổng {@code >= target}
     * trên mảng số nguyên không âm. Trả về {@code 0} nếu mảng rỗng hoặc tổng toàn mảng {@code < target}.
     *
     * @throws NullPointerException nếu {@code positiveNums == null}
     * @throws IllegalArgumentException nếu {@code target <= 0} hoặc có phần tử {@code < 0}
     */
    static int minWindowLength(int[] positiveNums, long target) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(positiveNums, "positiveNums");
        if (target <= 0) throw new IllegalArgumentException("target must be positive");
        for (int value : positiveNums) {
            if (value < 0) throw new IllegalArgumentException("positiveNums must be nonnegative");
        }
        int start = 0, minimum = Integer.MAX_VALUE;
        long sum = 0;
        for (int end = 0; end < positiveNums.length; end++) {
            sum += positiveNums[end];
            while (sum >= target) {
                minimum = Math.min(minimum, end - start + 1);
                sum -= positiveNums[start++];
            }
        }
        return minimum == Integer.MAX_VALUE ? 0 : minimum;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Cửa sổ cần có invariant có thể phục hồi khi thêm/bỏ phần tử và predicate thay đổi đơn điệu.
 * Với số không âm, tổng không giảm khi mở rộng và không tăng khi co, nên có thể co tham lam khi đạt target.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Số âm có thể làm tổng giảm khi mở rộng hoặc tăng khi co.
 * Vì predicate không đơn điệu theo kích thước cửa sổ, thao tác co tham lam có thể bỏ qua đoạn con hợp lệ.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Nếu tổng nhỏ hơn target, giữ phần tử trái và giảm phần tử phải chỉ làm tổng nhỏ hơn hoặc bằng, nên dịch trái lên.
 * Nếu tổng lớn hơn target, giữ phải và tăng phần tử trái chỉ làm tổng lớn hơn hoặc bằng, nên dịch phải xuống.
 * Thứ tự array bảo đảm vùng bị loại không thể chứa nghiệm.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Invariant là điều kiện luôn đúng ở đầu/cuối mỗi vòng lặp, chẳng hạn sum bằng tổng positiveNums[start..end].
 * Với sliding window nonnegative, mọi cửa sổ đã co để đạt target đều không còn tiền tố trái nào bỏ được.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Với array rỗng, pairSumSorted trả {-1,-1}; minWindowLength trả 0 vì không có đoạn thỏa điều kiện.
 * Kiểm tra độ dài trước khi đọc phần tử để tránh truy cập ngoài biên.
 * SOLUTION-END
 */
