package phase03.d02_ocp;

/**
 * OCP — Bài 1: Switch theo loại thanh toán và ranh giới thay đổi
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 2 (Open/Closed Principle), câu 1–3.
 * Cần làm trước: d01_srp.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_PaymentSwitchTest} bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] OCP thực sự muốn giảm vấn đề gì?
 *   Bắt đầu   : đọc {@code LegacyPaymentSwitch.feeCents(String, long)} bên dưới (chỉ xử lý
 *               {@code "CARD"} và {@code "WALLET"}). Khi hệ thống cần thêm phương thức
 *               {@code "BANK_TRANSFER"} mà chưa sửa {@code LegacyPaymentSwitch}, việc gọi
 *               {@code feeCents("BANK_TRANSFER", 10_000)} có trả về phí hợp lệ không?
 *               Điền {@code Q1_LEGACY_SUPPORTS_BANK_TRANSFER} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_legacySwitchBankTransfer_prediction}.
 *   Hoàn thành khi: test q01 xanh + viết xong khối ANSWER Q1 nêu rõ OCP giảm rủi ro phải mở
 *               lại code đang chạy đúng để sửa mỗi khi thêm biến thể mới.
 * <p>
 * Q2 [CODE + TỰ TRẢ LỜI] Vì sao switch khổng lồ theo payment type có thể là dấu hiệu cần abstraction?
 *   Bắt đầu   : cài 3 implementation của {@code PaymentPolicy}: {@code CardPolicy},
 *               {@code WalletPolicy}, và {@code BankTransferPolicy}.
 *   Code      :
 *               - Cả 3 class đều ném {@code IllegalArgumentException} nếu {@code amountCents <= 0}.
 *               - {@code CardPolicy}: {@code code()} trả {@code "CARD"}; {@code feeCents} trả
 *                 {@code amountCents * 2 / 100} (2%, chia nguyên làm tròn xuống).
 *               - {@code WalletPolicy}: {@code code()} trả {@code "WALLET"}; {@code feeCents} trả
 *                 {@code amountCents / 100} (1%, chia nguyên làm tròn xuống).
 *               - {@code BankTransferPolicy}: {@code code()} trả {@code "BANK_TRANSFER"};
 *                 {@code feeCents} trả {@code Math.min(500L, amountCents * 5 / 1_000)}
 *                 (0.5% chia nguyên, trần tối đa 500 cents).
 *   Kiểm chứng: chạy {@code q02_cardPolicy}, {@code q02_walletPolicy}, {@code q02_bankTransferPolicy}.
 *   Hoàn thành khi: mọi test q02 xanh + viết xong khối ANSWER Q2 giải thích vì sao tách policy
 *               giúp thêm phương thức mới mà không mở lại hàm switch cũ.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Có phải mọi {@code if} đều vi phạm OCP?
 *   Bắt đầu   : đọc và cài {@code applyPositiveAmountGuard(PaymentPolicy, long)} có câu lệnh
 *               {@code if (policy == null || amountCents <= 0)} cố định ở đầu hàm. Điền hằng số
 *               {@code Q3_STABLE_GUARD_VIOLATES_OCP} (thay {@code null}).
 *   Code      : {@code applyPositiveAmountGuard} ném {@code IllegalArgumentException} nếu
 *               {@code policy == null} hoặc {@code amountCents <= 0}; ngược lại gọi và trả về
 *               {@code policy.feeCents(amountCents)}.
 *   Kiểm chứng: chạy {@code q03_stableGuard_prediction} và {@code q03_applyPositiveAmountGuard}.
 *   Hoàn thành khi: mọi test q03 xanh + viết xong khối ANSWER Q3 phân biệt invariant ổn định
 *               (không phải điểm mở rộng) với nhánh thay đổi theo biến thể nghiệp vụ.
 */
public class Ex01_PaymentSwitch {

    /**
     * Cho sẵn, không sửa: minh hoạ code đóng kín bằng switch. Mỗi loại thanh toán mới buộc phải
     * sửa trực tiếp method này và chạy lại regression cho cả các nhánh cũ.
     */
    static final class LegacyPaymentSwitch {

        long feeCents(String type, long amountCents) {
            if (amountCents <= 0) {
                throw new IllegalArgumentException("Số tiền phải > 0: " + amountCents);
            }
            return switch (type) {
                case "CARD" -> amountCents * 2 / 100;
                case "WALLET" -> amountCents * 1 / 100;
                default -> throw new IllegalArgumentException("Chưa hỗ trợ loại thanh toán: " + type);
            };
        }
    }

    /** Contract cho chính sách tính phí theo từng phương thức thanh toán. */
    public interface PaymentPolicy {

        String code();

        long feeCents(long amountCents);
    }

    // Q1 — Gọi LegacyPaymentSwitch.feeCents("BANK_TRANSFER", 10_000) có trả phí hợp lệ không?
    static final Boolean Q1_LEGACY_SUPPORTS_BANK_TRANSFER = false; // SOLUTION-VALUE

    // Q3 — Câu lệnh if kiểm tra đầu vào ổn định (amountCents <= 0) có vi phạm OCP không?
    static final Boolean Q3_STABLE_GUARD_VIOLATES_OCP = false; // SOLUTION-VALUE

    /** Thẻ: mã {@code "CARD"}, phí 2% ({@code amountCents * 2 / 100}). */
    public static final class CardPolicy implements PaymentPolicy {

        @Override
        public String code() {
            // SOLUTION-BEGIN throw Q2
            return "CARD";
            // SOLUTION-END
        }

        @Override
        public long feeCents(long amountCents) {
            // SOLUTION-BEGIN throw Q2
            if (amountCents <= 0) {
                throw new IllegalArgumentException("Số tiền phải > 0: " + amountCents);
            }
            return amountCents * 2 / 100;
            // SOLUTION-END
        }
    }

    /** Ví điện tử: mã {@code "WALLET"}, phí 1% ({@code amountCents / 100}). */
    public static final class WalletPolicy implements PaymentPolicy {

        @Override
        public String code() {
            // SOLUTION-BEGIN throw Q2
            return "WALLET";
            // SOLUTION-END
        }

        @Override
        public long feeCents(long amountCents) {
            // SOLUTION-BEGIN throw Q2
            if (amountCents <= 0) {
                throw new IllegalArgumentException("Số tiền phải > 0: " + amountCents);
            }
            return amountCents / 100;
            // SOLUTION-END
        }
    }

    /** Chuyển khoản: mã {@code "BANK_TRANSFER"}, phí 0.5% chia nguyên, trần tối đa 500 cents. */
    public static final class BankTransferPolicy implements PaymentPolicy {

        @Override
        public String code() {
            // SOLUTION-BEGIN throw Q2
            return "BANK_TRANSFER";
            // SOLUTION-END
        }

        @Override
        public long feeCents(long amountCents) {
            // SOLUTION-BEGIN throw Q2
            if (amountCents <= 0) {
                throw new IllegalArgumentException("Số tiền phải > 0: " + amountCents);
            }
            return Math.min(500L, amountCents * 5 / 1_000);
            // SOLUTION-END
        }
    }

    /**
     * Guard ổn định kiểm tra đầu vào trước khi uỷ quyền cho {@code PaymentPolicy}.
     *
     * @throws IllegalArgumentException nếu {@code policy == null} hoặc {@code amountCents <= 0}
     */
    static long applyPositiveAmountGuard(PaymentPolicy policy, long amountCents) {
        // SOLUTION-BEGIN throw Q3
        if (policy == null || amountCents <= 0) {
            throw new IllegalArgumentException("Policy không được null và amountCents phải > 0.");
        }
        return policy.feeCents(amountCents);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * OCP giảm rủi ro phải sửa lại code đang chạy ổn định mỗi khi thêm biến thể mới. Ở LegacyPaymentSwitch,
 * muốn thêm "BANK_TRANSFER" buộc phải sửa trực tiếp hàm feeCents đang xử lý CARD và WALLET, dễ làm
 * hỏng nhánh cũ và bắt buộc test lại toàn bộ hàm.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Switch lớn theo payment type là nơi mọi biến thể cùng dồn vào một method. Mỗi lần thêm phương thức
 * mới phải sửa lại đúng file đó. Khi tách thành PaymentPolicy (CardPolicy, WalletPolicy,
 * BankTransferPolicy), thêm biến thể mới chỉ cần viết thêm một class mới mà không sửa code cũ.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không. Câu lệnh if kiểm tra invariant ổn định (như amountCents <= 0 hay null guard) không phải
 * điểm biến thể theo loại nghiệp vụ. OCP chỉ nhắm vào các chỗ thực sự phát sinh biến thể mới,
 * không cấm dùng if/else cho logic cố định.
 * SOLUTION-END
 */
