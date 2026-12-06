package phase03.d20_testability;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Testability — Bài 2: triệu chứng quá nhiều mock và bẫy over-mocking
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 20 (Testability as a Design Signal), câu 4–6.
 * Cần làm trước: Ex01_ExplicitDependencies.
 * Cách làm: chạy test trong Ex02_StaticAndMockSymptomTest bằng nút ▶ cạnh tên test (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q4 [DỰ ĐOÁN + CODE] Mock quá nhiều dependency trong một class báo hiệu điều gì?
 *   Bắt đầu   : đọc {@code BloatedCheckoutCoordinator} (gộp tính giá, thuế, lưu DB, thu tiền);
 *               điền hằng số {@code Q4_TOO_MANY_MOCKS} bằng một giá trị của {@code Signal}
 *               (thay {@code null}). Sau đó cài đặt kết quả đã tách thành 2 lớp gắn kết:
 *               {@code PricingEngine} (logic thuần, không cần mock) và
 *               {@code OrderFinalizer(OrderStore, PaymentPort)}.
 *   Kiểm chứng: chạy các test {@code q04_*}.
 *   Code      :
 *               <ul>
 *                 <li>{@code PricingEngine.computeNetTotal(List<OrderLine> lines, int discountPercent)}:
 *                     ném {@code IllegalArgumentException} nếu {@code lines == null || lines.isEmpty()},
 *                     có phần tử {@code null}, {@code sku} rỗng, {@code unitCents < 0}, {@code qty <= 0},
 *                     hoặc {@code discountPercent < 0 || discountPercent > 100}; ngược lại tính
 *                     {@code subtotal = sum(unitCents * qty)} và trả về
 *                     {@code subtotal - (subtotal * discountPercent / 100)}.</li>
 *                 <li>{@code OrderFinalizer.finalizeOrder(String orderId, long netTotalCents)}:
 *                     ném {@code IllegalArgumentException} nếu {@code orderId == null || orderId.isBlank()}
 *                     hoặc {@code netTotalCents <= 0}. Gọi {@code payment.charge(orderId, netTotalCents)}
 *                     trước để lấy {@code txId}; chỉ khi thu tiền thành công mới gọi
 *                     {@code store.save(orderId, netTotalCents, txId)} và trả về {@code txId}.</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q04_*} xanh và viết xong khối {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Unit test khó viết có thể phản ánh vấn đề thiết kế nào?
 *   Bắt đầu   : điền hằng số {@code Q5_HARD_TO_TEST_SIGNAL} bằng một giá trị của
 *               {@code DesignSignal} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q05_prediction}.
 *   Hoàn thành khi: test {@code q05_prediction} xanh và viết xong khối {@code ANSWER Q5}.
 * <p>
 * Q6 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khi mock gần như mọi class, test có còn chứng minh behavior quan trọng không?
 *   Bắt đầu   : đọc {@code OverMockedTestDemo} bên dưới (nơi {@code BuggyCheckout} quên trừ giảm giá
 *               nhưng vẫn gọi đủ 2 helper); điền hằng số {@code Q6_OVERMOCKED_PASSES_DESPITE_BUG}
 *               (thay {@code null}) để dự đoán xem test over-mocked chỉ đếm lượt gọi có vẫn xanh
 *               dù kết quả tính tiền sai hoàn toàn không.
 *   Kiểm chứng: chạy {@code q06_prediction}.
 *   Hoàn thành khi: test {@code q06_prediction} xanh và viết xong khối {@code ANSWER Q6}.
 */
public class Ex02_StaticAndMockSymptom {

    /** Mock quá nhiều dependency báo hiệu điều gì. */
    public enum Signal {
        FASTER_TESTS,
        CLASS_HAS_TOO_MANY_RESPONSIBILITIES,
        STRONG_TYPING
    }

    /** Vấn đề thiết kế khi unit test khó viết. */
    public enum DesignSignal {
        HIGH_COUPLING_AND_HIDDEN_STATE,
        WEAK_TYPING,
        MISSING_COMMENTS
    }

    /** Dòng hàng trong đơn. */
    public record OrderLine(String sku, long unitCents, int qty) {
    }

    /** Cổng lưu đơn đã chốt. */
    public interface OrderStore {

        void save(String orderId, long netTotalCents, String transactionId);
    }

    /** Cổng thanh toán. */
    public interface PaymentPort {

        String charge(String orderId, long amountCents);
    }

    /**
     * Cho sẵn (phản ví dụ trước khi tách): một coordinator ôm cả tính giá trị thuần lẫn
     * giao tiếp thanh toán và lưu trữ, khiến test mọi kịch bản tính tiền đều phải mock 4 nơi.
     */
    public static final class BloatedCheckoutCoordinator {

        private final Object pricingRule;
        private final Object discountRule;
        private final OrderStore store;
        private final PaymentPort payment;

        public BloatedCheckoutCoordinator(
                Object pricingRule, Object discountRule, OrderStore store, PaymentPort payment) {
            this.pricingRule = pricingRule;
            this.discountRule = discountRule;
            this.store = store;
            this.payment = payment;
        }

        public int collaboratorCount() {
            return (pricingRule != null ? 1 : 0)
                    + (discountRule != null ? 1 : 0)
                    + (store != null ? 1 : 0)
                    + (payment != null ? 1 : 0);
        }
    }

    /**
     * Sau refactor (1/2): logic tính tiền thuần, không phụ thuộc I/O nên test trực tiếp
     * bằng dữ liệu đầu vào/đầu ra, cần 0 mock.
     */
    public static final class PricingEngine {

        public long computeNetTotal(List<OrderLine> lines, int discountPercent) {
            // SOLUTION-BEGIN throw Q4
            if (lines == null || lines.isEmpty()) {
                throw new IllegalArgumentException("Danh sách mặt hàng không được rỗng.");
            }
            if (discountPercent < 0 || discountPercent > 100) {
                throw new IllegalArgumentException("Phần trăm giảm giá phải nằm trong [0, 100].");
            }
            long subtotal = 0;
            for (OrderLine line : lines) {
                if (line == null || line.sku() == null || line.sku().isBlank()) {
                    throw new IllegalArgumentException("OrderLine và SKU không được rỗng.");
                }
                if (line.unitCents() < 0) {
                    throw new IllegalArgumentException("Đơn giá không được âm: " + line.sku());
                }
                if (line.qty() <= 0) {
                    throw new IllegalArgumentException("Số lượng phải dương: " + line.sku());
                }
                subtotal += line.unitCents() * line.qty();
            }
            return subtotal - (subtotal * discountPercent / 100);
            // SOLUTION-END
        }
    }

    /**
     * Sau refactor (2/2): chỉ điều phối bước thu tiền và lưu đơn với 2 port rõ ràng.
     */
    public static final class OrderFinalizer {

        private final OrderStore store;
        private final PaymentPort payment;

        public OrderFinalizer(OrderStore store, PaymentPort payment) {
            if (store == null || payment == null) {
                throw new IllegalArgumentException("OrderStore và PaymentPort phải khác null.");
            }
            this.store = store;
            this.payment = payment;
        }

        public String finalizeOrder(String orderId, long netTotalCents) {
            // SOLUTION-BEGIN throw Q4
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("OrderId không được rỗng.");
            }
            if (netTotalCents <= 0) {
                throw new IllegalArgumentException("Số tiền thanh toán phải dương.");
            }
            String txId = payment.charge(orderId, netTotalCents);
            store.save(orderId, netTotalCents, txId);
            return txId;
            // SOLUTION-END
        }
    }

    /**
     * Thí nghiệm cho Q6: {@code BuggyCheckout} có lỗi nghiêm trọng là quên áp dụng mức giảm 10%
     * (trả về nguyên {@code baseCents} 2000 thay vì 1800) nhưng vẫn gọi đủ helper và store.
     */
    public static final class OverMockedTestDemo {

        private OverMockedTestDemo() {
        }

        interface DiscountHelper {
            long discountOf(long baseCents);
        }

        static final class BuggyCheckout {
            private final DiscountHelper helper;
            private final OrderStore store;

            BuggyCheckout(DiscountHelper helper, OrderStore store) {
                this.helper = helper;
                this.store = store;
            }

            long checkout(String orderId, long baseCents) {
                helper.discountOf(baseCents); // gọi helper nhưng cố tình bỏ qua kết quả (bug!)
                long finalTotal = baseCents;
                store.save(orderId, finalTotal, "tx-1");
                return finalTotal;
            }
        }

        /** Test over-mocked chỉ kiểm tra xem helper và store có được gọi đúng số lần hay không. */
        public static boolean overMockedInteractionTestPasses() {
            int[] calls = {0};
            BuggyCheckout checkout = new BuggyCheckout(
                    base -> {
                        calls[0]++;
                        return 200L;
                    },
                    (id, total, tx) -> calls[0]++);
            checkout.checkout("o-1", 2_000L);
            return calls[0] == 2;
        }

        /** Test dùng in-memory fake kiểm tra kết quả quan sát được (số tiền thực sự đã lưu). */
        public static boolean observableFakeTestPasses() {
            Map<String, Long> savedTotals = new HashMap<>();
            BuggyCheckout checkout = new BuggyCheckout(
                    base -> base * 10 / 100,
                    (id, total, tx) -> savedTotals.put(id, total));
            checkout.checkout("o-1", 2_000L);
            return Long.valueOf(1_800L).equals(savedTotals.get("o-1"));
        }
    }

    // Q4 — mock quá nhiều dependency là dấu hiệu gì.
    static final Signal Q4_TOO_MANY_MOCKS = Signal.CLASS_HAS_TOO_MANY_RESPONSIBILITIES; // SOLUTION-VALUE

    // Q5 — unit test khó viết phản ánh vấn đề thiết kế nào.
    static final DesignSignal Q5_HARD_TO_TEST_SIGNAL = DesignSignal.HIGH_COUPLING_AND_HIDDEN_STATE; // SOLUTION-VALUE

    // Q6 — OverMockedTestDemo.overMockedInteractionTestPasses() có vẫn trả về true dù BuggyCheckout tính sai tiền?
    static final Boolean Q6_OVERMOCKED_PASSES_DESPITE_BUG = true; // SOLUTION-VALUE
}

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Khi một class đòi hỏi quá nhiều mock để dựng test, đó là tín hiệu class đang gộp nhiều nhóm
 * trách nhiệm (như BloatedCheckoutCoordinator). Tách phần tính toán thuần sang PricingEngine
 * (0 mock) và phần điều phối I/O sang OrderFinalizer (chỉ 2 port) giúp test gọn và rõ ràng hơn.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Unit test khó viết là tín hiệu cảnh báo thiết kế đang có coupling cao, dependency ẩn (tự new
 * hoặc gọi static I/O bên trong), hoặc trộn lẫn logic thuần với hạ tầng. Giải pháp đúng là sửa
 * ranh giới thiết kế thay vì cố thêm công cụ mock phức tạp.
 * SOLUTION-END
 */

/* ANSWER Q6:
 * SOLUTION-BEGIN
 * Không còn chứng minh được behavior quan trọng. Như OverMockedTestDemo cho thấy, test chỉ kiểm
 * tra tương tác với mock (helper và store được gọi) vẫn xanh khi BuggyCheckout bỏ qua tiền giảm
 * giá và lưu sai 2000 thay vì 1800. Test dùng logic thật cộng fake tối giản cho boundary ngoài
 * mới bắt được lỗi kết quả quan sát được.
 * SOLUTION-END
 */
