package phase06.d05_overmocking_refactoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Over-mocking, Tautological Tests và Functional Core / Imperative Shell
 *
 * <p>Nguồn: 06-testing.md, mục 5 (Over-mocking và Functional Core / Imperative Shell), câu 1–5.
 * Cần làm trước: d04_mockito_fundamentals.
 * Cách làm: điền dự đoán Q1–Q2, cài đặt {@code PureDiscountCalculator}, {@code CheckoutOrchestrator}
 * và {@code OvermockingDetector} cho Q3–Q5, hoàn thành ANSWER Q1–Q5; chạy {@code Ex01_FragileMockVsStateTestTest}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code PureDiscountCalculator.computeTotalCents(long subtotalCents, int discountPercent, long taxCents)}:
 *       <ul>
 *         <li>Validate {@code subtotalCents >= 0}, {@code 0 <= discountPercent <= 100}, {@code taxCents >= 0}
 *             (sai ném {@link IllegalArgumentException}).</li>
 *         <li>{@code discount = (subtotalCents * discountPercent) / 100}; kết quả {@code subtotalCents - discount + taxCents}.</li>
 *       </ul>
 *   </li>
 *   <li>{@code CheckoutOrchestrator(PureDiscountCalculator calculator, ReceiptStore store, PaymentGateway gateway)}:
 *       <ul>
 *         <li>{@code checkout(String orderId, long subtotalCents, int discountPercent, long taxCents)}:
 *             validate {@code orderId} non-blank, tính {@code totalCents} qua {@code calculator}, gọi {@code gateway.charge(orderId, totalCents)},
 *             chỉ lưu {@link Receipt(String orderId, long totalCents)} vào {@code store} nếu {@code charge} trả {@code true}
 *             và trả về {@code Optional.of(receipt)} (hoặc {@code Optional.empty()} nếu bị từ chối).</li>
 *       </ul>
 *   </li>
 *   <li>{@code OvermockingDetector.isSuspiciousTestProfile(int mockCount, int stubLines, int internalHelperVerifies, int domainOutcomeAssertions)}:
 *       <ul>
 *         <li>Validate mọi tham số {@code >= 0} (sai ném {@link IllegalArgumentException}).</li>
 *         <li>Trả {@code true} (nghi over-mocking) khi thỏa bất kỳ điều kiện nào:
 *             {@code domainOutcomeAssertions == 0}, hoặc {@code internalHelperVerifies > domainOutcomeAssertions},
 *             hoặc {@code mockCount >= 4 && stubLines > domainOutcomeAssertions * 3}.</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Test chỉ mock các helper nội bộ và verify số lần gọi có bắt được bug logic trong bản thân các helper đó không?
 *   Bắt đầu   : nếu test mock toàn bộ helper tính thuế/giảm giá và chỉ verify thứ tự gọi, nó có kiểm chứng được
 *               logic thật bên trong các helper đó không? Điền {@code Q1_OVERMOCKED_TEST_CATCHES_REAL_HELPER_BUG}.
 *   Kiểm chứng: chạy {@code q01_overmockedTestMissesHelperBugPrediction} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khi một service cộng nhầm giảm giá thay vì trừ giảm giá, vì sao test dùng mock cứng vẫn có thể báo xanh?
 *   Bắt đầu   : đọc {@code BrokenCheckoutWithSignBug} bên dưới: hàm {@code totalWithBrokenSign} viết nhầm
 *               {@code subtotal + discount} thay vì {@code subtotal - discount}. Nếu một mock test stub
 *               {@code calc.applyDiscount(...)} trả giá trị sai hoặc không assert số tiền đầu ra thật,
 *               {@code BrokenCheckoutWithSignBug.demonstrateTautologicalMockPass()} có vẫn trả {@code true} (test xanh giả) không?
 *               Điền {@code Q2_MOCK_ONLY_TEST_PASSES_DESPITE_SIGN_BUG}.
 *   Kiểm chứng: chạy {@code q02_tautologicalMockPassesWithSignBugPrediction} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE + TỰ TRẢ LỜI] Làm sao tách Functional Core thuần Java để unit test không cần bất kỳ mock nào?
 *   Bắt đầu   : cài đặt {@code PureDiscountCalculator.computeTotalCents(long, int, long)}.
 *   Kiểm chứng: chạy {@code q03_pureDiscountCalculatorNeedsZeroMocks} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE + TỰ TRẢ LỜI] Tầng Imperative Shell nên được test như thế nào sau khi tách core?
 *   Bắt đầu   : cài đặt {@code CheckoutOrchestrator.checkout(...)}.
 *   Kiểm chứng: chạy {@code q04_checkoutOrchestratorWithFakeStoreAndBoundaryStub} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [CODE + TỰ TRẢ LỜI] Những dấu hiệu nào khi code review cho thấy một file test đang bị over-mocking?
 *   Bắt đầu   : cài đặt {@code OvermockingDetector.isSuspiciousTestProfile(int, int, int, int)} theo hợp đồng API.
 *   Kiểm chứng: chạy {@code q05_overmockingDetectorFlagsFragileProfiles} và viết {@code ANSWER Q5}.
 */
public final class Ex01_FragileMockVsStateTest {

    private Ex01_FragileMockVsStateTest() {
    }

    // Q1 — Test mock toàn bộ helper nội bộ và chỉ verify lời gọi có bắt được bug trong helper thật không?
    static final Boolean Q1_OVERMOCKED_TEST_CATCHES_REAL_HELPER_BUG = false; // SOLUTION-VALUE

    // Q2 — Test tautological chỉ mock và không kiểm tra công thức thật có thể vẫn xanh dù service cộng nhầm dấu '+' không?
    static final Boolean Q2_MOCK_ONLY_TEST_PASSES_DESPITE_SIGN_BUG = true; // SOLUTION-VALUE

    public interface DiscountHelper {
        long computeDiscount(long subtotalCents, int discountPercent);
    }

    /** Cho sẵn để minh họa lỗi: service thật cộng nhầm discount thay vì trừ. */
    static final class BrokenCheckoutWithSignBug {
        private final DiscountHelper helper;

        BrokenCheckoutWithSignBug(DiscountHelper helper) {
            this.helper = helper;
        }

        long totalWithBrokenSign(long subtotalCents, int discountPercent, long taxCents) {
            long discount = helper.computeDiscount(subtotalCents, discountPercent);
            return subtotalCents + discount + taxCents; // BUG: lẽ ra phải trừ discount!
        }

        static boolean demonstrateTautologicalMockPass() {
            // Một test over-mock có thể stub helper trả -200 để khớp kết quả mong đợi 1000 + (-200) + 50 = 850,
            // hoặc chỉ verify helper được gọi 1 lần -> test xanh dù dấu '+' trong service bị sai!
            DiscountHelper riggedStub = (sub, pct) -> -200L;
            long result = new BrokenCheckoutWithSignBug(riggedStub).totalWithBrokenSign(1000L, 20, 50L);
            return result == 850L;
        }
    }

    public record Receipt(String orderId, long totalCents) {
    }

    public interface ReceiptStore {
        void save(Receipt receipt);

        List<Receipt> findAll();
    }

    public interface PaymentGateway {
        boolean charge(String orderId, long amountCents);
    }

    public static final class InMemoryReceiptStore implements ReceiptStore {
        private final List<Receipt> receipts = new ArrayList<>();

        @Override
        public void save(Receipt receipt) {
            receipts.add(receipt);
        }

        @Override
        public List<Receipt> findAll() {
            return List.copyOf(receipts);
        }
    }

    public static final class PureDiscountCalculator {
        public long computeTotalCents(long subtotalCents, int discountPercent, long taxCents) {
            // SOLUTION-BEGIN throw Q3
            if (subtotalCents < 0 || discountPercent < 0 || discountPercent > 100 || taxCents < 0) {
                throw new IllegalArgumentException("Invalid pricing parameters");
            }
            long discount = (subtotalCents * discountPercent) / 100;
            return subtotalCents - discount + taxCents;
            // SOLUTION-END
        }
    }

    public static final class CheckoutOrchestrator {
        private final PureDiscountCalculator calculator;
        private final ReceiptStore store;
        private final PaymentGateway gateway;

        public CheckoutOrchestrator(PureDiscountCalculator calculator, ReceiptStore store, PaymentGateway gateway) {
            this.calculator = Objects.requireNonNull(calculator, "calculator");
            this.store = Objects.requireNonNull(store, "store");
            this.gateway = Objects.requireNonNull(gateway, "gateway");
        }

        public java.util.Optional<Receipt> checkout(String orderId, long subtotalCents, int discountPercent, long taxCents) {
            // SOLUTION-BEGIN throw Q4
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("orderId must not be blank");
            }
            long total = calculator.computeTotalCents(subtotalCents, discountPercent, taxCents);
            if (!gateway.charge(orderId, total)) {
                return java.util.Optional.empty();
            }
            Receipt receipt = new Receipt(orderId, total);
            store.save(receipt);
            return java.util.Optional.of(receipt);
            // SOLUTION-END
        }
    }

    public static final class OvermockingDetector {
        private OvermockingDetector() {
        }

        public static boolean isSuspiciousTestProfile(
                int mockCount, int stubLines, int internalHelperVerifies, int domainOutcomeAssertions) {
            // SOLUTION-BEGIN throw Q5
            if (mockCount < 0 || stubLines < 0 || internalHelperVerifies < 0 || domainOutcomeAssertions < 0) {
                throw new IllegalArgumentException("Counts must be >= 0");
            }
            if (domainOutcomeAssertions == 0) {
                return true;
            }
            if (internalHelperVerifies > domainOutcomeAssertions) {
                return true;
            }
            return mockCount >= 4 && stubLines > domainOutcomeAssertions * 3;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Không. Khi mọi helper tính toán đều bị thay bằng mock, logic thật của helper không hề chạy trong test; hơn nữa chỉ verify thứ tự/số lần gọi còn làm test gãy mỗi lần đổi cấu trúc nội bộ.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Mock trả về giá trị giả do chính người viết test bịa ra hoặc chỉ verify tương tác mà bỏ qua tính đúng của đầu ra. Do đó bug cộng nhầm thành trừ trong service vẫn qua lọt mà test vẫn báo xanh (tautological test).
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Đưa toàn bộ phép tính, validate và rule nghiệp vụ vào lớp thuần Java không I/O (Functional Core) như PureDiscountCalculator. Unit test gọi trực tiếp hàm với dữ liệu thật nên cực nhanh, không cần mock và bắt mọi bug công thức.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Imperative Shell chỉ điều phối core với các boundary I/O (store, gateway). Ta giữ core thật, dùng Fake nhẹ cho store (InMemoryReceiptStore) và stub/verify tối thiểu ở cổng thanh toán biên ngoài.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Các dấu hiệu rõ nhất gồm: thiếu assertion về kết quả nghiệp vụ, verify nhiều lời gọi helper nội bộ hơn kết quả domain, setup stub dài hơn phần act+assert, hoặc mock trả về mock khác.
 * SOLUTION-END
 */
