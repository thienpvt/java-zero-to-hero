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
    static final Integer Q1_PARTITION_COUNT = null;

    // Q2 — Giá trị buggyFee(100) trả về do viết nhầm '<' thay vì '<='.
    static final Integer Q2_BUGGY_FEE_AT_100 = null;

    // Q5 — Chỉ test giá trị giữa miền (50, 250, 800) có phát hiện được lỗi < vs <= trong buggyFee không?
    static final Boolean Q5_MID_PARTITION_CATCHES_LT_VS_LE = null;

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
        throw new UnsupportedOperationException("TODO Q3");
    }

    public static int calculateTierFee(int amount) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    public static EligibilitySummary evaluateBatchEligibility(List<Integer> quantities) {
        throw new UnsupportedOperationException("TODO Q4");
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
