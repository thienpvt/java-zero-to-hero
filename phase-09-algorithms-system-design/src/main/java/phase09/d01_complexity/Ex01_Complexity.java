package phase09.d01_complexity;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Độ phức tạp và cách kiểm chứng.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 1, câu 1–5.
 * Cần làm trước: ôn vòng lặp, mảng và phép cộng số nguyên trong Java.
 * Cách làm: điền hằng số dự đoán, cài đặt TODO, ghi câu trả lời ngắn vào ANSWER tương ứng; chạy toàn bộ test trong Ex01_ComplexityTest.
 * <p>
 * Q1 [DỰ ĐOÁN + CODE + TỰ TRẢ LỜI] Vì sao hai vòng lặp lồng nhau không phải lúc nào cũng O(n²)?
 *   Bắt đầu: đọc {@link #countMonotonicTwoPointerOps(int)}, điền {@code Q1_MONOTONIC_INNER_OPS_FOR_100}, rồi cài đặt hàm.
 *   Tra cứu: xem lại mục 1 của tài liệu nguồn; theo dõi biến {@code j} không bao giờ giảm qua các vòng {@code i}.
 *   Hoàn thành khi: test q01_* xanh; phân biệt được vòng trong chạy cố định/đơn điệu (tổng O(n)) với phụ thuộc n (O(n²)).
 * <p>
 * Q2 [TỰ TRẢ LỜI] Amortized complexity khác expected complexity thế nào?
 *   Bắt đầu: viết điều kiện lấy trung bình cho mỗi khái niệm.
 *   Tra cứu: mục 1 tài liệu nguồn; đối chiếu chuỗi thao tác với phân phối xác suất.
 *   Hoàn thành khi: nêu được amortized không cần giả định xác suất còn expected cần mô hình xác suất.
 * <p>
 * Q3 [TỰ TRẢ LỜI] HashMap có bảo đảm lookup worst-case O(1) không?
 *   Bắt đầu: phân biệt expected với worst-case và xét collision.
 *   Tra cứu: Java 21 HashMap API cùng mục 1 tài liệu nguồn.
 *   Hoàn thành khi: giải thích được lookup trung bình/expected không phải cam kết worst-case O(1).
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] O(n log n) tăng thế nào so với O(n²) khi n lớn?
 *   Bắt đầu: tính giá trị {@code n * log2(n)}, {@code n²} và tỉ lệ {@code n² / (n * log2(n))} tại {@code n = 1024}; điền các hằng số Q4_*.
 *   Tra cứu: {@code log2(1024) = 10}; chạy test q04_* để đối chiếu.
 *   Hoàn thành khi: test q04_* xanh; chỉ ra tỷ lệ tăng theo {@code n / log n} và giải thích n² vượt xa n log n khi n lớn.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Khi nào benchmark không đủ để chứng minh thuật toán phù hợp?
 *   Bắt đầu: liệt kê giới hạn của input, môi trường và phép đo.
 *   Tra cứu: mục 1 tài liệu nguồn; so sánh bằng chứng benchmark với phân tích độ phức tạp.
 *   Hoàn thành khi: nêu được benchmark không chứng minh tính đúng hay worst-case cho mọi input.
 * <p>
 * B1 [CODE]: cài {@link #countPairsQuadratic(int[], int)}, {@link #countPairsLinear(int[], int)} và {@link #experimentReport(int)}; chạy test b01_*.
 */
class Ex01_Complexity {

    // Q1 — kịch bản: gọi countMonotonicTwoPointerOps(100), trong đó j chỉ tăng đơn điệu từ 0 đến n - 1
    // xuyên suốt mọi vòng i = 0..n-1. Dự đoán tổng số lần thân vòng lặp while thực thi.
    static final Long Q1_MONOTONIC_INNER_OPS_FOR_100 = 100L; // SOLUTION-VALUE

    // Q4 — kịch bản: n = 1024 (nên log2(n) = 10). Điền giá trị n * log2(n), n^2 và phần nguyên của n^2 / (n * log2(n)).
    static final Long Q4_N_LOG2_N_AT_1024 = 10_240L; // SOLUTION-VALUE
    static final Long Q4_N_SQUARED_AT_1024 = 1_048_576L; // SOLUTION-VALUE
    static final Integer Q4_RATIO_FLOOR_AT_1024 = 102; // SOLUTION-VALUE

    /**
     * Đếm tổng số lần thân vòng lặp trong thực thi khi con trỏ {@code j} chỉ tiến đơn điệu
     * xuyên suốt mọi bước {@code i} từ {@code 0} tới {@code n - 1}.
     * Chứng minh hai vòng lặp lồng nhau có thể có chi phí tổng {@code O(n)} thay vì {@code O(n²)}.
     *
     * @throws IllegalArgumentException nếu {@code n < 0}
     */
    static long countMonotonicTwoPointerOps(int n) {
        // SOLUTION-BEGIN throw Q1
        if (n < 0) throw new IllegalArgumentException("n must be nonnegative");
        long innerOps = 0;
        int j = 0;
        for (int i = 0; i < n; i++) {
            while (j <= i && j < n) {
                j++;
                innerOps++;
            }
        }
        return innerOps;
        // SOLUTION-END
    }

    /**
     * Đếm số cặp chỉ số {@code 0 <= i < j < values.length} thỏa {@code (long) values[i] + values[j] == target}
     * bằng vét cạn {@code O(n²)} dùng phép cộng {@code long} để tránh tràn {@code int}.
     *
     * @throws NullPointerException nếu {@code values == null}
     */
    static long countPairsQuadratic(int[] values, int target) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(values, "values");
        long count = 0;
        for (int i = 0; i < values.length; i++) {
            for (int j = i + 1; j < values.length; j++) {
                if ((long) values[i] + values[j] == target) count++;
            }
        }
        return count;
        // SOLUTION-END
    }

    /**
     * Đếm số cặp chỉ số {@code 0 <= i < j < values.length} thỏa {@code (long) values[i] + values[j] == target}
     * trong thời gian kỳ vọng {@code O(n)} bằng bảng băm và phép trừ {@code long} tránh tràn {@code int}.
     *
     * @throws NullPointerException nếu {@code values == null}
     */
    static long countPairsLinear(int[] values, int target) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(values, "values");
        Map<Integer, Long> seen = new HashMap<>();
        long pairs = 0;
        for (int value : values) {
            long complement = (long) target - value;
            if (complement >= Integer.MIN_VALUE && complement <= Integer.MAX_VALUE) {
                pairs += seen.getOrDefault((int) complement, 0L);
            }
            seen.merge(value, 1L, Long::sum);
        }
        return pairs;
        // SOLUTION-END
    }

    /**
     * Trả về chuỗi thống kê số thao tác lý thuyết theo định dạng chính xác
     * {@code "n=" + n + "; quadratic=" + ((long) n * (n - 1) / 2) + "; linear=" + n}.
     *
     * @throws IllegalArgumentException nếu {@code n < 0}
     */
    static String experimentReport(int n) {
        // SOLUTION-BEGIN throw B1
        if (n < 0) throw new IllegalArgumentException("n must be nonnegative");
        long quadratic = (long) n * (n - 1) / 2;
        return "n=" + n + "; quadratic=" + quadratic + "; linear=" + n;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Hai vòng lặp lồng nhau không tự động tạo n lần lặp ở mỗi tầng.
 * Nếu vòng trong chạy số lần cố định hoặc con trỏ vòng trong chỉ tiến đơn điệu tối đa n bước trên toàn bộ quá trình, tổng vẫn O(n).
 * Phải đếm tổng số lần thực thi theo kích thước input thay vì nhìn bề ngoài số vòng lặp.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Amortized phân bố tổng chi phí chuỗi thao tác lên mỗi thao tác trong chuỗi.
 * Expected complexity là kỳ vọng theo phân phối xác suất đầu vào hoặc ngẫu nhiên hóa.
 * Amortized không đòi giả định xác suất; expected thì cần mô hình xác suất rõ.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không. HashMap thường có lookup expected O(1), nhưng collision có thể làm worst-case lớn hơn.
 * Không xem O(1) trung bình là bảo đảm cho từng input.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * n log n tăng chậm hơn n² vì tỷ lệ n²/(n log n) tăng theo n/log n.
 * Với n đủ lớn, thuật toán O(n log n) xử lý input lớn hiệu quả hơn O(n²), dù hằng số thực tế vẫn quan trọng.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Benchmark đo một tập input trên một môi trường, có thể bị ảnh hưởng bởi JIT, warmup và tải hệ thống.
 * Nó không chứng minh tính đúng, worst-case hay giới hạn tài nguyên cho mọi input.
 * Dùng phân tích và test bổ sung; benchmark là bằng chứng thực nghiệm có phạm vi.
 * SOLUTION-END
 */
