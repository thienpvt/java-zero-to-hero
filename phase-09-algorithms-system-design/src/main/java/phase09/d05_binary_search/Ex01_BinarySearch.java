package phase09.d05_binary_search;

import java.util.Objects;
import java.util.function.IntPredicate;

/**
 * Binary Search.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 5 (Binary Search), câu 1–5.
 * Cần làm trước: mục 2 (Array và String), mục 4 (Two Pointers và Sliding Window).
 * Cách làm: điền hằng số dự đoán, cài đặt TODO, trả lời từng câu trong ANSWER tương ứng; chạy toàn bộ test trong Ex01_BinarySearchTest.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Dữ liệu hoặc predicate cần tính chất gì để binary search đúng?
 *   Bắt đầu   : viết ANSWER Q1; chỉ ra tính có thứ tự hoặc tính đơn điệu.
 *   Tra cứu   : invariant của binary search.
 *   Hoàn thành khi: ANSWER Q1 nêu điều kiện đơn điệu và miền tìm kiếm.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khác biệt giữa tìm một occurrence và lower bound là gì?
 *   Bắt đầu   : xét mảng {@code {1, 2, 2, 2, 5}} và {@code target = 2}; điền chỉ số trả về bởi
 *               {@code lowerBound} và {@code Arrays.binarySearch} vào {@code Q2_LOWER_BOUND_OF_2} và {@code Q2_ARRAYS_BINARY_SEARCH_OF_2}.
 *   Tra cứu   : Javadoc của {@code Arrays.binarySearch(int[], int)} và {@link #lowerBound(int[], int)}.
 *   Hoàn thành khi: test q02_* xanh; phân biệt được một vị trí trùng bất kỳ với vị trí đầu tiên không nhỏ hơn target.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao cập nhật biên sai một đơn vị có thể gây infinite loop?
 *   Bắt đầu   : tính trước lỗi tràn {@code int} trong {@code (1_500_000_000 + 1_500_000_000) / 2}
 *               vào {@code Q3_OVERFLOWED_MIDPOINT}, và lần theo đoạn tìm kiếm còn hai phần tử.
 *   Tra cứu   : inclusive và half-open interval; công thức {@code low + ((high - low) >>> 1)}.
 *   Hoàn thành khi: test q03_* xanh; giải thích được biên không đổi gây vòng lặp vô hạn và cộng trực tiếp gây tràn midpoint.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Khi nào binary search trên đáp án không hợp lệ?
 *   Bắt đầu   : viết ANSWER Q4; xét predicate đổi trạng thái nhiều lần.
 *   Tra cứu   : tính đơn điệu của predicate.
 *   Hoàn thành khi: ANSWER Q4 nêu vì sao predicate không đơn điệu có thể bỏ qua đáp án.
 * <p>
 * Q5 [CODE + TỰ TRẢ LỜI] Cần trả về gì nếu không có giá trị thỏa predicate?
 *   Bắt đầu   : cài đặt {@link #minCapacityToShipWithinDays(int[], int)} bằng binary search trên đáp án đơn điệu
 *               trong đoạn {@code [max(weights), sum(weights)]}, rồi trả lời ANSWER Q5.
 *   Tra cứu   : quy ước sentinel của {@link #lowerBound(int[], int)} và bài toán chia gói hàng theo ngày.
 *   Hoàn thành khi: test q05_* xanh; nêu được kết quả biên và quy ước caller phải thống nhất.
 * <p>
 * B1 [CODE]: cài {@link #lowerBound(int[], int)} và {@link #firstTrue(int, int, IntPredicate)}; chạy test b01_*.
 */
class Ex01_BinarySearch {

    // Q2 — kịch bản: mảng {1, 2, 2, 2, 5}, tìm giá trị 2.
    // Dự đoán chỉ số trả về của lowerBound và Arrays.binarySearch.
    static final Integer Q2_LOWER_BOUND_OF_2 = 1; // SOLUTION-VALUE
    static final Integer Q2_ARRAYS_BINARY_SEARCH_OF_2 = 2; // SOLUTION-VALUE

    // Q3 — kịch bản: midpoint viết sai thành (1_500_000_000 + 1_500_000_000) / 2 bằng phép int 32-bit có dấu.
    static final Integer Q3_OVERFLOWED_MIDPOINT = -647_483_648; // SOLUTION-VALUE

    /**
     * Tìm sức chứa tối thiểu mỗi ngày (trong đoạn {@code [max(weights), sum(weights)]}) để vận chuyển
     * toàn bộ các kiện hàng {@code weights} theo đúng thứ tự trong tối đa {@code maxDays} ngày.
     * Mỗi ngày xếp liên tiếp các kiện hàng sao cho tổng trọng lượng không vượt sức chứa.
     *
     * @throws NullPointerException nếu {@code weights == null}
     * @throws IllegalArgumentException nếu {@code weights.length == 0}, {@code maxDays < 1}, hoặc có {@code w <= 0}
     * @throws ArithmeticException nếu sức chứa tối thiểu vượt quá {@code Integer.MAX_VALUE}
     */
    static int minCapacityToShipWithinDays(int[] weights, int maxDays) {
        // SOLUTION-BEGIN throw Q5
        Objects.requireNonNull(weights, "weights");
        if (weights.length == 0) throw new IllegalArgumentException("weights must be nonempty");
        if (maxDays < 1) throw new IllegalArgumentException("maxDays must be at least 1");
        long low = 0;
        long high = 0;
        for (int weight : weights) {
            if (weight <= 0) throw new IllegalArgumentException("weights must be positive");
            low = Math.max(low, weight);
            high += weight;
        }
        while (low < high) {
            long middle = low + ((high - low) >>> 1);
            if (canShip(weights, maxDays, middle)) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return Math.toIntExact(low);
        // SOLUTION-END
    }

    private static boolean canShip(int[] weights, int maxDays, long capacity) {
        int days = 1;
        long currentLoad = 0;
        for (int weight : weights) {
            if (currentLoad + weight > capacity) {
                days++;
                currentLoad = 0;
            }
            currentLoad += weight;
        }
        return days <= maxDays;
    }

    /**
     * Trả về chỉ số đầu tiên {@code i} trong {@code 0..sorted.length} sao cho {@code sorted[i] >= target},
     * hoặc {@code sorted.length} nếu mọi phần tử đều nhỏ hơn {@code target}.
     * Mảng đầu vào phải được sắp thứ tự không giảm và không bị chỉnh sửa.
     * Kiểm tra điều kiện mảng tăng không giảm tốn {@code O(n)}; phần tìm kiếm nhị phân tốn {@code O(log n)} và {@code O(1)} bộ nhớ phụ.
     *
     * @throws NullPointerException nếu {@code sorted == null}
     * @throws IllegalArgumentException nếu {@code sorted} không được sắp thứ tự không giảm
     */
    static int lowerBound(int[] sorted, int target) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(sorted, "sorted");
        for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] < sorted[i - 1]) {
                throw new IllegalArgumentException("sorted must be nondecreasing");
            }
        }
        int low = 0, high = sorted.length;
        while (low < high) {
            int middle = low + ((high - low) >>> 1);
            if (sorted[middle] < target) low = middle + 1;
            else high = middle;
        }
        return low;
        // SOLUTION-END
    }

    /**
     * Tìm giá trị {@code int} nhỏ nhất trong nửa khoảng {@code (low, high]} làm cho {@code predicate.test(x)}
     * trả về {@code true}, với giả thiết {@code predicate} đơn điệu từ {@code false} sang {@code true}.
     * Sử dụng công thức midpoint chống tràn để hoạt động an toàn trên toàn miền {@code [Integer.MIN_VALUE, Integer.MAX_VALUE]}.
     *
     * @throws NullPointerException nếu {@code predicate == null}
     * @throws IllegalArgumentException nếu {@code low >= high}, {@code predicate.test(low)} là {@code true},
     *                                  hoặc {@code predicate.test(high)} là {@code false}
     */
    static int firstTrue(int low, int high, IntPredicate predicate) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(predicate, "predicate");
        if (low >= high || predicate.test(low) || !predicate.test(high)) {
            throw new IllegalArgumentException("expected low < high, false at low, and true at high");
        }
        while ((long) high - low > 1) {
            int middle = (int) ((long) low + ((long) high - low) / 2);
            if (predicate.test(middle)) high = middle;
            else low = middle;
        }
        return high;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Binary search cần dữ liệu được sắp theo một thứ tự phù hợp hoặc predicate đơn điệu trên miền tìm kiếm.
 * Invariant giúp mỗi lần loại bỏ một nửa miền vẫn giữ được vị trí đáp án.
 * Nếu thứ tự hoặc tính đơn điệu không đúng, đáp án có thể nằm trong phần đã loại.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Tìm một occurrence có thể trả về bất cứ vị trí nào có giá trị bằng target.
 * Lower bound trả về vị trí đầu tiên có giá trị lớn hơn hoặc bằng target, kể cả khi có phần tử trùng.
 * Nếu mọi giá trị nhỏ hơn target, kết quả là độ dài mảng, tức điểm chèn ở cuối.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Khi còn hai ứng viên, midpoint có thể bằng low; cập nhật low = midpoint không làm miền nhỏ đi.
 * Vòng lặp tiếp tục xử lý đúng miền cũ và không kết thúc.
 * Cập nhật biên phải loại midpoint khỏi miền đang xét hoặc chuyển sang interval half-open nhất quán, đồng thời tránh tràn (low + high) / 2.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Binary search trên đáp án không hợp lệ nếu predicate không đơn điệu theo thứ tự đáp án.
 * Khi trạng thái đúng rồi sai rồi lại đúng, việc loại một nửa có thể loại mất nghiệm.
 * Cần chứng minh tính đơn điệu trước khi áp dụng cách tìm này.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Với lower bound, không có phần tử thỏa điều kiện thì trả về điểm chèn n, ngay sau phần tử cuối.
 * Đây là vị trí chứ không phải một index hợp lệ để đọc phần tử.
 * Với predicate trên miền riêng, sentinel cần theo quy ước của bài toán và caller phải xử lý nhất quán.
 * SOLUTION-END
 */
