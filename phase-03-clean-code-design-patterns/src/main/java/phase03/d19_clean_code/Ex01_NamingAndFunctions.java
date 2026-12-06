package phase03.d19_clean_code;

import java.util.List;

/**
 * Clean Code — Bài 1: đặt tên rõ ý định, hàm gắn kết và loại bỏ tác dụng phụ ẩn
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 19 (Clean Code Fundamentals), câu 1–6.
 * Cần làm trước: d12_builder.
 * Cách làm: làm lần lượt từng câu; chạy test trong Ex01_NamingAndFunctionsTest
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Clean code có đồng nghĩa code ngắn không?
 *   Bắt đầu   : điền hằng số {@code Q1_CLEAN_CODE_MEANS_SHORT} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test {@code q01_prediction} xanh và viết xong khối {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Một method 100 dòng có luôn sai không?
 *   Bắt đầu   : điền hằng số {@code Q2_HUNDRED_LINE_METHOD} bằng một giá trị của {@code Verdict}
 *               (thay {@code null}).
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test {@code q02_prediction} xanh và viết xong khối {@code ANSWER Q2}.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khi nào duplicate code tốt hơn premature abstraction?
 *   Bắt đầu   : điền hằng số {@code Q3_DUPLICATE_BETTER_THAN_PREMATURE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_prediction}.
 *   Hoàn thành khi: test {@code q03_prediction} xanh và viết xong khối {@code ANSWER Q3}.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Comment nhiều có phải code tốt không?
 *   Bắt đầu   : điền hằng số {@code Q4_MORE_COMMENTS} bằng một giá trị của {@code Verdict}
 *               (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test {@code q04_prediction} xanh và viết xong khối {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Boolean parameter và side effect trong {@code LegacyOrderProcessor.proc}
 *   báo hiệu vấn đề gì?
 *   Bắt đầu   : đọc {@code LegacyOrderProcessor.proc(d, flag, sideEffectOut)} bên dưới; điền
 *               {@code Q5_BOOLEAN_PARAMETER} (thay {@code null}) và dự đoán
 *               {@code Q5_LEGACY_SIDE_EFFECT_COUNT} (số phần tử bị chèn ngầm vào
 *               {@code sideEffectOut} sau 1 lần gọi {@code proc}).
 *   Kiểm chứng: chạy {@code q05_prediction}.
 *   Hoàn thành khi: test {@code q05_prediction} xanh và viết xong khối {@code ANSWER Q5}.
 * <p>
 * Q6 [CODE + TỰ TRẢ LỜI] Refactor {@code LegacyOrderProcessor.proc} thành các hàm thuần rõ nghĩa.
 *   Bắt đầu   : cài đặt {@code calculateSubtotalCents(List<OrderLine>)} và
 *               {@code calculateTotalWithShipping(List<OrderLine>, ShippingSpeed)} dùng kiểu
 *               {@code OrderLine} và enum {@code ShippingSpeed} ({@code STANDARD} = 500 cents,
 *               {@code EXPRESS} = 1500 cents) thay thế cho tham số boolean và không gây side effect.
 *   Kiểm chứng: chạy các test {@code q06_*}.
 *   Code      :
 *               <ul>
 *                 <li>{@code calculateSubtotalCents(lines)}: ném {@code IllegalArgumentException}
 *                     nếu {@code lines == null || lines.isEmpty()}, hoặc có phần tử {@code null},
 *                     {@code sku == null || sku.isBlank()}, {@code unitCents < 0}, hoặc {@code qty <= 0};
 *                     ngược lại trả về tổng {@code unitCents * qty} (không sửa bất kỳ list nào).</li>
 *                 <li>{@code calculateTotalWithShipping(lines, speed)}: ném
 *                     {@code IllegalArgumentException} nếu {@code speed == null} hoặc {@code lines}
 *                     không hợp lệ; ngược lại trả về {@code calculateSubtotalCents(lines) + speed.feeCents()}.</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q06_*} xanh và viết xong khối {@code ANSWER Q6}.
 */
public class Ex01_NamingAndFunctions {

    /** Đánh giá chung cho phương thức dài hoặc nhiều comment. */
    public enum Verdict {
        ALWAYS_WRONG,
        DEPENDS_ON_RESPONSIBILITIES,
        NEVER_WRONG
    }

    /** Vấn đề thiết kế khi dùng tham số boolean. */
    public enum Signal {
        FASTER_RUNTIME,
        METHOD_DOES_TWO_THINGS,
        WEAK_TYPING
    }

    /** Tốc độ giao hàng rõ ràng thay cho tham số boolean {@code flag}. */
    public enum ShippingSpeed {
        STANDARD(500),
        EXPRESS(1_500);

        private final long feeCents;

        ShippingSpeed(long feeCents) {
            this.feeCents = feeCents;
        }

        public long feeCents() {
            return feeCents;
        }
    }

    /** Dòng hàng có tên trường và đơn vị rõ ràng thay cho {@code int[]}. */
    public record OrderLine(String sku, long unitCents, int qty) {
    }

    /**
     * Cho sẵn (phản ví dụ): tên mơ hồ ({@code proc}), tham số {@code int[]} không rõ nghĩa,
     * boolean {@code flag} rẽ nhánh giao hàng, và tác dụng phụ ngầm sửa {@code sideEffectOut}.
     */
    public static final class LegacyOrderProcessor {

        private LegacyOrderProcessor() {
        }

        public static long proc(List<int[]> d, boolean flag, List<String> sideEffectOut) {
            long s = 0;
            for (int[] r : d) {
                s += (long) r[0] * r[1];
            }
            s += flag ? 1_500 : 500;
            sideEffectOut.add("total=" + s);
            return s;
        }
    }

    /**
     * Tính tổng tiền hàng (không gồm phí ship), đơn vị cent, không có tác dụng phụ.
     *
     * @throws IllegalArgumentException nếu {@code lines == null || lines.isEmpty()}, có dòng
     *         {@code null}, {@code sku} rỗng, {@code unitCents < 0}, hoặc {@code qty <= 0}
     */
    public static long calculateSubtotalCents(List<OrderLine> lines) {
        throw new UnsupportedOperationException("TODO Q6");
    }

    /**
     * Tính tổng tiền hàng cộng phí vận chuyển theo {@code ShippingSpeed}, đơn vị cent.
     *
     * @throws IllegalArgumentException nếu {@code speed == null} hoặc {@code lines} không hợp lệ
     */
    public static long calculateTotalWithShipping(List<OrderLine> lines, ShippingSpeed speed) {
        throw new UnsupportedOperationException("TODO Q6");
    }

    // Q1 — clean code có đồng nghĩa với ít dòng code?
    static final Boolean Q1_CLEAN_CODE_MEANS_SHORT = null;

    // Q2 — một method 100 dòng có luôn sai?
    static final Verdict Q2_HUNDRED_LINE_METHOD = null;

    // Q3 — duplicate code có thể tốt hơn premature abstraction khi hai chỗ đổi vì lý do khác nhau?
    static final Boolean Q3_DUPLICATE_BETTER_THAN_PREMATURE = null;

    // Q4 — comment nhiều có luôn là code tốt?
    static final Verdict Q4_MORE_COMMENTS = null;

    // Q5 — boolean parameter thường báo hiệu vấn đề gì.
    static final Signal Q5_BOOLEAN_PARAMETER = null;

    // Q5 — sau 1 lần gọi LegacyOrderProcessor.proc(...), sideEffectOut tăng thêm bao nhiêu phần tử?
    static final Integer Q5_LEGACY_SIDE_EFFECT_COUNT = null;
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

/* ANSWER Q6:
 *
 */
