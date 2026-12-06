package phase09.d12_dynamic_programming;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_DynamicProgrammingTest {

    @Test
    @DisplayName("Q4 minPathCostGrid: 1D DP O(cols) xử lý lưới chuẩn, 1x1, tràn int dùng long và từ chối input sai")
    void q04_minPathCostGridSpaceOptimizedAndOverflowSafe() {
        int[][] grid = {
                {1, 3, 1},
                {1, 5, 1},
                {4, 2, 1}
        };
        assertEquals(7L, Ex01_DynamicProgramming.minPathCostGrid(grid));
        assertEquals(42L, Ex01_DynamicProgramming.minPathCostGrid(new int[][]{{42}}));
        assertEquals(
                2L * Integer.MAX_VALUE,
                Ex01_DynamicProgramming.minPathCostGrid(new int[][]{{Integer.MAX_VALUE, Integer.MAX_VALUE}}));

        assertThrows(NullPointerException.class, () -> Ex01_DynamicProgramming.minPathCostGrid(null));
        assertThrows(NullPointerException.class, () -> Ex01_DynamicProgramming.minPathCostGrid(new int[][]{null}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minPathCostGrid(new int[0][]));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minPathCostGrid(new int[][]{{}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minPathCostGrid(new int[][]{{1}, {1, 2}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minPathCostGrid(new int[][]{{1, -1}}));
    }

    @Test
    @DisplayName("Q5 dự đoán: cộng mù vào sentinel Integer.MAX_VALUE gây tràn thành Integer.MIN_VALUE")
    void q05_unreachableSentinelOverflowPrediction() {
        int brokenSentinel = Integer.MAX_VALUE;
        int brokenTransition = brokenSentinel + 1;
        assertPrediction("Q5_SENTINEL_PLUS_ONE_OVERFLOW",
                brokenTransition, Ex01_DynamicProgramming.Q5_SENTINEL_PLUS_ONE_OVERFLOW,
                "Integer.MAX_VALUE + 1 wrap về Integer.MIN_VALUE.");
        assertPrediction("Q5_UNREACHABLE_MISTAKEN_AS_SMALLER",
                brokenTransition < 10, Ex01_DynamicProgramming.Q5_UNREACHABLE_MISTAKEN_AS_SMALLER,
                "Vì Integer.MIN_VALUE < 10, Math.min sẽ chọn nhầm trạng thái unreachable làm tối ưu.");
    }

    @Test
    @DisplayName("B1 minCoins: xử lý 0, vô nghiệm, tie-break từ điển nhỏ nhất và mệnh giá Integer.MAX_VALUE")
    void b01_minCoinsHandlesZeroImpossibleTiesAndLargeDenominations() {
        assertEquals(Optional.of(List.of()), Ex01_DynamicProgramming.minCoins(new int[]{1, 3}, 0));
        assertEquals(Optional.empty(), Ex01_DynamicProgramming.minCoins(new int[]{4, 6}, 5));
        assertEquals(Optional.of(List.of(4)), Ex01_DynamicProgramming.minCoins(new int[]{1, 3, 4}, 4));
        assertEquals(Optional.of(List.of(1, 3)), Ex01_DynamicProgramming.minCoins(new int[]{3, 1}, 4));
        assertEquals(Optional.of(List.of(2, 2, 3)), Ex01_DynamicProgramming.minCoins(new int[]{2, 3}, 7));
        assertEquals(Optional.empty(), Ex01_DynamicProgramming.minCoins(new int[]{Integer.MAX_VALUE}, 10));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minCoins(new int[0], 10_001));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minCoins(new int[33], 0));
    }

    @Test
    @DisplayName("B1 minCoins: đối chiếu recursive oracle trên dữ liệu ngẫu nhiên có seed")
    void b01_minCoinsMatchesIndependentRecursiveOracleForSeededInputs() {
        Random random = new Random(1209);
        for (int trial = 0; trial < 100; trial++) {
            int[] coins = random.ints(random.nextInt(1, 6), 1, 10).distinct().toArray();
            int amount = random.nextInt(21);
            List<Integer> expected = brute(coins, amount, 0);
            assertEquals(Optional.ofNullable(expected), Ex01_DynamicProgramming.minCoins(coins, amount));
        }
    }

    @Test
    @DisplayName("B1 minCoins: kiểm tra precondition trước khi cấp phát và từ chối input sai")
    void b01_minCoinsValidatesBeforeAllocationAndRejectsMalformedInputs() {
        assertEquals(Optional.of(List.of(1)), Ex01_DynamicProgramming.minCoins(new int[]{1}, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minCoins(new int[]{1}, 10_001));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minCoins(new int[]{0}, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minCoins(new int[]{-1}, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minCoins(new int[]{1, 1}, 1));
        assertThrows(NullPointerException.class, () -> Ex01_DynamicProgramming.minCoins(null, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_DynamicProgramming.minCoins(new int[]{1}, -1));
    }

    private static List<Integer> brute(int[] coins, int remaining, int minimumCoin) {
        if (remaining == 0) return new ArrayList<>();
        List<Integer> best = null;
        for (int coin : coins) {
            if (coin < minimumCoin || coin > remaining) continue;
            List<Integer> suffix = brute(coins, remaining - coin, coin);
            if (suffix == null) continue;
            List<Integer> candidate = new ArrayList<>(suffix);
            candidate.add(0, coin);
            if (best == null || candidate.size() < best.size()
                    || (candidate.size() == best.size() && lexicographicallyBefore(candidate, best))) best = candidate;
        }
        return best;
    }

    private static boolean lexicographicallyBefore(List<Integer> left, List<Integer> right) {
        for (int i = 0; i < left.size(); i++) {
            int comparison = Integer.compare(left.get(i), right.get(i));
            if (comparison != 0) return comparison < 0;
        }
        return false;
    }
}
