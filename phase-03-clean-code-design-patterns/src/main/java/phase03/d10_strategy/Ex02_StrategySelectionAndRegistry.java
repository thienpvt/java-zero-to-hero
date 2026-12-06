package phase03.d10_strategy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import phase03.d10_strategy.Ex01_DiscountPolicy.DiscountPolicy;
import phase03.d10_strategy.Ex01_DiscountPolicy.Order;

/**
 * Strategy — Bài 2: chọn Strategy lúc runtime và Registry kiểu Spring DI.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 10 (Strategy Pattern), câu 5–6.
 * Cần làm trước: {@code Ex01_DiscountPolicy}.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex02_StrategySelectionAndRegistryTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q5 [CODE + DỰ ĐOÁN] Strategy runtime selection được thực hiện thế nào?
 *   Bắt đầu   : xem danh sách {@code [VipDiscount, BulkCampaignDiscount]} đánh giá trên
 *               {@code Order(10_000, true, 3)} — cả hai đều giảm {@code 1_000L}. Điền
 *               {@code Q5_TIE_WINNER_CODE} (mã chiến lược thắng khi hòa theo quy tắc giữ
 *               policy xuất hiện trước).
 *   Code      : cài đặt {@code PricingContext.bestPolicy(Order)}:
 *               <ul>
 *                 <li>Nếu {@code order == null} → ném {@code NullPointerException}.</li>
 *                 <li>Nếu danh sách {@code policies} rỗng → ném {@code NoSuchElementException}.</li>
 *                 <li>Duyệt {@code policies} theo đúng thứ tự danh sách, trả về
 *                     {@code AppliedDiscount(policy.code(), discount)} có {@code discount} lớn nhất.</li>
 *                 <li>Quy tắc hòa (tie-breaker): khi mức giảm bằng nhau, giữ policy xuất hiện
 *                     trước trong danh sách (chỉ cập nhật khi tìm thấy mức giảm lớn hơn hẳn
 *                     {@code >}).</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q05_prediction}, {@code q05_bestPolicyPicksMaxAndBreaksTiesByOrder},
 *               {@code q05_emptyContextThrows}.
 *   Hoàn thành khi: mọi test {@code q05_*} xanh và {@code ANSWER Q5} mô tả chọn động từ
 *               danh sách các implementation lúc chạy.
 *
 * <p>
 * Q6 [CODE + TỰ TRẢ LỜI] Có thể kết hợp Strategy với Spring DI ra sao?
 *   Bắt đầu   : đọc {@code DiscountPolicyRegistry} — mô phỏng cách Spring DI inject
 *               {@code List<DiscountPolicy>} hoặc {@code Map<String, DiscountPolicy>} theo bean
 *               name/code vào một service để tra cứu {@code O(1)} thay cho {@code switch}.
 *   Code      : cài đặt {@code DiscountPolicyRegistry}:
 *               <ul>
 *                 <li>Constructor {@code DiscountPolicyRegistry(List<DiscountPolicy> policies)}:
 *                     nếu {@code policies == null}, hoặc phần tử {@code null}, hoặc
 *                     {@code policy.code() == null || policy.code().isBlank()} → ném
 *                     {@code IllegalArgumentException}.</li>
 *                 <li>Nếu có hai policy trùng {@code code()} → ném {@code IllegalArgumentException}
 *                     (ghi rõ mã bị trùng).</li>
 *                 <li>Lưu bản đồ {@code Map<String, DiscountPolicy>} bất biến theo {@code code()}.</li>
 *                 <li>{@code DiscountPolicy get(String code)}: nếu {@code code == null} hoặc không
 *                     tồn tại trong map → ném {@code IllegalArgumentException}.</li>
 *                 <li>{@code long discountFor(String code, Order order)}: tra {@code get(code)} và
 *                     gọi {@code discountCents(order)}.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q06_*}.
 *   Hoàn thành khi: mọi test {@code q06_*} xanh và viết xong khối {@code ANSWER Q6}.
 */
public class Ex02_StrategySelectionAndRegistry {

    /** Kết quả chọn chiến lược tốt nhất: mã chiến lược và số tiền giảm (cent). */
    public record AppliedDiscount(String code, long discountCents) {
    }

    // Q5 — với danh sách [VipDiscount, BulkCampaignDiscount] trên Order(10_000, true, 3), code nào thắng khi hòa.
    static final String Q5_TIE_WINNER_CODE = null;

    /** Chọn chiến lược giảm nhiều nhất trong danh sách cấu hình sẵn lúc runtime. */
    public static final class PricingContext {

        private final List<DiscountPolicy> policies;

        public PricingContext(List<DiscountPolicy> policies) {
            if (policies == null) {
                throw new IllegalArgumentException("policies không được null.");
            }
            this.policies = List.copyOf(policies);
        }

        public AppliedDiscount bestPolicy(Order order) {
            throw new UnsupportedOperationException("TODO Q5");
        }
    }

    /**
     * Registry tra cứu chiến lược theo {@code code()}, mô phỏng mẫu Spring DI inject
     * {@code List<DiscountPolicy>} hoặc {@code Map<String, DiscountPolicy>}.
     */
    public static final class DiscountPolicyRegistry {

        private final Map<String, DiscountPolicy> byCode;

        public DiscountPolicyRegistry(List<DiscountPolicy> policies) {
            throw new UnsupportedOperationException("TODO Q6");
        }

        public DiscountPolicy get(String code) {
            throw new UnsupportedOperationException("TODO Q6");
        }

        public long discountFor(String code, Order order) {
            throw new UnsupportedOperationException("TODO Q6");
        }
    }
}

/* ANSWER Q5:
 *
 */

/* ANSWER Q6:
 *
 */
