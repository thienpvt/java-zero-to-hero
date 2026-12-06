package phase03.d11_factory;

/**
 * Factory — Bài 2: khi {@code new} trực tiếp là hợp lý và Factory vs Builder.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 11 (Factory Pattern), câu 2, 3.
 * Cần làm trước: {@code Ex01_ProviderSelection}.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex02_WhenNewIsFineTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Khi nào {@code new} trực tiếp hoàn toàn hợp lý?
 *   Bắt đầu   : đối chiếu {@code MoneyCoupon} (một value object đơn giản, không có subtype/biến thể)
 *               với {@code PaymentProvider} ở bài 1; điền {@code Q2_NEW_IS_FINE} (thay {@code null}).
 *   Code      : cài đặt {@code MoneyCoupon(String code, int percentOff)} và {@code apply(long amountCents)}:
 *               <ul>
 *                 <li>Compact constructor của {@code MoneyCoupon}: nếu {@code code == null || code.isBlank()}
 *                     → ném {@code IllegalArgumentException}; nếu {@code percentOff <= 0 || percentOff > 100}
 *                     → ném {@code IllegalArgumentException}.</li>
 *                 <li>{@code apply(long amountCents)}: nếu {@code amountCents < 0} → ném
 *                     {@code IllegalArgumentException}; ngược lại trả về số tiền còn lại sau giảm:
 *                     {@code amountCents - (amountCents * percentOff) / 100} (phép chia nguyên cắt
 *                     phần thập phân về 0, ví dụ {@code 999} giảm {@code 10%} còn
 *                     {@code 999 - 99 = 900}).</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q02_*}.
 *   Hoàn thành khi: mọi test {@code q02_*} xanh và {@code ANSWER Q2} nêu rõ không nên ép mọi
 *               {@code new} vào factory khi không có lựa chọn subtype.
 *
 * <p>
 * Q3 [DỰ ĐOÁN] Factory khác Builder thế nào?
 *   Bắt đầu   : so sánh ba tình huống tạo object:
 *               (1) {@code new MoneyCoupon("SALE10", 10)} (value object 2 field cố định),
 *               (2) {@code SimpleProviderFactory.create("stripe")} (chọn một subtype đa hình của
 *               {@code PaymentProvider}),
 *               (3) {@code HttpRequestConfig.builder().url(...).timeoutMs(...).retry(...).build()}
 *               (một class duy nhất có nhiều tham số tùy chọn);
 *               điền {@code Q3_FACTORY_VS_BUILDER} bằng một giá trị của {@code Difference}.
 *   Kiểm chứng: chạy {@code q03_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q3} phân biệt rõ chọn lớp đa hình (Factory) với
 *               ráp nhiều field của một lớp (Builder).
 */
public class Ex02_WhenNewIsFine {

    /** Sự khác biệt cốt lõi giữa Factory và Builder. */
    public enum Difference {
        SAME_PURPOSE,
        FACTORY_CHOOSES_SUBTYPE_BUILDER_ASSEMBLES_MANY_PARAMS,
        BUILDER_REPLACES_CONSTRUCTORS_IN_JAVA
    }

    // Q2 — với value object đơn giản chỉ có một class như MoneyCoupon, new trực tiếp có hợp lý không.
    static final Boolean Q2_NEW_IS_FINE = true; // SOLUTION-VALUE

    // Q3 — Factory khác Builder thế nào.
    static final Difference Q3_FACTORY_VS_BUILDER = Difference.FACTORY_CHOOSES_SUBTYPE_BUILDER_ASSEMBLES_MANY_PARAMS; // SOLUTION-VALUE

    /**
     * Value object bất biến đại diện mã giảm giá theo phần trăm ({@code 1..100}).
     * Chỉ có một lớp cụ thể nên dựng thẳng bằng {@code new MoneyCoupon(...)} là đủ rõ.
     */
    public record MoneyCoupon(String code, int percentOff) {

        public MoneyCoupon {
            // SOLUTION-BEGIN throw Q2
            if (code == null || code.isBlank()) {
                throw new IllegalArgumentException("code không được trống.");
            }
            if (percentOff <= 0 || percentOff > 100) {
                throw new IllegalArgumentException("percentOff phải trong khoảng 1..100: " + percentOff);
            }
            // SOLUTION-END
        }

        public long apply(long amountCents) {
            // SOLUTION-BEGIN throw Q2
            if (amountCents < 0) {
                throw new IllegalArgumentException("amountCents phải >= 0: " + amountCents);
            }
            return amountCents - (amountCents * percentOff) / 100;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * new trực tiếp hoàn toàn hợp lý khi chỉ có một class cụ thể, không có quy tắc chọn giữa nhiều
 * implementation và danh sách tham số ngắn, rõ ràng. MoneyCoupon validate ngay trong compact
 * constructor; thêm MoneyCouponFactory lúc này chỉ tạo thêm boilerplate vô ích.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Factory chọn một implementation trong nhiều lớp cùng interface/supertype (polymorphic selection),
 * thường giấu tên lớp cụ thể sau một interface như PaymentProvider. Builder không chọn lớp khác
 * nhau mà tập trung lắp ráp từng bước các tham số tùy chọn/bắt buộc của một lớp phức tạp rồi
 * tạo instance bất biến ở build().
 * SOLUTION-END
 */
