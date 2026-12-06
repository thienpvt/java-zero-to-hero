package phase03.d07_composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ReuseWithoutIsATest {

    private static final String HINT_Q1 =
            "Chỉ dùng inheritance khi có quan hệ is-a thật sự và giữ được contract của kiểu cha.";
    private static final String HINT_Q2 =
            "BrokenCountingList.addAll cộng items.size() rồi gọi super.addAll, mà super.addAll lại gọi this.add cho từng phần tử.";
    private static final String HINT_Q3 =
            "Instance đã tạo bằng kế thừa có kiểu cha cố định; chỉ has-a mới thay dependency lúc runtime.";
    private static final String HINT_Q4 =
            "Hành vi bị rải qua nhiều tầng override khiến đọc một lớp không hiểu được toàn bộ luồng.";

    @Test
    @DisplayName("Q1 dự đoán: inheritance phù hợp khi nào")
    void q01_prediction() {
        assertPrediction("Q1_INHERITANCE_FIT", Ex01_ReuseWithoutIsA.Fit.TRULY_IS_A,
                Ex01_ReuseWithoutIsA.Q1_INHERITANCE_FIT, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: bẫy kế thừa BrokenCountingList đếm sai thành 6 khi addAll 3 phần tử")
    void q02_brokenInheritanceCount_prediction() {
        Ex01_ReuseWithoutIsA.BrokenCountingList broken =
                new Ex01_ReuseWithoutIsA.BrokenCountingList();
        broken.addAll(List.of("a", "b", "c"));
        assertPrediction("Q2_BROKEN_LIST_ADD_ALL_COUNT", broken.addCount(),
                Ex01_ReuseWithoutIsA.Q2_BROKEN_LIST_ADD_ALL_COUNT, HINT_Q2);
    }

    @Test
    @DisplayName("Q2: ComposedCountingList đếm đúng 3 khi addAll và cộng dồn với add")
    void q02_composedListCountsAccurately() {
        Ex01_ReuseWithoutIsA.ComposedCountingList list =
                new Ex01_ReuseWithoutIsA.ComposedCountingList();
        assertTrue(list.addAll(List.of("a", "b", "c")));
        assertEquals(3, list.addCount());

        assertTrue(list.add("d"));
        assertEquals(4, list.addCount());
        assertEquals(List.of("a", "b", "c", "d"), list.items());
        assertFalse(list.addAll(List.of()));
        assertEquals(4, list.addCount());
    }

    @Test
    @DisplayName("Q2: ComposedCountingList từ chối null ở add và addAll")
    void q02_composedListRejectsNulls() {
        Ex01_ReuseWithoutIsA.ComposedCountingList list =
                new Ex01_ReuseWithoutIsA.ComposedCountingList();
        assertTrue(list.add("ok"));

        assertThrows(IllegalArgumentException.class, () -> list.add(null));
        assertThrows(IllegalArgumentException.class, () -> list.addAll(null));
        assertThrows(IllegalArgumentException.class, () -> list.addAll(java.util.Arrays.asList("x", null)));
    }

    @Test
    @DisplayName("Q3 dự đoán: thay phần phụ thuộc lúc runtime cần has-a")
    void q03_prediction() {
        assertPrediction("Q3_RUNTIME_SWAP_REQUIRES_HAS_A", true,
                Ex01_ReuseWithoutIsA.Q3_RUNTIME_SWAP_REQUIRES_HAS_A, HINT_Q3);
    }

    @Test
    @DisplayName("Q4 dự đoán: deep inheritance hierarchy khó bảo trì vì sao")
    void q04_prediction() {
        assertPrediction("Q4_DEEP_HIERARCHY_PAIN",
                Ex01_ReuseWithoutIsA.Pain.BEHAVIOR_SPREAD_ACROSS_LEVELS,
                Ex01_ReuseWithoutIsA.Q4_DEEP_HIERARCHY_PAIN, HINT_Q4);
    }
}
