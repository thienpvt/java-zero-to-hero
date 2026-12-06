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
    static final Integer Q2_EMOJI_UTF16_LENGTH = 2; // SOLUTION-VALUE
    static final Integer Q2_EMOJI_CODE_POINT_COUNT = 1; // SOLUTION-VALUE

    // Q4 — kịch bản: đánh giá (Integer.MAX_VALUE + 1) < 0 bằng phép cộng int 32-bit có dấu.
    static final Boolean Q4_MAX_PLUS_ONE_IS_NEGATIVE = true; // SOLUTION-VALUE

    /**
     * Nén chuỗi theo độ dài đoạn lặp (run-length encoding) dựa trên từng Unicode code point.
     * Ví dụ: {@code "aa😀😀😀b"} trả về {@code "a2😀3b1"}, {@code ""} trả về {@code ""}.
     *
     * @throws NullPointerException nếu {@code input == null}
     */
    static String compressRunLengthCodePoints(String input) {
        // SOLUTION-BEGIN throw Q3
        Objects.requireNonNull(input, "input");
        if (input.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        int prev = input.codePointAt(0);
        int count = 1;
        int index = Character.charCount(prev);
        while (index < input.length()) {
            int cp = input.codePointAt(index);
            index += Character.charCount(cp);
            if (cp == prev) {
                count++;
            } else {
                out.appendCodePoint(prev).append(count);
                prev = cp;
                count = 1;
            }
        }
        out.appendCodePoint(prev).append(count);
        return out.toString();
        // SOLUTION-END
    }

    /**
     * Đảo ngược chuỗi theo từng Unicode code point, giữ nguyên cặp UTF-16 surrogate
     * (ví dụ {@code "A😀B"} thành {@code "B😀A"} và {@code ""} thành {@code ""}).
     *
     * @throws NullPointerException nếu {@code input == null}
     */
    static String reverseCodePoints(String input) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(input, "input");
        return new StringBuilder(input.length()).append(input).reverse().toString();
        // SOLUTION-END
    }

    /**
     * Tính diện tích {@code width * height} có kiểm tra biên không âm và tràn số {@code int}
     * bằng {@link Math#multiplyExact(int, int)}.
     *
     * @throws IllegalArgumentException nếu {@code width < 0 || height < 0}
     * @throws ArithmeticException nếu tích vượt quá {@code Integer.MAX_VALUE}
     */
    static int checkedArea(int width, int height) {
        // SOLUTION-BEGIN throw B1
        if (width < 0 || height < 0) throw new IllegalArgumentException("dimensions must be nonnegative");
        return Math.multiplyExact(width, height);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Đọc phần tử bằng index có chi phí O(1).
 * Chèn ở đầu cần dời tối đa n phần tử để tạo chỗ, nên chi phí O(n).
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * String.length() đếm UTF-16 code unit, không đếm grapheme người dùng nhìn như một ký tự.
 * Code point ngoài BMP chiếm hai code unit; một grapheme như chữ kèm dấu có thể gồm nhiều code point.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Dùng code point khi thao tác cần xem ký tự ngoài BMP như một đơn vị thay vì hai char UTF-16.
 * Dùng grapheme segmentation khi yêu cầu là ký tự hiển thị theo ngôn ngữ người dùng.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Phép toán int tràn sẽ wrap quanh miền giá trị, nên index hoặc diện tích có thể thành số âm/sai.
 * Nâng toán hạng lên long trước phép tính hoặc dùng Math.*Exact để phát hiện overflow.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Chuỗi rỗng là đối tượng String hợp lệ có độ dài 0.
 * Null là reference không có giá trị String; API phải quy định chấp nhận hay từ chối riêng.
 * SOLUTION-END
 */
