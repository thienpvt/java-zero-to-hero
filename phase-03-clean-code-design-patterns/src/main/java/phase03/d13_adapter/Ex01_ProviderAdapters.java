package phase03.d13_adapter;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Adapter — Bài 1: bọc nhiều SDK không tương thích sau một cổng {@code PaymentGateway}.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 13 (Adapter Pattern), câu 1–5.
 * Cần làm trước: {@code d12_builder}.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_ProviderAdaptersTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Adapter giải quyết vấn đề gì?
 *   Bắt đầu   : so sánh hai SDK cho sẵn ({@code StripeSdk.createCharge(int, String)} và
 *               {@code LegacyBankSdk.transferVnd(BigDecimal)}) với cổng ứng dụng
 *               {@code PaymentGateway.charge(long)}; điền {@code Q1_ADAPTER_PROBLEM}.
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q1} nêu rõ chuyển interface của hệ ngoài về
 *               interface mà application mong muốn.
 *
 * <p>
 * Q2 [DỰ ĐOÁN] Adapter khác Decorator thế nào?
 *   Bắt đầu   : đối chiếu {@code StripeAdapter} (đầu vào/đầu ra khác hoàn toàn {@code StripeSdk})
 *               với Decorator (bọc và giữ nguyên cùng interface); điền {@code Q2_ADAPTER_VS_DECORATOR}.
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} phân biệt đổi interface/kiểu trả về vs giữ nguyên.
 *
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Vì sao wrap third-party SDK bằng adapter có lợi?
 *   Bắt đầu   : điền {@code Q3_WRAP_SDK_BENEFIT} (thay {@code null}).
 *   Code      : cài đặt {@code StripeAdapter.charge(long)} và {@code LegacyBankAdapter.charge(long)}
 *               theo đúng contract:
 *               <ul>
 *                 <li>Cả hai adapter: nếu {@code amountCents <= 0} → ném
 *                     {@code IllegalArgumentException}.</li>
 *                 <li>{@code StripeAdapter}: chuyển {@code amountCents} sang {@code int} bằng
 *                     {@code Math.toIntExact(amountCents)} (tránh cắt bit âm thầm; nếu tràn
 *                     {@code int} thì để {@code ArithmeticException} tự ném ra), gọi
 *                     {@code sdk.createCharge(cents, "VND")}. Nếu {@code txId > 0} trả
 *                     {@code new ChargeResult(true, "stripe:" + txId)}; ngược lại trả
 *                     {@code new ChargeResult(false, "stripe:declined")}.</li>
 *                 <li>{@code LegacyBankAdapter}: gọi
 *                     {@code sdk.transferVnd(BigDecimal.valueOf(amountCents))}. Nếu phản hồi
 *                     bắt đầu bằng {@code "OK:"} → trả
 *                     {@code new ChargeResult(true, "bank:" + response.substring(3))}; nếu bắt đầu
 *                     bằng {@code "ERR:"} → trả
 *                     {@code new ChargeResult(false, "bank:err:" + response.substring(4))}; mọi
 *                     phản hồi khác (hoặc {@code null}) → ném {@code IllegalStateException}.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q03_*}.
 *   Hoàn thành khi: mọi test {@code q03_*} xanh và {@code ANSWER Q3} nêu rõ gom phụ thuộc SDK
 *               về một ranh giới duy nhất.
 *
 * <p>
 * Q4 [DỰ ĐOÁN + CODE] Adapter giúp testing thế nào?
 *   Bắt đầu   : điền {@code Q4_ADAPTER_HELPS_TESTING} (thay {@code null}).
 *   Code      : cài đặt {@code CheckoutClient.payOrder(long amountCents)}:
 *               gọi {@code ChargeResult result = gateway.charge(amountCents)}; nếu
 *               {@code result.approved()} trả {@code "PAID:" + result.reference()}, ngược lại trả
 *               {@code "FAILED:" + result.reference()}.
 *   Kiểm chứng: chạy {@code q04_*} (test {@code CheckoutClient} với cả hai adapter và một fake
 *               {@code PaymentGateway} tất định).
 *   Hoàn thành khi: mọi test {@code q04_*} xanh và {@code ANSWER Q4} giải thích test nghiệp vụ
 *               chỉ cần fake {@code PaymentGateway} thay vì SDK thật hay mạng.
 *
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khi {@code StripeSdk} đổi API, adapter giúp giới hạn blast radius ra sao?
 *   Bắt đầu   : giả sử {@code StripeSdk.createCharge} đổi chữ ký từ
 *               {@code (int cents, String currency)} thành {@code (int cents, String currency, String idempotencyKey)};
 *               điền {@code Q5_NON_ADAPTER_CALLERS_TO_CHANGE} (số lượng class nghiệp vụ như
 *               {@code CheckoutClient} phải sửa).
 *   Kiểm chứng: chạy {@code q05_prediction}.
 *   Hoàn thành khi: test xanh và viết xong {@code ANSWER Q5}.
 */
public class Ex01_ProviderAdapters {

    /** Vấn đề cốt lõi Adapter Pattern giải quyết. */
    public enum ProblemType {
        REDUCE_NETWORK_LATENCY,
        EXTERNAL_INTERFACE_DIFFERS_FROM_APP_INTERFACE,
        ADD_NEW_METHODS_TO_FINAL_CLASSES
    }

    /** Khác biệt giữa Adapter và Decorator. */
    public enum Difference {
        SAME_PATTERN,
        ADAPTER_CHANGES_INTERFACE_DECORATOR_KEEPS_IT,
        DECORATOR_IS_ONLY_FOR_STREAMS
    }

    /** Kết quả chuẩn hóa mà application mong muốn nhận từ cổng thanh toán. */
    public record ChargeResult(boolean approved, String reference) {
    }

    /** Port nội bộ của application. */
    public interface PaymentGateway {

        ChargeResult charge(long amountCents);
    }

    /**
     * Cho sẵn, không sửa: SDK thứ nhất dùng kiểu {@code int}, nhận {@code currency} và trả
     * {@code txId > 0} hoặc {@code -1} nếu bị từ chối.
     */
    public static final class StripeSdk {

        private int nextTxId = 1_000;
        private int lastCents;
        private String lastCurrency;
        private boolean approved = true;

        public int createCharge(int cents, String currency) {
            this.lastCents = cents;
            this.lastCurrency = currency;
            return approved ? ++nextTxId : -1;
        }

        public void setApproved(boolean approved) {
            this.approved = approved;
        }

        public int lastCents() {
            return lastCents;
        }

        public String lastCurrency() {
            return lastCurrency;
        }
    }

    /**
     * Cho sẵn, không sửa: SDK thứ hai dùng {@code BigDecimal} và trả chuỗi định dạng
     * {@code "OK:<ref>"} hoặc {@code "ERR:<code>"}.
     */
    public static final class LegacyBankSdk {

        private BigDecimal lastAmountVnd;
        private boolean healthy = true;

        public String transferVnd(BigDecimal amountVnd) {
            this.lastAmountVnd = amountVnd;
            return healthy ? "OK:REF-" + amountVnd.toPlainString() : "ERR:503";
        }

        public void setHealthy(boolean healthy) {
            this.healthy = healthy;
        }

        public BigDecimal lastAmountVnd() {
            return lastAmountVnd;
        }
    }

    // Q1 — Adapter giải quyết vấn đề gì.
    static final ProblemType Q1_ADAPTER_PROBLEM = ProblemType.EXTERNAL_INTERFACE_DIFFERS_FROM_APP_INTERFACE; // SOLUTION-VALUE

    // Q2 — Adapter khác Decorator thế nào.
    static final Difference Q2_ADAPTER_VS_DECORATOR = Difference.ADAPTER_CHANGES_INTERFACE_DECORATOR_KEEPS_IT; // SOLUTION-VALUE

    // Q3 — bọc third-party SDK bằng adapter có giúp cô lập khác biệt kiểu và format lỗi không.
    static final Boolean Q3_WRAP_SDK_BENEFIT = true; // SOLUTION-VALUE

    // Q4 — Adapter giúp unit test nghiệp vụ dễ hơn bằng cách cho phép thay thế bằng fake port.
    static final Boolean Q4_ADAPTER_HELPS_TESTING = true; // SOLUTION-VALUE

    // Q5 — khi StripeSdk.createCharge đổi chữ ký, có bao nhiêu caller bên ngoài StripeAdapter (như CheckoutClient) phải sửa.
    static final Integer Q5_NON_ADAPTER_CALLERS_TO_CHANGE = 0; // SOLUTION-VALUE

    /** Chuyển đổi lời gọi {@code PaymentGateway} sang {@code StripeSdk}. */
    public static final class StripeAdapter implements PaymentGateway {

        private final StripeSdk sdk;

        public StripeAdapter(StripeSdk sdk) {
            this.sdk = Objects.requireNonNull(sdk, "sdk");
        }

        @Override
        public ChargeResult charge(long amountCents) {
            // SOLUTION-BEGIN throw Q3
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            int cents = Math.toIntExact(amountCents);
            int txId = sdk.createCharge(cents, "VND");
            if (txId > 0) {
                return new ChargeResult(true, "stripe:" + txId);
            }
            return new ChargeResult(false, "stripe:declined");
            // SOLUTION-END
        }
    }

    /** Chuyển đổi lời gọi {@code PaymentGateway} sang {@code LegacyBankSdk}. */
    public static final class LegacyBankAdapter implements PaymentGateway {

        private final LegacyBankSdk sdk;

        public LegacyBankAdapter(LegacyBankSdk sdk) {
            this.sdk = Objects.requireNonNull(sdk, "sdk");
        }

        @Override
        public ChargeResult charge(long amountCents) {
            // SOLUTION-BEGIN throw Q3
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            String response = sdk.transferVnd(BigDecimal.valueOf(amountCents));
            if (response == null) {
                throw new IllegalStateException("Phản hồi từ LegacyBankSdk bị null.");
            }
            if (response.startsWith("OK:")) {
                return new ChargeResult(true, "bank:" + response.substring(3));
            }
            if (response.startsWith("ERR:")) {
                return new ChargeResult(false, "bank:err:" + response.substring(4));
            }
            throw new IllegalStateException("Phản hồi không hợp lệ từ LegacyBankSdk: " + response);
            // SOLUTION-END
        }
    }

    /** Nghiệp vụ checkout chỉ phụ thuộc vào port {@code PaymentGateway}, không biết SDK nào. */
    public static final class CheckoutClient {

        private final PaymentGateway gateway;

        public CheckoutClient(PaymentGateway gateway) {
            this.gateway = Objects.requireNonNull(gateway, "gateway");
        }

        public String payOrder(long amountCents) {
            // SOLUTION-BEGIN throw Q4
            ChargeResult result = gateway.charge(amountCents);
            return result.approved()
                    ? "PAID:" + result.reference()
                    : "FAILED:" + result.reference();
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Adapter chuyển đổi interface không tương thích của hệ thống ngoài (StripeSdk dùng int + -1,
 * LegacyBankSdk dùng BigDecimal + chuỗi "OK:/ERR:") thành interface đồng nhất PaymentGateway
 * mà application định nghĩa. Nghiệp vụ chỉ làm việc với ChargeResult.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Adapter thay đổi interface (từ createCharge/transferVnd sang charge(long) trả ChargeResult) để
 * hai bên không khớp nối được với nhau. Decorator giữ nguyên hoàn toàn interface PaymentGateway
 * và chỉ bổ sung hành vi trước/sau lời gọi tới đối tượng cùng interface.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Bọc third-party SDK bằng adapter giữ kiểu dữ liệu thô, magic string ("OK:", "ERR:", -1) và
 * quy đổi tràn số (Math.toIntExact) nằm gọn trong lớp adapter. Nghiệp vụ bên trong sạch sẽ và
 * không bị import các class đặc thù của nhà cung cấp.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Vì CheckoutClient chỉ nhận interface PaymentGateway, unit test có thể truyền một fake
 * lambda đơn giản (amount -> new ChargeResult(...)) để kiểm tra cả nhánh thành công lẫn từ chối
 * mà không cần SDK thật, HTTP hay tài khoản sandbox.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Blast radius được giới hạn tại đúng StripeAdapter và bộ test của StripeAdapter. CheckoutClient
 * cùng mọi lớp nghiệp vụ dùng PaymentGateway không sửa một dòng nào vì hợp đồng PaymentGateway
 * không đổi khi StripeSdk thay đổi signature nội bộ.
 * SOLUTION-END
 */
