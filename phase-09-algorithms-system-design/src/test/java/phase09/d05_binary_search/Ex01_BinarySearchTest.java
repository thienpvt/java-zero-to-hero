package phase09.d05_binary_search;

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
class Ex01_BinarySearchTest {

    @Test
    @DisplayName("Q2 dự đoán: lowerBound trả vị trí đầu tiên còn Arrays.binarySearch trả vị trí giữa bất kỳ")
    void q02_duDoan_lowerBoundVaArraysBinarySearchTrenMangTrung() {
        int[] values = {1, 2, 2, 2, 5};
        int lower = Ex01_BinarySearch.lowerBound(values, 2);
        int anyMatch = Arrays.binarySearch(values, 2);

        assertPrediction("Q2_LOWER_BOUND_OF_2",
                lower, Ex01_BinarySearch.Q2_LOWER_BOUND_OF_2,
                "lowerBound luôn trả về chỉ số đầu tiên có giá trị >= 2.");
        assertPrediction("Q2_ARRAYS_BINARY_SEARCH_OF_2",
                anyMatch, Ex01_BinarySearch.Q2_ARRAYS_BINARY_SEARCH_OF_2,
                "Arrays.binarySearch với 5 phần tử kiểm tra ngay phần tử giữa index 2 trước tiên.");
    }

    @Test
    @DisplayName("Q3 dự đoán: phép (low + high) / 2 tràn int thành số âm")
    void q03_duDoan_midpointBiTranInt() {
        int a = 1_500_000_000;
        int b = 1_500_000_000;
        int overflowed = (a + b) / 2;

        assertPrediction("Q3_OVERFLOWED_MIDPOINT",
                overflowed, Ex01_BinarySearch.Q3_OVERFLOWED_MIDPOINT,
                "1_500_000_000 + 1_500_000_000 = 3_000_000_000L, vượt 2^31 - 1 nên quay vòng thành -1_294_967_296 trước khi chia 2.");
    }

    @Test
    @DisplayName("Q5 binary search trên đáp án minCapacityToShipWithinDays khớp biên và oracle")
    void q05_minCapacityToShipWithinDays_khopBienVaOracle() {
        assertEquals(15, Ex01_BinarySearch.minCapacityToShipWithinDays(new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10}, 5));
        assertEquals(6, Ex01_BinarySearch.minCapacityToShipWithinDays(new int[]{3, 2, 2, 4, 1, 4}, 3));
        assertEquals(10, Ex01_BinarySearch.minCapacityToShipWithinDays(new int[]{10}, 1));
        assertEquals(5, Ex01_BinarySearch.minCapacityToShipWithinDays(new int[]{5, 5, 5}, 10));

        Random random = new Random(9055);
        for (int trial = 0; trial < 150; trial++) {
            int[] weights = new int[1 + random.nextInt(12)];
            for (int i = 0; i < weights.length; i++) weights[i] = 1 + random.nextInt(15);
            int maxDays = 1 + random.nextInt(weights.length + 2);
            assertEquals(bruteForceShipCapacity(weights, maxDays),
                    Ex01_BinarySearch.minCapacityToShipWithinDays(weights, maxDays));
        }

        assertThrows(NullPointerException.class, () -> Ex01_BinarySearch.minCapacityToShipWithinDays(null, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_BinarySearch.minCapacityToShipWithinDays(new int[0], 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_BinarySearch.minCapacityToShipWithinDays(new int[]{1, 2}, 0));
        assertThrows(IllegalArgumentException.class, () -> Ex01_BinarySearch.minCapacityToShipWithinDays(new int[]{1, 0, 2}, 2));
    }

    @Test
    @DisplayName("B1 lower bound xử lý mảng rỗng, phần tử trùng, mảng chưa sort và biên")
    void b01_lowerBoundBoundaries() {
        assertEquals(0, Ex01_BinarySearch.lowerBound(new int[0], 9));
        assertEquals(0, Ex01_BinarySearch.lowerBound(new int[]{2, 2, 3}, 1));
        assertEquals(0, Ex01_BinarySearch.lowerBound(new int[]{2, 2, 3}, 2));
        assertEquals(1, Ex01_BinarySearch.lowerBound(new int[]{1, 2, 2, 3}, 2));
        assertEquals(4, Ex01_BinarySearch.lowerBound(new int[]{1, 2, 2, 3}, 9));
        assertEquals(1, Ex01_BinarySearch.lowerBound(new int[]{Integer.MIN_VALUE, Integer.MAX_VALUE}, Integer.MAX_VALUE));
        int[] sorted = {1, 2, 2, 3};
        assertEquals(1, Ex01_BinarySearch.lowerBound(sorted, 2));
        assertEquals(1, sorted[0]);
        assertEquals(2, sorted[1]);
        assertThrows(NullPointerException.class, () -> Ex01_BinarySearch.lowerBound(null, 0));
        assertThrows(IllegalArgumentException.class, () -> Ex01_BinarySearch.lowerBound(new int[]{3, 1}, 2));
    }

    @Test
    @DisplayName("B1 firstTrue tìm đúng biên và không tràn midpoint")
    void b01_firstTrueBoundaries() {
        assertEquals(1, Ex01_BinarySearch.firstTrue(0, 1, value -> value >= 1));
        assertEquals(0, Ex01_BinarySearch.firstTrue(-4, 0, value -> value >= 0));
        assertEquals(9, Ex01_BinarySearch.firstTrue(0, 9, value -> value >= 9));
        assertEquals(0, Ex01_BinarySearch.firstTrue(Integer.MIN_VALUE, 0, value -> value >= 0));
        assertEquals(Integer.MAX_VALUE,
                Ex01_BinarySearch.firstTrue(Integer.MIN_VALUE, Integer.MAX_VALUE, value -> value == Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> Ex01_BinarySearch.firstTrue(1, 1, value -> value > 0));
        assertThrows(IllegalArgumentException.class, () -> Ex01_BinarySearch.firstTrue(0, 3, value -> value >= 0));
        assertThrows(IllegalArgumentException.class, () -> Ex01_BinarySearch.firstTrue(0, 3, value -> value > 3));
        assertThrows(NullPointerException.class, () -> Ex01_BinarySearch.firstTrue(0, 1, null));
    }

    @Test
    @DisplayName("B1 lower bound khớp oracle tuyến tính với seed cố định")
    void b01_lowerBoundMatchesLinearOracle() {
        Random random = new Random(905);
        for (int trial = 0; trial < 300; trial++) {
            int[] values = new int[random.nextInt(30)];
            for (int i = 0; i < values.length; i++) values[i] = random.nextInt(21) - 10;
            Arrays.sort(values);
            int target = random.nextInt(25) - 12;
            int expected = 0;
            while (expected < values.length && values[expected] < target) expected++;
            assertEquals(expected, Ex01_BinarySearch.lowerBound(values, target));
        }
    }

    private int bruteForceShipCapacity(int[] weights, int maxDays) {
        int cap = 0;
        int sum = 0;
        for (int w : weights) {
            cap = Math.max(cap, w);
            sum += w;
        }
        while (cap < sum) {
            int days = 1, load = 0;
            for (int w : weights) {
                if (load + w > cap) {
                    days++;
                    load = 0;
                }
                load += w;
            }
            if (days <= maxDays) return cap;
            cap++;
        }
        return sum;
    }
}
