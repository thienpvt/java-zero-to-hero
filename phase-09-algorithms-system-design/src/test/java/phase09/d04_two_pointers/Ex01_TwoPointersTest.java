package phase09.d04_two_pointers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_TwoPointersTest {

    @Test
    @DisplayName("Q2 dự đoán: số âm làm co cửa sổ tham lam bỏ lỡ đoạn ngắn nhất thực tế")
    void q02_duDoan_soAmPhaVoTinhDonDieuCuaSo() {
        int actualA = bruteForceWindow(new int[]{2, -1, 2}, 3L);
        assertPrediction("Q2_SHORTEST_LEN_ON_2_NEG1_2",
                actualA, Ex01_TwoPointers.Q2_SHORTEST_LEN_ON_2_NEG1_2,
                "Đoạn [2, -1, 2] có tổng 3 với độ dài 3; không có đoạn con ngắn hơn đạt tổng >= 3.");

        int[] b = {3, -1, 2, 2};
        int actualB = bruteForceWindow(b, 4L);
        assertEquals(3, naiveGreedyWindow(b, 4L));
        assertPrediction("Q2_SHORTEST_LEN_ON_3_NEG1_2_2",
                actualB, Ex01_TwoPointers.Q2_SHORTEST_LEN_ON_3_NEG1_2_2,
                "Co cửa sổ tham lam cho ra 3 vì dừng sau khi bỏ 3, nhưng [2, 2] ở cuối có tổng 4 và độ dài 2.");
    }

    @Test
    @DisplayName("B1 tìm cặp đầu tiên theo chỉ số và cửa sổ ngắn nhất")
    void b01_findsPairsAndMinimumWindow() {
        assertArrayEquals(new int[]{0, 1}, Ex01_TwoPointers.pairSumSorted(new int[]{1, 2, 2, 3}, 3));
        assertArrayEquals(new int[]{0, 1}, Ex01_TwoPointers.pairSumSorted(new int[]{2, 2, 9}, 4));
        assertArrayEquals(new int[]{0, 2}, Ex01_TwoPointers.pairSumSorted(new int[]{1, 1, 5}, 6));
        assertArrayEquals(new int[]{-1, -1}, Ex01_TwoPointers.pairSumSorted(new int[]{1, 2, 4}, 10));
        assertArrayEquals(new int[]{-1, -1}, Ex01_TwoPointers.pairSumSorted(new int[0], 0));
        assertArrayEquals(new int[]{0, 1}, Ex01_TwoPointers.pairSumSorted(new int[]{Integer.MIN_VALUE, Integer.MAX_VALUE}, -1));
        assertEquals(2, Ex01_TwoPointers.minWindowLength(new int[]{2, 3, 1, 2, 4, 3}, 7));
        assertEquals(0, Ex01_TwoPointers.minWindowLength(new int[]{1, 1}, 5));
        assertEquals(0, Ex01_TwoPointers.minWindowLength(new int[0], 1));
    }

    @Test
    @DisplayName("B1 trả cặp nhỏ nhất theo chỉ số so với oracle vét cạn")
    void b01_pairMatchesBruteForceOracle() {
        Random random = new Random(905);
        for (int trial = 0; trial < 300; trial++) {
            int[] values = new int[random.nextInt(13)];
            for (int i = 0; i < values.length; i++) values[i] = random.nextInt(11) - 5;
            Arrays.sort(values);
            int target = random.nextInt(21) - 10;
            assertArrayEquals(bruteForcePair(values, target), Ex01_TwoPointers.pairSumSorted(values, target));
        }
    }

    @Test
    @DisplayName("B1 cửa sổ tuyến tính khớp oracle vét cạn có seed và từ chối input sai contract")
    void b01_minimumWindowMatchesBruteForceOracle() {
        Random random = new Random(904);
        for (int trial = 0; trial < 300; trial++) {
            int[] values = new int[random.nextInt(13)];
            for (int i = 0; i < values.length; i++) values[i] = random.nextInt(8);
            long target = 1 + random.nextInt(22);
            assertEquals(bruteForceWindow(values, target), Ex01_TwoPointers.minWindowLength(values, target));
        }
        assertThrows(NullPointerException.class, () -> Ex01_TwoPointers.pairSumSorted(null, 0));
        assertThrows(NullPointerException.class, () -> Ex01_TwoPointers.minWindowLength(null, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_TwoPointers.pairSumSorted(new int[]{2, 1}, 3));
        assertThrows(IllegalArgumentException.class, () -> Ex01_TwoPointers.minWindowLength(new int[]{1, -1}, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_TwoPointers.minWindowLength(new int[]{1}, 0));
    }

    private int naiveGreedyWindow(int[] values, long target) {
        int start = 0, minimum = Integer.MAX_VALUE;
        long sum = 0;
        for (int end = 0; end < values.length; end++) {
            sum += values[end];
            while (sum >= target) {
                minimum = Math.min(minimum, end - start + 1);
                sum -= values[start++];
            }
        }
        return minimum == Integer.MAX_VALUE ? 0 : minimum;
    }

    private int[] bruteForcePair(int[] values, int target) {
        for (int i = 0; i < values.length; i++) {
            for (int j = i + 1; j < values.length; j++) {
                if ((long) values[i] + values[j] == target) return new int[]{i, j};
            }
        }
        return new int[]{-1, -1};
    }

    private int bruteForceWindow(int[] values, long target) {
        int minimum = Integer.MAX_VALUE;
        for (int start = 0; start < values.length; start++) {
            long sum = 0;
            for (int end = start; end < values.length; end++) {
                sum += values[end];
                if (sum >= target) minimum = Math.min(minimum, end - start + 1);
            }
        }
        return minimum == Integer.MAX_VALUE ? 0 : minimum;
    }
}
