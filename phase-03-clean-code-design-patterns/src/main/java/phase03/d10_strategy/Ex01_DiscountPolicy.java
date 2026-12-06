package phase03.d10_strategy;

import java.util.Objects;

/**
 * Strategy — Bài 1: tách chính sách giảm giá thành {@code DiscountPolicy}.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 10 (Strategy Pattern), câu 1–4.
 * Cần làm trước: {@code d09_layers}.
 * Cách làm: làm lần lượt từng câu; chạy test tương ứng trong {@code Ex01_DiscountPolicyTest}
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Strategy giải quyết vấn đề gì?
 *   Bắt đầu   : đọc interface {@code DiscountPolicy} và class {@code LegacyPricingSwitch} bên dưới;
 *               điền hằng số {@code Q1_STRATEGY_PROBLEM} bằng một giá trị của {@code Problem}.
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test xanh và viết xong khối {@code ANSWER Q1} nêu rõ việc tách thuật toán
 *               biến thiên khỏi nơi gọi nó.
 *
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Strategy tốt hơn {@code switch} khi nào?
 *   Bắt đầu   : đọc {@code LegacyPricingSwitch.discountCents} (gom mọi biến thể vào một
 *               {@code switch} + nhánh {@code if} lồng nhau) — để ý với mã {@code "vip_or_campaign"}
 *               trên đơn {@code Order(10_000, false, 3)}, nhánh {@code vip} lọt qua khi
 *               {@code !vip} hay vẫn rơi vào nhánh mặc định; điền
 *               {@code Q2_LEGACY_BUGGY_DISCOUNT_FOR_NON_VIP_BULK} (thay {@code null}).
 *   Code      : cài đặt ba chiến lược độc lập {@code NormalDiscount}, {@code VipDiscount},
 *               {@code BulkCampaignDiscount} theo đúng quy tắc dưới đây:
 *               <ul>
 *                 <li>{@code NormalDiscount}: {@code code()} trả {@code "normal"};
 *                     {@code discountCents(Order)} kiểm tra {@code order != null} rồi luôn trả {@code 0L}.</li>
 *                 <li>{@code VipDiscount}: {@code code()} trả {@code "vip"};
 *                     {@code discountCents(Order)} kiểm tra {@code order != null}, nếu {@code order.vip()}
 *                     là {@code true} trả {@code order.subtotalCents() * 10 / 100}, ngược lại trả {@code 0L}.</li>
 *                 <li>{@code BulkCampaignDiscount}: {@code code()} trả {@code "campaign"};
 *                     {@code discountCents(Order)} kiểm tra {@code order != null}, nếu
 *                     {@code order.subtotalCents() >= 5_000 && order.itemCount() >= 3} trả {@code 1_000L},
 *                     ngược lại trả {@code 0L}.</li>
 *               </ul>
 *               Mọi implementation ném {@code NullPointerException} (qua {@code Objects.requireNonNull})
 *               nếu {@code order == null}.
 *   Kiểm chứng: chạy {@code q02_prediction} và {@code q02_policiesGiveExpectedDiscounts}.
 *   Hoàn thành khi: mọi test {@code q02_*} xanh và {@code ANSWER Q2} giải thích vì sao
 *               {@code switch} phình to dễ sót edge case khi các nhánh đổi độc lập.
 *
 * <p>
 * Q3 [DỰ ĐOÁN] Có phải cứ có hai nhánh {@code if} là nên tạo Strategy không?
 *   Bắt đầu   : đọc method {@code shippingFeeCents(boolean express)} bên dưới (chỉ hai nhánh
 *               ổn định, hiếm khi thêm loại vận chuyển mới); điền
 *               {@code Q3_TWO_STABLE_BRANCHES_NEED_STRATEGY}.
 *   Kiểm chứng: chạy {@code q03_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q3} phân biệt số nhánh với tần suất thay đổi.
 *
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Strategy liên quan Open/Closed Principle (OCP) thế nào?
 *   Bắt đầu   : giả sử cần thêm chính sách giảm giá mới {@code SeasonalDiscount}; điền
 *               {@code Q4_ADDING_NEW_POLICY_MODIFIES_CALLER} (có phải sửa caller không).
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q4} nêu rõ thêm policy = thêm class implement
 *               {@code DiscountPolicy}, caller giữ nguyên.
 */
public class Ex01_DiscountPolicy {

    /** Vấn đề cốt lõi mà Strategy Pattern giải quyết. */
    public enum Problem {
        REDUCE_MEMORY_FOOTPRINT,
        SEPARATE_INTERCHANGEABLE_ALGORITHMS_FROM_CALLER,
        SPEED_UP_JIT_COMPILATION
    }

    /**
     * Đơn hàng đầu vào cho chính sách giảm giá.
     *
     * @param subtotalCents tổng tiền hàng tính bằng cent (phải {@code >= 0})
     * @param vip           khách hàng có hạng VIP hay không
     * @param itemCount     số lượng sản phẩm trong đơn (phải {@code > 0})
     */
    public record Order(long subtotalCents, boolean vip, int itemCount) {

        public Order {
            if (subtotalCents < 0) {
                throw new IllegalArgumentException("subtotalCents phải >= 0: " + subtotalCents);
            }
            if (itemCount <= 0) {
                throw new IllegalArgumentException("itemCount phải > 0: " + itemCount);
            }
        }
    }

    /** Contract chung cho mọi chiến lược giảm giá. */
    public interface DiscountPolicy {

        /** Mã định danh duy nhất của chiến lược (ví dụ {@code "normal"}, {@code "vip"}). */
        String code();

        /** Số tiền giảm (cent) cho đơn hàng; ném {@code NullPointerException} nếu {@code order == null}. */
        long discountCents(Order order);
    }

    /**
     * Cho sẵn, không sửa: ví dụ code gom nhánh vào một {@code switch} lớn để đối chiếu với Q2.
     * Chú ý bug tinh vi ở nhánh {@code "vip_or_campaign"}: khi khách không phải VIP, tác giả
     * dùng {@code if/else if} sai thứ tự hoặc thiếu điều kiện {@code itemCount >= 3}, làm đơn
     * 10_000 cent, {@code vip = false}, {@code itemCount = 3} vẫn nhận sai {@code 0L} nếu rơi nhầm.
     */
    static final class LegacyPricingSwitch {

        private LegacyPricingSwitch() {
        }

        static long discountCents(String mode, Order order) {
            Objects.requireNonNull(order, "order");
            return switch (mode) {
                case "normal" -> 0L;
                case "vip" -> order.vip() ? order.subtotalCents() * 10 / 100 : 0L;
                case "vip_or_campaign" -> {
                    if (order.vip()) {
                        yield order.subtotalCents() * 10 / 100;
                    } else if (order.subtotalCents() >= 20_000 && order.itemCount() >= 3) {
                        yield 1_000L;
                    } else {
                        yield 0L;
                    }
                }
                default -> throw new IllegalArgumentException("Mode không hỗ trợ: " + mode);
            };
        }
    }

    /** Ví dụ cho Q3: hai nhánh ổn định thì {@code if}/ternary đủ rõ, tách Strategy là thừa. */
    static long shippingFeeCents(boolean express) {
        return express ? 3_000L : 1_500L;
    }

    public static final class NormalDiscount implements DiscountPolicy {

        @Override
        public String code() {
            // SOLUTION-BEGIN throw Q2
            return "normal";
            // SOLUTION-END
        }

        @Override
        public long discountCents(Order order) {
            // SOLUTION-BEGIN throw Q2
            Objects.requireNonNull(order, "order");
            return 0L;
            // SOLUTION-END
        }
    }

    public static final class VipDiscount implements DiscountPolicy {

        @Override
        public String code() {
            // SOLUTION-BEGIN throw Q2
            return "vip";
            // SOLUTION-END
        }

        @Override
        public long discountCents(Order order) {
            // SOLUTION-BEGIN throw Q2
            Objects.requireNonNull(order, "order");
            return order.vip() ? order.subtotalCents() * 10 / 100 : 0L;
            // SOLUTION-END
        }
    }

    public static final class BulkCampaignDiscount implements DiscountPolicy {

        @Override
        public String code() {
            // SOLUTION-BEGIN throw Q2
            return "campaign";
            // SOLUTION-END
        }

        @Override
        public long discountCents(Order order) {
            // SOLUTION-BEGIN throw Q2
            Objects.requireNonNull(order, "order");
            return order.subtotalCents() >= 5_000 && order.itemCount() >= 3 ? 1_000L : 0L;
            // SOLUTION-END
        }
    }

    // Q1 — Strategy giải quyết vấn đề gì.
    static final Problem Q1_STRATEGY_PROBLEM = Problem.SEPARATE_INTERCHANGEABLE_ALGORITHMS_FROM_CALLER; // SOLUTION-VALUE

    // Q2 — LegacyPricingSwitch.discountCents("vip_or_campaign", new Order(10_000, false, 3)) trả về bao nhiêu.
    static final Long Q2_LEGACY_BUGGY_DISCOUNT_FOR_NON_VIP_BULK = 0L; // SOLUTION-VALUE

    // Q3 — hai nhánh if ổn định (như shippingFeeCents) có cần tạo Strategy không.
    static final Boolean Q3_TWO_STABLE_BRANCHES_NEED_STRATEGY = false; // SOLUTION-VALUE

    // Q4 — thêm một DiscountPolicy mới có buộc sửa code caller đang dùng DiscountPolicy không.
    static final Boolean Q4_ADDING_NEW_POLICY_MODIFIES_CALLER = false; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Strategy tách các thuật toán thay thế nhau được khỏi nơi gọi chúng.
 * Caller chỉ phụ thuộc vào một interface chung (DiscountPolicy), còn từng biến thể nằm ở
 * class riêng với contract và unit test độc lập. Nhờ đó đổi hoặc thêm chính sách không buộc
 * sửa luồng tính tiền chính.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Strategy tốt hơn switch khi các nhánh thay đổi thường xuyên, do các team/chiến dịch khác nhau
 * sở hữu, hoặc chứa rule phức tạp dễ sinh bug lồng nhau như ngưỡng 20_000 bị sửa nhầm trong
 * LegacyPricingSwitch. Khi tách thành NormalDiscount, VipDiscount, BulkCampaignDiscount, mỗi
 * class có test biên độc lập nên lỗi một nhánh không làm rối các nhánh còn lại.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không. Số nhánh (2 hay 3) không phải tiêu chí; tiêu chí là mức độ biến động và độ phức tạp
 * của từng nhánh. Với shippingFeeCents chỉ có express/standard ổn định lâu dài, một biểu thức
 * điều kiện ngắn dễ đọc và ít file hơn nhiều so với tạo interface cùng hai class riêng.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Strategy hiện thực hóa Open/Closed Principle (OCP): caller đóng với sửa đổi nhưng mở với mở rộng.
 * Muốn thêm SeasonalDiscount chỉ cần tạo class mới implement DiscountPolicy và truyền vào cấu hình
 * hoặc danh sách bean; code của caller giữ nguyên không một dòng nào phải sửa.
 * SOLUTION-END
 */
