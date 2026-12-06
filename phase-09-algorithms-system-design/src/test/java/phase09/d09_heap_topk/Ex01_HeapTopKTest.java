package phase09.d09_heap_topk;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_HeapTopKTest {

    @Test
    @DisplayName("Q1 dự đoán: root mặc định của PriorityQueue là phần tử nhỏ nhất")
    void q01_defaultPriorityQueuePeek() {
        PriorityQueue<Integer> pq = new PriorityQueue<>(List.of(5, 1, 9));
        assertPrediction("Q1_DEFAULT_PQ_PEEK",
                pq.peek(), Ex01_HeapTopK.Q1_DEFAULT_PQ_PEEK,
                "PriorityQueue mặc định của Java là min-heap theo natural ordering.");
    }

    @Test
    @DisplayName("Q4 dự đoán: comparator trừ (a - b) overflow với Integer.MIN_VALUE và 1")
    void q04_subtractionComparatorOverflow() {
        int a = Integer.MIN_VALUE;
        int b = 1;
        int diff = a - b;
        assertPrediction("Q4_BROKEN_SUBTRACTION_RESULT",
                diff, Ex01_HeapTopK.Q4_BROKEN_SUBTRACTION_RESULT,
                "Integer.MIN_VALUE - 1 wrap sang Integer.MAX_VALUE.");
        assertPrediction("Q4_BROKEN_COMPARATOR_CLAIMS_MIN_GREATER_THAN_ONE",
                diff > 0, Ex01_HeapTopK.Q4_BROKEN_COMPARATOR_CLAIMS_MIN_GREATER_THAN_ONE,
                "Kết quả > 0 khiến comparator tưởng sai rằng Integer.MIN_VALUE > 1.");
    }

    @Test
    @DisplayName("Q5 topKFrequentWords: sắp theo frequency DESC rồi word ASC và trả List bất biến")
    void q05_topKFrequentWordsTieBreakAndValidation() {
        List<String> words = List.of("beta", "alpha", "beta", "alpha", "gamma", "delta", "gamma");
        List<String> top2 = Ex01_HeapTopK.topKFrequentWords(words, 2);
        assertEquals(List.of("alpha", "beta"), top2);
        assertEquals(List.of("alpha", "beta", "gamma", "delta"),
                Ex01_HeapTopK.topKFrequentWords(words, 4));
        assertEquals(List.of(), Ex01_HeapTopK.topKFrequentWords(words, 0));
        assertThrows(UnsupportedOperationException.class, () -> top2.add("z"));
        assertThrows(IllegalArgumentException.class, () -> Ex01_HeapTopK.topKFrequentWords(words, 5));
        assertThrows(IllegalArgumentException.class, () -> Ex01_HeapTopK.topKFrequentWords(words, -1));
        assertThrows(NullPointerException.class, () -> Ex01_HeapTopK.topKFrequentWords(null, 0));
        assertThrows(NullPointerException.class,
                () -> Ex01_HeapTopK.topKFrequentWords(Arrays.asList("a", null), 0));
    }

    @Test
    @DisplayName("B1 topK: xử lý biên, trùng lặp, số nguyên cực trị và từ chối input sai")
    void b01_topKHandlesBoundariesDuplicatesAndIntegerExtremes() {
        assertEquals(List.of(), Ex01_HeapTopK.topK(new int[]{1}, 0));
        assertEquals(List.of(9, 9, 4), Ex01_HeapTopK.topK(new int[]{4, 9, 9, 2}, 3));
        assertEquals(List.of(Integer.MAX_VALUE, 0, Integer.MIN_VALUE),
                Ex01_HeapTopK.topK(new int[]{Integer.MIN_VALUE, Integer.MAX_VALUE, 0}, 3));
        assertThrows(IllegalArgumentException.class, () -> Ex01_HeapTopK.topK(new int[]{1}, 2));
        assertThrows(IllegalArgumentException.class, () -> Ex01_HeapTopK.topK(new int[]{1}, -1));
        assertThrows(NullPointerException.class, () -> Ex01_HeapTopK.topK(null, 0));
    }

    @Test
    @DisplayName("B1 topK: đối chiếu sort oracle trên dữ liệu ngẫu nhiên có seed")
    void b01_topKMatchesSortOracleForSeededArrays() {
        Random random = new Random(912);
        for (int trial = 0; trial < 200; trial++) {
            int[] values = random.ints(random.nextInt(30), -20, 21).toArray();
            int k = random.nextInt(values.length + 1);
            List<Integer> expected = Arrays.stream(values).boxed().sorted(Comparator.reverseOrder())
                    .limit(k).toList();
            assertEquals(expected, Ex01_HeapTopK.topK(values, k));
        }
    }
}
