package phase09.d02_array_string;

import java.util.Objects;

/**
 * Array và String.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 2, câu 1–5.
 * Cần làm trước: ôn mảng, UTF-16, String và giới hạn kiểu int.
 * Cách làm: điền hằng số dự đoán, cài đặt TODO, trả lời từng câu trong ANSWER tương ứng; chạy toàn bộ test trong Ex01_ArrayStringTest.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Truy cập array theo index và chèn vào đầu có chi phí thế nào?
 *   Bắt đầu: đếm thao tác đọc index và số phần tử cần dịch khi chèn đầu.
 *   Tra cứu: mục 2 tài liệu nguồn; dùng một array nhỏ để liệt kê vị trí dịch.
 *   Hoàn thành khi: giải thích được truy cập index O(1), chèn đầu O(n).
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao `String.length()` không phải lúc nào cũng là số ký tự người dùng nhìn thấy?
 *   Bắt đầu: điền {@code Q2_EMOJI_UTF16_LENGTH} và {@code Q2_EMOJI_CODE_POINT_COUNT} cho chuỗi {@code "😀"}.
 *   Tra cứu: Java 21 String API, {@code codePointCount} và tài liệu UTF-16 surrogate pair.
 *   Hoàn thành khi: test q02_* xanh; nêu được supplementary character dùng hai char và grapheme có thể gồm nhiều code point.
 * <p>
 * Q3 [CODE + TỰ TRẢ LỜI] Khi nào dùng code point thay vì `char`?
 *   Bắt đầu: cài đặt {@link #compressRunLengthCodePoints(String)} xử lý từng Unicode code point thay vì {@code char}.
 *   Tra cứu: Java 21 String API về {@code codePointAt}, {@code Character.charCount} và {@code StringBuilder.appendCodePoint}.
 *   Hoàn thành khi: test q03_* xanh; chọn code point khi cần xử lý ký tự ngoài BMP như một đơn vị.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Cộng hai index hoặc tính `n * n` có thể sai thế nào khi vượt giới hạn `int`?
 *   Bắt đầu: dự đoán biểu thức {@code (Integer.MAX_VALUE + 1) < 0} vào {@code Q4_MAX_PLUS_ONE_IS_NEGATIVE}.
 *   Tra cứu: Java Language Specification về integer operations; {@code Math.multiplyExact}.
 *   Hoàn thành khi: test q04_* xanh; mô tả overflow số nguyên và nêu cách nâng kiểu hoặc dùng {@code Math.*Exact}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Chuỗi rỗng và null có cùng ý nghĩa không?
 *   Bắt đầu: phân biệt giá trị String tồn tại nhưng rỗng với reference không trỏ tới String.
 *   Tra cứu: contract API đang xét và mục 2 tài liệu nguồn.
 *   Hoàn thành khi: giải thích được chuỗi rỗng là giá trị hợp lệ, còn null cần contract xử lý riêng.
 * <p>
 * B1 [CODE]: cài {@link #reverseCodePoints(String)} và {@link #checkedArea(int, int)}; chạy test b01_*.
 */
class Ex01_ArrayString {

    // Q2 — kịch bản: chuỗi "😀" (U+1F600, ngoài BMP).
    // Dự đoán "😀".length() (số UTF-16 char) và "😀".codePointCount(0, "😀".length()) (số Unicode code point).
    static final Integer Q2_EMOJI_UTF16_LENGTH = null;
    static final Integer Q2_EMOJI_CODE_POINT_COUNT = null;

    // Q4 — kịch bản: đánh giá (Integer.MAX_VALUE + 1) < 0 bằng phép cộng int 32-bit có dấu.
    static final Boolean Q4_MAX_PLUS_ONE_IS_NEGATIVE = null;

    /**
     * Nén chuỗi theo độ dài đoạn lặp (run-length encoding) dựa trên từng Unicode code point.
     * Ví dụ: {@code "aa😀😀😀b"} trả về {@code "a2😀3b1"}, {@code ""} trả về {@code ""}.
     *
     * @throws NullPointerException nếu {@code input == null}
     */
    static String compressRunLengthCodePoints(String input) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    /**
     * Đảo ngược chuỗi theo từng Unicode code point, giữ nguyên cặp UTF-16 surrogate
     * (ví dụ {@code "A😀B"} thành {@code "B😀A"} và {@code ""} thành {@code ""}).
     *
     * @throws NullPointerException nếu {@code input == null}
     */
    static String reverseCodePoints(String input) {
        throw new UnsupportedOperationException("TODO B1");
    }

    /**
     * Tính diện tích {@code width * height} có kiểm tra biên không âm và tràn số {@code int}
     * bằng {@link Math#multiplyExact(int, int)}.
     *
     * @throws IllegalArgumentException nếu {@code width < 0 || height < 0}
     * @throws ArithmeticException nếu tích vượt quá {@code Integer.MAX_VALUE}
     */
    static int checkedArea(int width, int height) {
        throw new UnsupportedOperationException("TODO B1");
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
