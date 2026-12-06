package phase03.d19_clean_code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_NamingAndFunctionsTest {

    private static final String HINT_Q1 =
            "Clean code là rõ ý định và an toàn khi sửa, không phải nén ngắn tối đa số dòng.";
    private static final String HINT_Q2 =
            "Thước đo là số trách nhiệm và độ phức tạp nhánh, không phải số dòng cơ học.";
    private static final String HINT_Q3 =
            "Hai đoạn giống nhau nhưng đổi vì hai lý do nghiệp vụ khác nhau thì không nên gộp sớm.";
    private static final String HINT_Q4 =
            "Comment lặp lại what làm nhiễu; comment giải thích why mới có giá trị.";
    private static final String HINT_Q5 =
            "Tham số boolean thường báo hiệu method làm hai việc và LegacyOrderProcessor.proc còn tự thêm 1 chuỗi vào sideEffectOut.";

    private static final List<Ex01_NamingAndFunctions.OrderLine> LINES = List.of(
            new Ex01_NamingAndFunctions.OrderLine("book", 1_000, 2),
            new Ex01_NamingAndFunctions.OrderLine("pen", 250, 4)
    );

    @Test
    @DisplayName("Q1 dự đoán: clean code có đồng nghĩa code ngắn")
    void q01_prediction() {
        assertPrediction("Q1_CLEAN_CODE_MEANS_SHORT", false,
                Ex01_NamingAndFunctions.Q1_CLEAN_CODE_MEANS_SHORT, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: method 100 dòng có luôn sai")
    void q02_prediction() {
        assertPrediction("Q2_HUNDRED_LINE_METHOD",
                Ex01_NamingAndFunctions.Verdict.DEPENDS_ON_RESPONSIBILITIES,
                Ex01_NamingAndFunctions.Q2_HUNDRED_LINE_METHOD, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: duplicate tốt hơn premature abstraction")
    void q03_prediction() {
        assertPrediction("Q3_DUPLICATE_BETTER_THAN_PREMATURE", true,
                Ex01_NamingAndFunctions.Q3_DUPLICATE_BETTER_THAN_PREMATURE, HINT_Q3);
    }

    @Test
    @DisplayName("Q4 dự đoán: comment nhiều có phải code tốt")
    void q04_prediction() {
        assertPrediction("Q4_MORE_COMMENTS",
                Ex01_NamingAndFunctions.Verdict.DEPENDS_ON_RESPONSIBILITIES,
                Ex01_NamingAndFunctions.Q4_MORE_COMMENTS, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: boolean parameter và tác dụng phụ ngầm của LegacyOrderProcessor.proc")
    void q05_prediction() {
        assertPrediction("Q5_BOOLEAN_PARAMETER",
                Ex01_NamingAndFunctions.Signal.METHOD_DOES_TWO_THINGS,
                Ex01_NamingAndFunctions.Q5_BOOLEAN_PARAMETER, HINT_Q5);

        List<String> out = new ArrayList<>();
        long legacyTotal = Ex01_NamingAndFunctions.LegacyOrderProcessor.proc(
                List.of(new int[]{500, 2}), true, out);
        assertEquals(2_500L, legacyTotal);
        assertPrediction("Q5_LEGACY_SIDE_EFFECT_COUNT", out.size(),
                Ex01_NamingAndFunctions.Q5_LEGACY_SIDE_EFFECT_COUNT, HINT_Q5);
    }

    @Test
    @DisplayName("Q6: calculateSubtotalCents và calculateTotalWithShipping rõ ràng, không side effect")
    void q06_cleanFunctionsComputeTotals() {
        assertEquals(3_000L, Ex01_NamingAndFunctions.calculateSubtotalCents(LINES));
        assertEquals(3_500L, Ex01_NamingAndFunctions.calculateTotalWithShipping(
                LINES, Ex01_NamingAndFunctions.ShippingSpeed.STANDARD));
        assertEquals(4_500L, Ex01_NamingAndFunctions.calculateTotalWithShipping(
                LINES, Ex01_NamingAndFunctions.ShippingSpeed.EXPRESS));
    }

    @Test
    @DisplayName("Q6: chặn đầu vào null, rỗng, số lượng <= 0 hoặc giá âm")
    void q06_rejectsInvalidInputs() {
        assertEquals(3_000L, Ex01_NamingAndFunctions.calculateSubtotalCents(LINES));

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_NamingAndFunctions.calculateSubtotalCents(null));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_NamingAndFunctions.calculateSubtotalCents(List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_NamingAndFunctions.calculateSubtotalCents(
                        List.of(new Ex01_NamingAndFunctions.OrderLine(" ", 100, 1))));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_NamingAndFunctions.calculateSubtotalCents(
                        List.of(new Ex01_NamingAndFunctions.OrderLine("a", -1, 1))));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_NamingAndFunctions.calculateSubtotalCents(
                        List.of(new Ex01_NamingAndFunctions.OrderLine("a", 100, 0))));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_NamingAndFunctions.calculateTotalWithShipping(LINES, null));
    }
}
