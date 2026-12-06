package phase09.d02_array_string;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ArrayStringTest {

    @Test
    @DisplayName("Q2 dự đoán: length() UTF-16 so với codePointCount() trên emoji ngoài BMP")
    void q02_duDoan_emojiLengthVsCodePointCount() {
        String emoji = "😀";
        assertPrediction("Q2_EMOJI_UTF16_LENGTH",
                emoji.length(), Ex01_ArrayString.Q2_EMOJI_UTF16_LENGTH,
                "Emoji ngoài BMP chiếm một cặp surrogate (2 UTF-16 char).");
        assertPrediction("Q2_EMOJI_CODE_POINT_COUNT",
                emoji.codePointCount(0, emoji.length()), Ex01_ArrayString.Q2_EMOJI_CODE_POINT_COUNT,
                "codePointCount đếm số Unicode code point thực sự.");
    }

    @Test
    @DisplayName("Q3 nén RLE theo Unicode code point, giữ nguyên ký tự ngoài BMP")
    void q03_compressRunLengthCodePoints_nenTheoCodePoint() {
        assertEquals("", Ex01_ArrayString.compressRunLengthCodePoints(""));
        assertEquals("a1", Ex01_ArrayString.compressRunLengthCodePoints("a"));
        assertEquals("a2😀3b1", Ex01_ArrayString.compressRunLengthCodePoints("aa😀😀😀b"));
        assertEquals("🧠2x1", Ex01_ArrayString.compressRunLengthCodePoints("🧠🧠x"));
        assertThrows(NullPointerException.class, () -> Ex01_ArrayString.compressRunLengthCodePoints(null));
    }

    @Test
    @DisplayName("Q4 dự đoán: phép cộng tràn Integer.MAX_VALUE quay vòng sang số âm")
    void q04_duDoan_integerOverflowWrapsToNegative() {
        boolean actual = (Integer.MAX_VALUE + 1) < 0;
        assertPrediction("Q4_MAX_PLUS_ONE_IS_NEGATIVE",
                actual, Ex01_ArrayString.Q4_MAX_PLUS_ONE_IS_NEGATIVE,
                "Số int có dấu wrap từ Integer.MAX_VALUE sang Integer.MIN_VALUE khi cộng thêm 1.");
    }

    @Test
    @DisplayName("B1 đảo code point, giữ nguyên cặp surrogate và tính diện tích an toàn")
    void b01_reversesCodePointsAndCheckedArea() {
        assertEquals("", Ex01_ArrayString.reverseCodePoints(""));
        assertEquals("B😀A", Ex01_ArrayString.reverseCodePoints("A😀B"));
        assertEquals("🧠ba", Ex01_ArrayString.reverseCodePoints("ab🧠"));
        assertEquals("cba", Ex01_ArrayString.reverseCodePoints("abc"));
        assertEquals(12, Ex01_ArrayString.checkedArea(3, 4));
        assertEquals(0, Ex01_ArrayString.checkedArea(0, Integer.MAX_VALUE));
    }

    @Test
    @DisplayName("B1 từ chối null, kích thước âm và overflow")
    void b01_rejectsInvalidInputs() {
        assertEquals("a", Ex01_ArrayString.reverseCodePoints("a"));
        assertThrows(NullPointerException.class, () -> Ex01_ArrayString.reverseCodePoints(null));
        assertThrows(IllegalArgumentException.class, () -> Ex01_ArrayString.checkedArea(-1, 2));
        assertThrows(IllegalArgumentException.class, () -> Ex01_ArrayString.checkedArea(2, -1));
        assertThrows(ArithmeticException.class, () -> Ex01_ArrayString.checkedArea(Integer.MAX_VALUE, 2));
    }
}
