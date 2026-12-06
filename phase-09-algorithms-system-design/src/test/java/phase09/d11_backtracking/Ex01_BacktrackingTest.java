package phase09.d11_backtracking;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_BacktrackingTest {

    @Test
    @DisplayName("Q2 combinationSumTarget: tổ hợp tái sử dụng ứng viên, cắt nhánh khi vượt target, bất biến và không sửa mảng gốc")
    void q02_combinationSumTargetValidBoundariesAndValidation() {
        int[] candidates = {7, 3, 2, 6};
        List<List<Integer>> actual = Ex01_Backtracking.combinationSumTarget(candidates, 7);
        assertEquals(List.of(List.of(2, 2, 3), List.of(7)), actual);
        assertEquals(List.of(7, 3, 2, 6), Arrays.stream(candidates).boxed().toList());
        assertEquals(List.of(List.of()), Ex01_Backtracking.combinationSumTarget(new int[]{2, 3}, 0));
        assertEquals(List.of(), Ex01_Backtracking.combinationSumTarget(new int[]{4, 6}, 3));
        assertEquals(List.of(), Ex01_Backtracking.combinationSumTarget(new int[0], 5));

        assertThrows(UnsupportedOperationException.class, () -> actual.add(List.of(1)));
        assertThrows(UnsupportedOperationException.class, () -> actual.get(0).add(9));
        assertThrows(NullPointerException.class, () -> Ex01_Backtracking.combinationSumTarget(null, 1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Backtracking.combinationSumTarget(new int[]{2}, -1));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Backtracking.combinationSumTarget(new int[]{0, 2}, 4));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Backtracking.combinationSumTarget(new int[]{-1, 2}, 4));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Backtracking.combinationSumTarget(new int[]{2, 2}, 4));
    }

    @Test
    @DisplayName("Q4 dự đoán: số cặp ngây thơ so với số tổ hợp duy nhất trên [1, 1, 2], k = 2")
    void q04_duplicateInputPruningPrediction() {
        int[] sample = {1, 1, 2};
        List<List<Integer>> naive = new ArrayList<>();
        for (int i = 0; i < sample.length; i++) {
            for (int j = i + 1; j < sample.length; j++) {
                naive.add(List.of(sample[i], sample[j]));
            }
        }
        assertPrediction("Q4_NAIVE_PAIR_COUNT_WITH_DUPLICATES",
                naive.size(), Ex01_Backtracking.Q4_NAIVE_PAIR_COUNT_WITH_DUPLICATES,
                "Không skip phần tử trùng ở cùng độ sâu tạo 3 cặp [1,1], [1,2], [1,2].");
        assertPrediction("Q4_UNIQUE_PAIR_COUNT_WITH_PRUNING",
                2, Ex01_Backtracking.Q4_UNIQUE_PAIR_COUNT_WITH_PRUNING,
                "Chỉ có 2 tổ hợp duy nhất là [1, 1] và [1, 2].");
    }

    @Test
    @DisplayName("B1 combinations(n, k): theo thứ tự từ điển, bất biến, xử lý n=0/k=0 và đầu vào âm/k>n")
    void b01_combinationsAreLexicographicAndHandleEmptyAndImpossibleCases() {
        assertEquals(List.of(List.of()), Ex01_Backtracking.combinations(0, 0));
        assertEquals(List.of(List.of(1), List.of(2), List.of(3)), Ex01_Backtracking.combinations(3, 1));
        List<List<Integer>> combos = Ex01_Backtracking.combinations(3, 2);
        assertEquals(List.of(List.of(1, 2), List.of(1, 3), List.of(2, 3)), combos);
        assertThrows(UnsupportedOperationException.class, () -> combos.add(List.of()));
        assertThrows(UnsupportedOperationException.class, () -> combos.get(0).add(9));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Backtracking.combinations(2, 3));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Backtracking.combinations(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Backtracking.combinations(2, -1));
    }

    @Test
    @DisplayName("B1 combinations(values, k): bỏ trùng đầu vào, không sửa mảng gốc và trả List bất biến")
    void b01_duplicateValuesGenerateOnlyUniqueCombinations() {
        int[] values = {2, 1, 2, 1};
        List<List<Integer>> unique = Ex01_Backtracking.combinations(values, 2);
        assertEquals(List.of(List.of(1, 1), List.of(1, 2), List.of(2, 2)), unique);
        assertEquals(List.of(List.of(4, 4)), Ex01_Backtracking.combinations(new int[]{4, 4}, 2));
        assertEquals(List.of(List.of()), Ex01_Backtracking.combinations(new int[]{1, 1}, 0));
        assertEquals(List.of(2, 1, 2, 1), Arrays.stream(values).boxed().toList());
        assertThrows(UnsupportedOperationException.class, () -> unique.add(List.of()));
        assertThrows(UnsupportedOperationException.class, () -> unique.get(0).add(9));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_Backtracking.combinations(new int[]{1}, 2));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_Backtracking.combinations(new int[]{1}, -1));
        assertThrows(NullPointerException.class, () -> Ex01_Backtracking.combinations(null, 0));
    }
}
