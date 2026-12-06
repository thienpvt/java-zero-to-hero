package phase03.d21_capstone;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Capstone chọn pattern — 4 tình huống thiết kế thực tế (Pattern Selection Exercise)
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục Pattern Selection Exercise (Case 1–4).
 * Cần làm trước: {@code OrderApplicationService}.
 * Cách làm: điền 4 dự đoán và cài code cho cả 4 tình huống trong {@code PatternSelectionLab};
 * chạy {@code PatternSelectionLabTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * B7 [DỰ ĐOÁN + CODE] Chọn đúng pattern cho 4 tình huống thực tế và giải thích trade-off.
 *   Case 1 (CreditCard / BankTransfer / Wallet):
 *     - Dự đoán {@code B7_CASE1_STRATEGY_WITH_FACTORY}: Strategy cho hành vi tính phí/thanh toán,
 *       Factory chỉ xuất hiện khi cần ánh xạ mã đầu vào lúc runtime ({@code "CARD"}, {@code "BANK"}, {@code "WALLET"}).
 *     - Code: cài {@code PaymentMethodFactory.forCode(String)} trả về đúng {@code PaymentMethodPolicy}
 *       hoặc ném {@code IllegalArgumentException} nếu mã null/không hỗ trợ.
 *   Case 2 (logging, metrics, authorization quanh cùng một service):
 *     - Dự đoán {@code B7_CASE2_OUTERMOST_IS_AUTH_PROXY}: {@code AuthorizationProxy} bọc ngoài cùng
 *       để chặn caller trái phép trước khi vào {@code LoggingDecorator} / {@code MetricsDecorator} / service thật.
 *     - Code: cài {@code AuthorizationProxy.execute}, {@code LoggingDecorator.execute}, {@code MetricsDecorator.execute}.
 *   Case 3 (3 payment providers với SDK khác nhau):
 *     - Dự đoán {@code B7_CASE3_ADAPTER_ISOLATES_SDK}: Adapter cách ly kiểu/đơn vị của SDK ngoài khỏi domain {@code PaymentPort}.
 *     - Code: cài {@code StripePaymentAdapter.charge(String orderId, long amountCents)} chuyển sang {@code LegacyStripeSdk}.
 *   Case 4 (CSV / JSON / XML: read -> validate -> transform -> persist):
 *     - Dự đoán {@code B7_CASE4_STRATEGY_AVOIDS_SUBCLASS_EXPLOSION}: chọn Template Method khi khung cố định
 *       và ít biến thể; chuyển sang Strategy khi từng bước (như transform/persist) thay đổi độc lập.
 *     - Code: cài {@code StrategyImportFlow.run(String rawInput)} ghép 4 step interfaces.
 *   Kiểm chứng: chạy mọi test {@code b07_*} trong {@code PatternSelectionLabTest}.
 *   Hoàn thành khi: mọi test {@code b07_*} xanh và {@code ANSWER B7} nêu rõ lựa chọn + trade-off của cả 4 case.
 */
public final class PatternSelectionLab {

    private PatternSelectionLab() {
    }

    // ─── Dự đoán cho 4 tình huống Pattern Selection ───────────────────────────────────────────────

    static final Boolean B7_CASE1_STRATEGY_WITH_FACTORY = true; // SOLUTION-VALUE
    static final Boolean B7_CASE2_OUTERMOST_IS_AUTH_PROXY = true; // SOLUTION-VALUE
    static final Boolean B7_CASE3_ADAPTER_ISOLATES_SDK = true; // SOLUTION-VALUE
    static final Boolean B7_CASE4_STRATEGY_AVOIDS_SUBCLASS_EXPLOSION = true; // SOLUTION-VALUE

    // ─── Case 1: Strategy + Factory lookup theo mã phương thức ────────────────────────────────────

    public interface PaymentMethodPolicy {
        String methodCode();

        long feeCents(long amountCents);
    }

    public static final class CreditCardPolicy implements PaymentMethodPolicy {
        @Override
        public String methodCode() {
            return "CARD";
        }

        @Override
        public long feeCents(long amountCents) {
            return amountCents * 2 / 100;
        }
    }

    public static final class BankTransferPolicy implements PaymentMethodPolicy {
        @Override
        public String methodCode() {
            return "BANK";
        }

        @Override
        public long feeCents(long amountCents) {
            return 1_000L;
        }
    }

    public static final class WalletPolicy implements PaymentMethodPolicy {
        @Override
        public String methodCode() {
            return "WALLET";
        }

        @Override
        public long feeCents(long amountCents) {
            return 0L;
        }
    }

    /** Factory chỉ đóng vai trò chọn Strategy phù hợp từ mã chuỗi cấu hình/request lúc runtime. */
    public static final class PaymentMethodFactory {

        private static final Map<String, PaymentMethodPolicy> POLICIES = Map.of(
                "CARD", new CreditCardPolicy(),
                "BANK", new BankTransferPolicy(),
                "WALLET", new WalletPolicy());

        private PaymentMethodFactory() {
        }

        /**
         * Tra cứu {@link PaymentMethodPolicy} theo mã {@code "CARD"}, {@code "BANK"} hoặc {@code "WALLET"}.
         *
         * @param code mã phương thức (không null; so khớp chính xác sau khi {@code strip()})
         * @return policy tương ứng
         * @throws IllegalArgumentException nếu {@code code} null hoặc không được hỗ trợ
         */
        public static PaymentMethodPolicy forCode(String code) {
            // SOLUTION-BEGIN throw B7
            if (code == null) {
                throw new IllegalArgumentException("Unsupported payment method: null");
            }
            PaymentMethodPolicy policy = POLICIES.get(code.strip());
            if (policy == null) {
                throw new IllegalArgumentException("Unsupported payment method: " + code);
            }
            return policy;
            // SOLUTION-END
        }
    }

    // ─── Case 2: Authorization Proxy (chặn) + Logging/Metrics Decorator (bổ sung) ─────────────────

    public interface OrderActionService {
        String execute(String callerRole, String command);
    }

    public static final class RealOrderActionService implements OrderActionService {
        public final List<String> executed = new ArrayList<>();

        @Override
        public String execute(String callerRole, String command) {
            executed.add("exec:" + command);
            return "ok:" + command;
        }
    }

    /**
     * Protection Proxy: chỉ cho phép vai trò {@code "ADMIN"}; mọi vai trò khác ném
     * {@link SecurityException} trước khi chạm tới các decorator hoặc service bên trong.
     */
    public static final class AuthorizationProxy implements OrderActionService {

        private final OrderActionService next;

        public AuthorizationProxy(OrderActionService next) {
            this.next = Objects.requireNonNull(next);
        }

        @Override
        public String execute(String callerRole, String command) {
            // SOLUTION-BEGIN throw B7
            if (!"ADMIN".equals(callerRole)) {
                throw new SecurityException("Access denied for role: " + callerRole);
            }
            return next.execute(callerRole, command);
            // SOLUTION-END
        }
    }

    /** Decorator ghi log trước khi chuyển tiếp lời gọi. */
    public static final class LoggingDecorator implements OrderActionService {

        private final OrderActionService next;
        private final List<String> telemetry;

        public LoggingDecorator(OrderActionService next, List<String> telemetry) {
            this.next = Objects.requireNonNull(next);
            this.telemetry = Objects.requireNonNull(telemetry);
        }

        @Override
        public String execute(String callerRole, String command) {
            // SOLUTION-BEGIN throw B7
            telemetry.add("log:" + command);
            return next.execute(callerRole, command);
            // SOLUTION-END
        }
    }

    /** Decorator đếm metric trước khi chuyển tiếp lời gọi. */
    public static final class MetricsDecorator implements OrderActionService {

        private final OrderActionService next;
        private final List<String> telemetry;

        public MetricsDecorator(OrderActionService next, List<String> telemetry) {
            this.next = Objects.requireNonNull(next);
            this.telemetry = Objects.requireNonNull(telemetry);
        }

        @Override
        public String execute(String callerRole, String command) {
            // SOLUTION-BEGIN throw B7
            telemetry.add("metric:" + command);
            return next.execute(callerRole, command);
            // SOLUTION-END
        }
    }

    // ─── Case 3: Adapter cách ly SDK của nhà cung cấp thanh toán khỏi domain port ──────────────────

    public interface PaymentPort {
        String charge(String orderId, long amountCents);
    }

    /** SDK bên thứ ba giả lập với signature và tên kiểu không khớp domain {@link PaymentPort}. */
    public static final class LegacyStripeSdk {
        public String makeCharge(int cents, String memo) {
            return "stripe:" + memo + ":" + cents;
        }
    }

    /** Adapter dịch lời gọi domain {@link PaymentPort#charge} sang {@link LegacyStripeSdk#makeCharge}. */
    public static final class StripePaymentAdapter implements PaymentPort {

        private final LegacyStripeSdk sdk;

        public StripePaymentAdapter(LegacyStripeSdk sdk) {
            this.sdk = Objects.requireNonNull(sdk);
        }

        @Override
        public String charge(String orderId, long amountCents) {
            // SOLUTION-BEGIN throw B7
            return sdk.makeCharge(Math.toIntExact(amountCents), Objects.requireNonNull(orderId));
            // SOLUTION-END
        }
    }

    // ─── Case 4: Template Method vs Strategy composition cho pipeline import ───────────────────────

    public abstract static class TemplateImporter {
        public final List<String> importRecords(String rawInput) {
            List<String> rows = read(rawInput);
            List<String> out = new ArrayList<>(rows.size());
            for (String row : rows) {
                String clean = validate(row);
                String transformed = transform(clean);
                out.add(persist(transformed));
            }
            return List.copyOf(out);
        }

        protected abstract List<String> read(String rawInput);

        protected abstract String validate(String row);

        protected abstract String transform(String clean);

        protected abstract String persist(String transformed);
    }

    public interface StepReader {
        List<String> read(String rawInput);
    }

    public interface StepValidator {
        String validate(String row);
    }

    public interface StepTransformer {
        String transform(String clean);
    }

    public interface StepPersister {
        String persist(String transformed);
    }

    /**
     * Pipeline dùng Strategy composition: khi {@code transform} hoặc {@code persist} thay đổi độc lập
     * với định dạng đầu vào (CSV/JSON/XML), ghép trực tiếp step mới mà không bùng nổ subclass.
     */
    public static final class StrategyImportFlow {

        private final StepReader reader;
        private final StepValidator validator;
        private final StepTransformer transformer;
        private final StepPersister persister;

        public StrategyImportFlow(StepReader reader, StepValidator validator,
                StepTransformer transformer, StepPersister persister) {
            this.reader = Objects.requireNonNull(reader);
            this.validator = Objects.requireNonNull(validator);
            this.transformer = Objects.requireNonNull(transformer);
            this.persister = Objects.requireNonNull(persister);
        }

        /**
         * Chạy tuần tự {@code read -> (validate -> transform -> persist)} cho từng dòng.
         *
         * @param rawInput dữ liệu thô (không null)
         * @return danh sách bản ghi đã persist (không thể thay đổi)
         * @throws IllegalArgumentException nếu {@code rawInput} null
         */
        public List<String> run(String rawInput) {
            // SOLUTION-BEGIN throw B7
            if (rawInput == null) {
                throw new IllegalArgumentException("rawInput must not be null");
            }
            List<String> rows = reader.read(rawInput);
            List<String> out = new ArrayList<>(rows.size());
            for (String row : rows) {
                String clean = validator.validate(row);
                String transformed = transformer.transform(clean);
                out.add(persister.persist(transformed));
            }
            return List.copyOf(out);
            // SOLUTION-END
        }
    }
}

/* ANSWER B7:
 * SOLUTION-BEGIN
 * - Case 1: Strategy (PaymentMethodPolicy) phù hợp vì mỗi phương thức thanh toán khác nhau ở thuật toán
 *   xử lý/tính phí trên cùng hợp đồng; Factory chỉ cần khi phải ánh xạ tên chuỗi hoặc cấu hình lúc runtime
 *   sang instance Strategy tương ứng.
 * - Case 2: Authorization là Proxy (có quyền chặn SecurityException trước khi chạm service); Logging và
 *   Metrics là Decorator (luôn chuyển tiếp và bổ sung đo đạc). AOP chỉ nên dùng khi concern rải khắp nhiều
 *   service và không che khuất nghiệp vụ cốt lõi.
 * - Case 3: Business layer không được import trực tiếp SDK của 3 payment provider vì sẽ coupling vào kiểu
 *   dữ liệu, đơn vị tiền và lỗi riêng của từng hãng. Adapter bọc từng SDK dưới cùng một PaymentPort.
 * - Case 4: Template Method gọn khi khung 4 bước cố định và số biến thể ít; nhưng khi transform hay
 *   persist thay đổi độc lập với read/validate (CSV/JSON/XML x nhiều đích lưu), Strategy composition tránh
 *   bùng nổ tổ hợp subclass và cho phép test từng bước độc lập.
 * SOLUTION-END
 */
