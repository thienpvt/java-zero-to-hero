package phase03.d02_ocp;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import phase03.d02_ocp.Ex01_PaymentSwitch.PaymentPolicy;

/**
 * OCP — Bài 2: Điểm mở rộng bằng Registry và giới hạn YAGNI
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 2 (Open/Closed Principle), câu 4–5.
 * Cần làm trước: Ex01_PaymentSwitch.
 * Cách làm: cài {@code PaymentFeeRouter} và hoàn thành dự đoán Q4, Q5; chạy test trong
 * {@code Ex02_ExtensionPointTest} bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q4 [CODE + DỰ ĐOÁN] OCP có thể dẫn tới over-engineering như thế nào?
 *   Bắt đầu   : cài {@code PaymentFeeRouter} (dùng {@code Map<String, PaymentPolicy>} để nhận
 *               policy mới mà không phải sửa {@code PaymentFeeRouter}), đồng thời đọc khối
 *               {@code OverEngineeredSingleDiscount} bên dưới để thấy cái giá của trừu tượng hoá
 *               khi chỉ có 1 rule. Điền {@code Q4_OVERENGINEERED_TYPES_FOR_SINGLE_RULE} (thay {@code null}).
 *   Code      :
 *               - Constructor {@code PaymentFeeRouter(Collection<? extends PaymentPolicy> policies)}:
 *                 kiểm tra {@code policies != null}, không chứa phần tử {@code null}, mọi
 *                 {@code policy.code()} không null/blank và không trùng lặp; nếu vi phạm ném
 *                 {@code IllegalArgumentException}.
 *               - {@code feeCents(String code, long amountCents)}: ném {@code IllegalArgumentException}
 *                 nếu {@code code == null || code.isBlank()}, không tìm thấy {@code code} trong map,
 *                 hoặc {@code amountCents <= 0}; ngược lại uỷ quyền cho {@code policy.feeCents(amountCents)}.
 *   Kiểm chứng: chạy {@code q04_routerRoutesExistingAndNewPolicyWithoutEdit} và
 *               {@code q04_overEngineeringTypeCount_prediction}.
 *   Hoàn thành khi: mọi test q04 xanh + viết xong khối ANSWER Q4 phân biệt điểm mở rộng đáng có
 *               ({@code PaymentFeeRouter}) với abstraction thừa cho 1 rule duy nhất.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khi requirement chưa ổn định, có nên abstract mọi thứ ngay không?
 *   Bắt đầu   : đọc {@code UnstableTwoBranchPromo} bên dưới (chỉ có 2 nhánh theo cờ cuối tuần,
 *               nghiệp vụ vẫn đang đổi mỗi tuần). Với quy tắc nhỏ chưa ổn định và chỉ có 2 nhánh,
 *               cách viết {@code if} trực tiếp có dễ đọc/sửa hơn là dựng sẵn Strategy + Factory
 *               ngay từ đầu không? Điền {@code Q5_DIRECT_IF_WINS_FOR_UNSTABLE_TWO_BRANCHES}
 *               (thay {@code null}).
 *   Kiểm chứng: chạy {@code q05_unstableRequirement_prediction}.
 *   Hoàn thành khi: test q05 xanh + viết xong khối ANSWER Q5 giải thích nên đợi đến khi biến thể
 *               thật xuất hiện hoặc ranh giới ổn định mới mở điểm mở rộng.
 */
public class Ex02_ExtensionPoint {

    /**
     * Điểm mở rộng thật sự: điều phối phí qua {@code Map<String, PaymentPolicy>}.
     * Thêm phương thức thanh toán mới chỉ cần truyền thêm implementation vào constructor, không sửa class này.
     */
    public static final class PaymentFeeRouter {

        private final Map<String, PaymentPolicy> policiesByCode;

        /**
         * @throws IllegalArgumentException nếu {@code policies} null, chứa phần tử null,
         *                                  {@code code()} null/blank, hoặc có 2 policy trùng {@code code()}
         */
        public PaymentFeeRouter(Collection<? extends PaymentPolicy> policies) {
            // SOLUTION-BEGIN throw Q4
            if (policies == null) {
                throw new IllegalArgumentException("Danh sách policy không được null.");
            }
            Map<String, PaymentPolicy> map = new HashMap<>();
            for (PaymentPolicy policy : policies) {
                if (policy == null || policy.code() == null || policy.code().isBlank()) {
                    throw new IllegalArgumentException("Policy và code() không được null/rỗng.");
                }
                if (map.putIfAbsent(policy.code(), policy) != null) {
                    throw new IllegalArgumentException("Trùng mã policy: " + policy.code());
                }
            }
            this.policiesByCode = Map.copyOf(map);
            // SOLUTION-END
        }

        /**
         * Tính phí theo {@code code}.
         *
         * @throws IllegalArgumentException nếu {@code code} null/blank, không tồn tại trong router,
         *                                  hoặc {@code amountCents <= 0}
         */
        public long feeCents(String code, long amountCents) {
            // SOLUTION-BEGIN throw Q4
            if (code == null || code.isBlank()) {
                throw new IllegalArgumentException("Mã phương thức không được rỗng.");
            }
            if (amountCents <= 0) {
                throw new IllegalArgumentException("Số tiền phải > 0: " + amountCents);
            }
            PaymentPolicy policy = policiesByCode.get(code);
            if (policy == null) {
                throw new IllegalArgumentException("Không tìm thấy policy cho mã: " + code);
            }
            return policy.feeCents(amountCents);
            // SOLUTION-END
        }
    }

    /**
     * Ví dụ over-engineering: dựng hẳn 4 type ({@code DiscountRule}, {@code DiscountConfig},
     * {@code DiscountFactory}, {@code TenPercentDiscount}) chỉ cho một phép tính 10% duy nhất.
     */
    static final class OverEngineeredSingleDiscount {
        interface DiscountRule {
            long discount(long amountCents);
        }

        record DiscountConfig(int percent) {
        }

        static final class TenPercentDiscount implements DiscountRule {
            private final int percent;

            TenPercentDiscount(int percent) {
                this.percent = percent;
            }

            @Override
            public long discount(long amountCents) {
                return amountCents * percent / 100;
            }
        }

        static final class DiscountFactory {
            static DiscountRule create(DiscountConfig cfg) {
                return new TenPercentDiscount(cfg.percent());
            }
        }
    }

    /** Quy tắc khuyến mãi chưa ổn định, mới có 2 nhánh đơn giản: viết thẳng rõ hơn abstract sớm. */
    static long unstableTwoBranchPromoDiscount(long amountCents, boolean weekend) {
        return weekend ? amountCents * 5 / 100 : 0L;
    }

    // Q4 — Đếm số type (interface/record/class) lồng bên trong OverEngineeredSingleDiscount
    // phục vụ chỉ 1 rule tính giảm 10%.
    static final Integer Q4_OVERENGINEERED_TYPES_FOR_SINGLE_RULE = 4; // SOLUTION-VALUE

    // Q5 — Khi rule mới chỉ có 2 nhánh và requirement còn đổi liên tục, if trực tiếp có thắng
    // dựng Strategy + Factory sớm không?
    static final Boolean Q5_DIRECT_IF_WINS_FOR_UNSTABLE_TWO_BRANCHES = true; // SOLUTION-VALUE
}

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * OCP dẫn tới over-engineering khi ta dựng interface, factory, config wrapper cho cả những chỗ chỉ
 * có một rule duy nhất (như 4 type trong OverEngineeredSingleDiscount cho mỗi phép nhân 10%).
 * Ngược lại, PaymentFeeRouter dùng abstraction là xứng đáng vì bài toán thanh toán thực sự có nhiều
 * phương thức độc lập (CARD, WALLET, BANK_TRANSFER, và các phương thức mới thêm trong test/prod).
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không nên abstract mọi thứ ngay khi requirement chưa ổn định. Nếu đoán sai trục biến thể, mọi
 * interface và factory dựng sớm đều trở thành rào cản khi nghiệp vụ đổi hướng. Với 2 nhánh đơn giản,
 * viết trực tiếp và chỉ trích xuất điểm mở rộng khi biến thể lặp lại ổn định (Rule of Three) rẻ hơn nhiều.
 * SOLUTION-END
 */
