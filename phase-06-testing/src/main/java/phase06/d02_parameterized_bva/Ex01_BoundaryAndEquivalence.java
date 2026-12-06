package phase06.d02_parameterized_bva;

import java.util.List;

/**
 * Parameterized Tests, Equivalence Partitioning và Boundary Value Analysis
 *
 * <p>Nguồn: 06-testing.md, mục 2 (Parameterized Tests, EP và BVA), câu 1–5.
 * Cần làm trước: d01_junit_lifecycle.
 * Cách làm: điền các dự đoán Q1, Q2, Q5; cài đặt Q3, Q4 và hoàn thành ANSWER Q1–Q5;
 * chạy {@code Ex01_BoundaryAndEquivalenceTest}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code validateDailyQuota(int units)}: hợp lệ khi {@code 1 <= units <= 1000};
 *       nếu {@code units < 1 || units > 1000} ném {@link IllegalArgumentException}.</li>
 *   <li>{@code calculateTierFee(int amount)}:
 *       <ul>
 *         <li>{@code amount <= 0}: ném {@link IllegalArgumentException}.</li>
 *         <li>{@code 1 .. 100}: trả {@code 5}.</li>
 *         <li>{@code 101 .. 500}: trả {@code 12}.</li>
 *         <li>{@code >= 501}: trả {@code 20}.</li>
 *       </ul>
 *   </li>
 *   <li>{@code evaluateBatchEligibility(List<Integer> quantities)}:
 *       <ul>
 *         <li>Nếu {@code quantities == null || quantities.isEmpty()} ném {@link IllegalArgumentException}.</li>
 *         <li>Mỗi phần tử khác {@code null} và nằm trong {@code 1..1000} tính là {@code accepted};
 *             {@code null} hoặc ngoài {@code 1..1000} tính là {@code rejected}.</li>
 *         <li>Trả về {@link EligibilitySummary(int acceptedCount, int rejectedCount)}.</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Equivalence Partitioning giúp giảm số test case thế nào, và miền {@code [1, 1000]} thường chia thành bao nhiêu phân vùng?
 *   Bắt đầu   : xét hàm {@code validateDailyQuota(int units)} với miền hợp lệ {@code 1..1000}.
 *               Nếu chia thành phân vùng dưới ngưỡng ({@code <= 0}), phân vùng hợp lệ ({@code 1..1000})
 *               và phân vùng vượt ngưỡng ({@code >= 1001}), có tổng cộng mấy phân vùng? Điền {@code Q1_PARTITION_COUNT}.
 *   Kiểm chứng: chạy {@code q01_equivalencePartitionCountPrediction} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Boundary Value Analysis tập trung vào những điểm nào để bắt lỗi off-by-one ({@code <} vs {@code <=})?
 *   Bắt đầu   : đọc {@code buggyFee(int amount)} bên dưới. Hàm này viết nhầm {@code amount < 100} thay vì {@code amount <= 100}.
 *               Khi gọi {@code buggyFee(100)}, giá trị sai trả về là bao nhiêu? Điền {@code Q2_BUGGY_FEE_AT_100}.
 *   Kiểm chứng: chạy {@code q02_buggyFeeBoundaryPrediction} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE + TỰ TRẢ LỜI] Cài đặt validator và hàm tính phí theo bậc đúng biên bằng {@code @ParameterizedTest} với {@code @CsvSource}.
 *   Bắt đầu   : cài đặt {@code validateDailyQuota(int)} và {@code calculateTierFee(int)} đúng biên {@code <= 100} và {@code <= 500}.
 *   Kiểm chứng: chạy {@code q03_validateQuotaBoundaries} và {@code q03_calculateTierFeeCsvBoundaries}.
 * <p>
 * Q4 [CODE + TỰ TRẢ LỜI] Khi nào nên dùng {@code @MethodSource} thay cho {@code @CsvSource}?
 *   Bắt đầu   : cài đặt {@code evaluateBatchEligibility(List<Integer>)} theo đúng hợp đồng API để test truyền
 *               {@code List<Integer>} qua {@code @MethodSource}.
 *   Kiểm chứng: chạy {@code q04_evaluateBatchWithMethodSource} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao test chỉ chạy với giá trị giữa miền dễ tạo cảm giác an toàn giả tạo?
 *   Bắt đầu   : kiểm tra {@code buggyFee(50) == 5} và {@code buggyFee(250) == 12}. Nếu bộ test chỉ chọn giá trị
 *               giữa miền ({@code 50}, {@code 250}, {@code 800}), nó có bắt được lỗi {@code <} thay vì {@code <=} ở {@code buggyFee} không?
 *               Điền {@code Q5_MID_PARTITION_CATCHES_LT_VS_LE}.
 *   Kiểm chứng: chạy {@code q05_midPartitionMissesOffByOnePrediction} và viết {@code ANSWER Q5}.
 */
public final class Ex01_BoundaryAndEquivalence {

    private Ex01_BoundaryAndEquivalence() {
    }

    // Q1 — Số phân vùng tương đương cho miền hợp lệ [1, 1000]: dưới ngưỡng, hợp lệ, vượt ngưỡng.
    static final Integer Q1_PARTITION_COUNT = 3; // SOLUTION-VALUE

    // Q2 — Giá trị buggyFee(100) trả về do viết nhầm '<' thay vì '<='.
    static final Integer Q2_BUGGY_FEE_AT_100 = 12; // SOLUTION-VALUE

    // Q5 — Chỉ test giá trị giữa miền (50, 250, 800) có phát hiện được lỗi < vs <= trong buggyFee không?
    static final Boolean Q5_MID_PARTITION_CATCHES_LT_VS_LE = false; // SOLUTION-VALUE

    public record EligibilitySummary(int acceptedCount, int rejectedCount) {
    }

    /** Cho sẵn, chứa lỗi off-by-one có chủ đích để làm bài tập BVA: dùng '<' thay vì '<='. */
    static int buggyFee(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be > 0");
        }
        if (amount < 100) {
            return 5;
        }
        if (amount < 500) {
            return 12;
        }
        return 20;
    }

    public static void validateDailyQuota(int units) {
        // SOLUTION-BEGIN throw Q3
        if (units < 1 || units > 1000) {
            throw new IllegalArgumentException("Daily quota must be within [1, 1000], got: " + units);
        }
        // SOLUTION-END
    }

    public static int calculateTierFee(int amount) {
        // SOLUTION-BEGIN throw Q3
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be > 0");
        }
        if (amount <= 100) {
            return 5;
        }
        if (amount <= 500) {
            return 12;
        }
        return 20;
        // SOLUTION-END
    }

    public static EligibilitySummary evaluateBatchEligibility(List<Integer> quantities) {
        // SOLUTION-BEGIN throw Q4
        if (quantities == null || quantities.isEmpty()) {
            throw new IllegalArgumentException("quantities must not be null or empty");
        }
        int accepted = 0;
        int rejected = 0;
        for (Integer qty : quantities) {
            if (qty != null && qty >= 1 && qty <= 1000) {
                accepted++;
            } else {
                rejected++;
            }
        }
        return new EligibilitySummary(accepted, rejected);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Equivalence Partitioning nhóm các đầu vào kích hoạt cùng một nhánh xử lý thành các phân vùng để chỉ cần chọn đại diện tiêu biểu thay vì thử mọi số.
 * Miền [1, 1000] tách thành 3 phân vùng: không hợp lệ dưới ngưỡng (<= 0), hợp lệ (1..1000), không hợp lệ vượt ngưỡng (>= 1001).
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Boundary Value Analysis tập trung kiểm tra chính xác các điểm biên và điểm kề sát biên (min-1, min, min+1, max-1, max, max+1), ví dụ 0, 1, 100, 101, 500, 501, 1000, 1001.
 * Ở buggyFee, điều kiện amount < 100 khiến đúng điểm biên 100 bị đẩy sang bậc 2 và trả 12 thay vì 5.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * @ParameterizedTest kết hợp @CsvSource cho phép liệt kê ngắn gọn bảng cặp (input, expected) phủ toàn bộ điểm biên và sát biên trong một test method duy nhất, giúp dễ đọc và tránh trùng lặp code.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * @CsvSource chỉ mạnh với chuỗi và kiểu nguyên thủy đơn giản; khi cần truyền List, object lồng nhau, giá trị null tường minh hoặc kỳ vọng exception theo từng case, @MethodSource trả về Stream<Arguments> sẽ linh hoạt và an toàn kiểu hơn.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Các giá trị nằm giữa phân vùng (như 50, 250, 800) cho cùng một kết quả ở cả hai điều kiện < và <=, nên test vẫn xanh và che giấu lỗi off-by-one cho tới khi người dùng chạm đúng mốc biên trên production.
 * SOLUTION-END
 */
