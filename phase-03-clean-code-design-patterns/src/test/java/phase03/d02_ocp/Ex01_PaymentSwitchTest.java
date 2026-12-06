package phase03.d02_ocp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d02_ocp.Ex01_PaymentSwitch.BankTransferPolicy;
import phase03.d02_ocp.Ex01_PaymentSwitch.CardPolicy;
import phase03.d02_ocp.Ex01_PaymentSwitch.LegacyPaymentSwitch;
import phase03.d02_ocp.Ex01_PaymentSwitch.PaymentPolicy;
import phase03.d02_ocp.Ex01_PaymentSwitch.WalletPolicy;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_PaymentSwitchTest {

    private static final String HINT_Q1 =
            "LegacyPaymentSwitch chỉ có case CARD và WALLET; mọi chuỗi khác rơi vào default và ném IllegalArgumentException.";
    private static final String HINT_Q3 =
            "if (amountCents <= 0) là invariant đầu vào cố định, không phải điểm biến thể cần mở rộng.";

    @Test
    @DisplayName("Q1 dự đoán: LegacyPaymentSwitch chưa hỗ trợ BANK_TRANSFER nếu không sửa code cũ")
    void q01_legacySwitchBankTransfer_prediction() {
        LegacyPaymentSwitch legacy = new LegacyPaymentSwitch();
        assertEquals(200L, legacy.feeCents("CARD", 10_000));
        boolean supported;
        try {
            legacy.feeCents("BANK_TRANSFER", 10_000);
            supported = true;
        } catch (IllegalArgumentException ignored) {
            supported = false;
        }
        assertPrediction("Q1_LEGACY_SUPPORTS_BANK_TRANSFER", supported,
                Ex01_PaymentSwitch.Q1_LEGACY_SUPPORTS_BANK_TRANSFER, HINT_Q1);
    }

    @Test
    @DisplayName("Q2: CardPolicy trả mã CARD và tính phí 2%")
    void q02_cardPolicy() {
        PaymentPolicy card = new CardPolicy();
        assertEquals("CARD", card.code());
        assertEquals(200L, card.feeCents(10_000));
        assertThrows(IllegalArgumentException.class, () -> card.feeCents(0));
    }

    @Test
    @DisplayName("Q2: WalletPolicy trả mã WALLET và tính phí 1%")
    void q02_walletPolicy() {
        PaymentPolicy wallet = new WalletPolicy();
        assertEquals("WALLET", wallet.code());
        assertEquals(100L, wallet.feeCents(10_000));
        assertThrows(IllegalArgumentException.class, () -> wallet.feeCents(-10));
    }

    @Test
    @DisplayName("Q2: BankTransferPolicy trả mã BANK_TRANSFER, 0.5% và trần 500 cents")
    void q02_bankTransferPolicy() {
        PaymentPolicy bank = new BankTransferPolicy();
        assertEquals("BANK_TRANSFER", bank.code());
        assertEquals(50L, bank.feeCents(10_000));
        assertEquals(500L, bank.feeCents(500_000), "Phí chuyển khoản phải bị chặn trần tối đa 500 cents.");
        assertThrows(IllegalArgumentException.class, () -> bank.feeCents(0));
    }

    @Test
    @DisplayName("Q3 dự đoán: guard if kiểm tra đầu vào cố định không vi phạm OCP")
    void q03_stableGuard_prediction() {
        assertPrediction("Q3_STABLE_GUARD_VIOLATES_OCP", false,
                Ex01_PaymentSwitch.Q3_STABLE_GUARD_VIOLATES_OCP, HINT_Q3);
    }

    @Test
    @DisplayName("Q3 code: applyPositiveAmountGuard chặn input âm/0 trước khi gọi policy")
    void q03_applyPositiveAmountGuard() {
        PaymentPolicy card = new CardPolicy();
        assertEquals(200L, Ex01_PaymentSwitch.applyPositiveAmountGuard(card, 10_000));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_PaymentSwitch.applyPositiveAmountGuard(card, 0));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_PaymentSwitch.applyPositiveAmountGuard(null, 10_000));
    }
}
