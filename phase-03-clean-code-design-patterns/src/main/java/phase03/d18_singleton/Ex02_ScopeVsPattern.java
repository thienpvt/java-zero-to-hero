package phase03.d18_singleton;

import java.util.HashMap;
import java.util.Map;

/**
 * Singleton — Bài 2: container singleton scope (Spring) vs GoF Singleton và bẫy mutable field
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 18 (Singleton), câu 5, 6.
 * Cần làm trước: {@code Ex01_EnumSingletonAndState}.
 * Cách làm: làm Q5 rồi Q6; chạy test trong {@code Ex02_ScopeVsPatternTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q5 [DỰ ĐOÁN] Spring singleton bean có giống GoF Singleton hoàn toàn không?
 *   Bắt đầu   : đọc {@code MiniDiContainer} và {@code InvoiceService} bên dưới. Một container chỉ tạo
 *               1 {@code InvoiceService} cho riêng container đó; nếu dựng 2 {@code MiniDiContainer}
 *               trong test thì tổng cộng có bao nhiêu instance {@code InvoiceService} độc lập?
 *               Điền {@code Q5_SPRING_SINGLETON_SAME_AS_GOF} và {@code Q5_DISTINCT_INSTANCES_ACROSS_TWO_CONTAINERS}.
 *   Kiểm chứng: chạy {@code q05_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q5} phân biệt scope per-container vs per-ClassLoader.
 * <p>
 * Q6 [DỰ ĐOÁN + CODE] Một Spring singleton service chứa mutable field có vấn đề gì?
 *   Bắt đầu   : đọc {@code StatefulSingletonPricer} (chứa field {@code currentDiscountCents} dùng chung).
 *               Kịch bản: Caller A gọi {@code setDiscountCents(500)} cho đơn {@code 2000}; trước khi
 *               Caller A kịp gọi {@code applyDiscount(2000)}, Caller B gọi {@code setDiscountCents(100)}.
 *               Điền {@code Q6_MUTABLE_FIELD_IN_SINGLETON_BEAN} và {@code Q6_CALLER_A_CORRUPTED_TOTAL_CENTS}
 *               (giá trị Caller A nhận được từ {@code applyDiscount(2000)} do bị Caller B ghi đè).
 *   Code      : cài bản đúng {@code StatelessSingletonPricer.finalPriceCents(long subtotalCents, long discountCents)}:
 *               - Không giữ mutable field nào trên service; mọi dữ liệu request nằm ở tham số và biến cục bộ.
 *               - Ném {@code IllegalArgumentException} nếu {@code subtotalCents < 0} hoặc {@code discountCents < 0}.
 *               - Trả về {@code Math.max(0L, subtotalCents - discountCents)}.
 *   Kiểm chứng: chạy {@code q06_prediction} và {@code q06_statelessPricerIsolatesCallers}.
 *   Hoàn thành khi: mọi test {@code q06_*} xanh và {@code ANSWER Q6} giải thích race condition và cách giữ service stateless.
 */
public class Ex02_ScopeVsPattern {

    /** Spring singleton bean có giống GoF Singleton hoàn toàn không. */
    public enum Verdict {
        YES_IDENTICAL,
        SAME_IDEA_BUT_PER_CONTAINER_VS_PER_CLASSLOADER,
        NO_SPRING_BEAN_IS_ALWAYS_PROTOTYPE
    }

    /** Cho sẵn để minh họa Q5: service POJO bình thường, không tự ép singleton bằng static. */
    public static final class InvoiceService {
    }

    /** Cho sẵn để minh họa Q5: mô phỏng DI container giữ 1 instance per container. */
    public static final class MiniDiContainer {

        private final Map<Class<?>, Object> singletons = new HashMap<>();

        public InvoiceService getInvoiceService() {
            return (InvoiceService) singletons.computeIfAbsent(InvoiceService.class, ignored -> new InvoiceService());
        }
    }

    /**
     * Cho sẵn (BẢN LỖI) để minh họa Q6: lưu trạng thái từng request vào instance field của singleton.
     * Khi hai caller xen kẽ nhau trên cùng instance, caller sau ghi đè dữ liệu của caller trước.
     */
    public static final class StatefulSingletonPricer {

        private long currentDiscountCents;

        public void setDiscountCents(long discountCents) {
            this.currentDiscountCents = discountCents;
        }

        public long applyDiscount(long subtotalCents) {
            return Math.max(0L, subtotalCents - currentDiscountCents);
        }
    }

    /**
     * Bản chuẩn cho singleton service trong DI container: hoàn toàn stateless,
     * mọi trạng thái của từng lời gọi nằm trong tham số và biến cục bộ trên stack.
     */
    public static final class StatelessSingletonPricer {

        /**
         * Tính giá cuối cùng sau khi trừ giảm giá, chặn dưới ở {@code 0}.
         *
         * @param subtotalCents tổng tạm tính (>= 0)
         * @param discountCents số tiền giảm (>= 0)
         * @return tổng tiền phải trả (>= 0)
         * @throws IllegalArgumentException nếu {@code subtotalCents < 0} hoặc {@code discountCents < 0}
         */
        public long finalPriceCents(long subtotalCents, long discountCents) {
            // SOLUTION-BEGIN throw Q6
            if (subtotalCents < 0 || discountCents < 0) {
                throw new IllegalArgumentException("subtotalCents and discountCents must be >= 0");
            }
            return Math.max(0L, subtotalCents - discountCents);
            // SOLUTION-END
        }
    }

    // Q5a — Spring singleton bean (per container) khác GoF Singleton (per ClassLoader).
    static final Verdict Q5_SPRING_SINGLETON_SAME_AS_GOF = Verdict.SAME_IDEA_BUT_PER_CONTAINER_VS_PER_CLASSLOADER; // SOLUTION-VALUE
    // Q5b — Hai MiniDiContainer độc lập tạo ra bao nhiêu InvoiceService khác nhau?
    static final Integer Q5_DISTINCT_INSTANCES_ACROSS_TWO_CONTAINERS = 2; // SOLUTION-VALUE
    // Q6a — Mutable field trên singleton bean gây bug chia sẻ trạng thái giữa các request.
    static final Boolean Q6_MUTABLE_FIELD_IN_SINGLETON_BEAN = true; // SOLUTION-VALUE
    // Q6b — Giá tiền bị sai mà Caller A nhận được (2000 - 100 = 1900 thay vì 1500) khi Caller B ghi đè field.
    static final Long Q6_CALLER_A_CORRUPTED_TOTAL_CENTS = 1900L; // SOLUTION-VALUE
}

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không hoàn toàn giống. GoF Singleton tự giữ một static instance cho cả ClassLoader và khóa constructor
 * khiến việc thay thế khi test rất khó. Spring singleton bean có phạm vi 1 instance cho mỗi ApplicationContext
 * (DI container): hai container khác nhau có hai bean riêng, còn bản thân class vẫn là POJO nhận
 * dependency qua constructor nên unit test dựng bao nhiêu instance tùy ý.
 * SOLUTION-END
 */

/* ANSWER Q6:
 * SOLUTION-BEGIN
 * Một Spring singleton service phục vụ đồng thời nhiều request từ các thread khác nhau. Nếu giữ dữ
 * liệu request trong mutable instance field (như currentDiscountCents), request B sẽ ghi đè dữ liệu
 * của request A gây sai lệch âm thầm và rất khó tái hiện. Service singleton phải giữ stateless: truyền
 * state qua tham số hoặc giữ trong biến cục bộ trên stack của từng thread.
 * SOLUTION-END
 */
