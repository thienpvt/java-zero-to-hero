package phase09.d01_complexity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ComplexityTest {

    @Test
    @DisplayName("Q1 hai vòng lặp lồng nhau đơn điệu vẫn chạy O(n)")
    void q01_countMonotonicTwoPointerOps_tuyenTinhTheoN() {
        assertEquals(0L, Ex01_Complexity.countMonotonicTwoPointerOps(0));
        assertEquals(1L, Ex01_Complexity.countMonotonicTwoPointerOps(1));
        assertEquals(100L, Ex01_Complexity.countMonotonicTwoPointerOps(100));
        assertEquals(10_000L, Ex01_Complexity.countMonotonicTwoPointerOps(10_000));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Complexity.countMonotonicTwoPointerOps(-1));
    }

    @Test
    @DisplayName("Q1 dự đoán: tổng số lần chạy vòng trong với n = 100")
    void q01_duDoan_soLanChayVongTrongMonotonic() {
        long actual = Ex01_Complexity.countMonotonicTwoPointerOps(100);
        assertPrediction("Q1_MONOTONIC_INNER_OPS_FOR_100",
                actual, Ex01_Complexity.Q1_MONOTONIC_INNER_OPS_FOR_100,
                "Con trỏ j không bao giờ lùi lại; qua toàn bộ 100 bước của i, j chỉ tăng từ 0 lên 100.");
    }

    @Test
    @DisplayName("Q4 dự đoán: so sánh n*log2(n) và n^2 tại n = 1024")
    void q04_duDoan_soSanhTangTruongTai1024() {
        long n = 1024L;
        long nLog2N = n * 10L;
        long nSquared = n * n;
        int ratioFloor = (int) (nSquared / nLog2N);

        assertPrediction("Q4_N_LOG2_N_AT_1024",
                nLog2N, Ex01_Complexity.Q4_N_LOG2_N_AT_1024,
                "1024 = 2^10 nên log2(1024) = 10; tính 1024 * 10.");
        assertPrediction("Q4_N_SQUARED_AT_1024",
                nSquared, Ex01_Complexity.Q4_N_SQUARED_AT_1024,
                "Tính 1024L * 1024L.");
        assertPrediction("Q4_RATIO_FLOOR_AT_1024",
                ratioFloor, Ex01_Complexity.Q4_RATIO_FLOOR_AT_1024,
                "Chia nguyên n^2 / (n * log2(n)) = 1024 / 10.");
    }

    @Test
    @DisplayName("B1 đếm cặp theo vị trí, kể cả giá trị trùng và cực trị int")
    void b01_countsDistinctPositionsAndDuplicates() {
        int[] values = {2, 2, 2, 7, -3};
        assertEquals(4L, Ex01_Complexity.countPairsQuadratic(values, 4));
        assertEquals(4L, Ex01_Complexity.countPairsLinear(values, 4));
        assertEquals(1L, Ex01_Complexity.countPairsLinear(new int[]{Integer.MAX_VALUE, Integer.MIN_VALUE, 0}, -1));
        assertEquals(0L, Ex01_Complexity.countPairsQuadratic(new int[0], 0));
        assertEquals("n=4; quadratic=6; linear=4", Ex01_Complexity.experimentReport(4));
        assertEquals("n=0; quadratic=0; linear=0", Ex01_Complexity.experimentReport(0));
    }

    @Test
    @DisplayName("B1 đối chiếu cách tuyến tính với vét cạn có seed và kiểm tra biên lỗi")
    void b01_linearMatchesQuadraticOracle() {
        Random random = new Random(901);
        for (int trial = 0; trial < 300; trial++) {
            int[] values = new int[random.nextInt(13)];
            for (int i = 0; i < values.length; i++) values[i] = random.nextInt(11) - 5;
            int target = random.nextInt(21) - 10;
            assertEquals(Ex01_Complexity.countPairsQuadratic(values, target),
                    Ex01_Complexity.countPairsLinear(values, target));
        }
        assertThrows(NullPointerException.class, () -> Ex01_Complexity.countPairsQuadratic(null, 0));
        assertThrows(NullPointerException.class, () -> Ex01_Complexity.countPairsLinear(null, 0));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Complexity.experimentReport(-1));
    }
}
