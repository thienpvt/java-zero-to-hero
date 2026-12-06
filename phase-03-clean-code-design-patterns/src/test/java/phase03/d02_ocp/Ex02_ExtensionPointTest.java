package phase03.d02_ocp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d02_ocp.Ex01_PaymentSwitch.BankTransferPolicy;
import phase03.d02_ocp.Ex01_PaymentSwitch.CardPolicy;
import phase03.d02_ocp.Ex01_PaymentSwitch.PaymentPolicy;
import phase03.d02_ocp.Ex01_PaymentSwitch.WalletPolicy;
import phase03.d02_ocp.Ex02_ExtensionPoint.PaymentFeeRouter;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_ExtensionPointTest {

    private static final String HINT_Q4 =
            "Đếm 4 type khai báo trong OverEngineeredSingleDiscount: DiscountRule, DiscountConfig, TenPercentDiscount, DiscountFactory.";
    private static final String HINT_Q5 =
            "Khi requirement còn đổi và chỉ có 2 nhánh, if trực tiếp rẻ và dễ sửa lại hơn là dựng Strategy/Factory đoán trước.";

    @Test
    @DisplayName("Q4: PaymentFeeRouter nhận policy mới (CRYPTO) mà không cần sửa PaymentFeeRouter")
    void q04_routerRoutesExistingAndNewPolicyWithoutEdit() {
        PaymentPolicy crypto = new PaymentPolicy() {
            @Override
            public String code() {
                return "CRYPTO";
            }

            @Override
            public long feeCents(long amountCents) {
                return amountCents * 3 / 100;
            }
        };

        PaymentFeeRouter router = new PaymentFeeRouter(
                List.of(new CardPolicy(), new WalletPolicy(), new BankTransferPolicy(), crypto));

        assertEquals(200L, router.feeCents("CARD", 10_000));
        assertEquals(100L, router.feeCents("WALLET", 10_000));
        assertEquals(50L, router.feeCents("BANK_TRANSFER", 10_000));
        assertEquals(300L, router.feeCents("CRYPTO", 10_000));

        assertThrows(IllegalArgumentException.class, () -> router.feeCents("UNKNOWN", 10_000));
        assertThrows(IllegalArgumentException.class, () -> router.feeCents("CARD", 0));
        assertThrows(IllegalArgumentException.class,
                () -> new PaymentFeeRouter(List.of(new CardPolicy(), new CardPolicy())));
    }

    @Test
    @DisplayName("Q4 dự đoán: số type tạo thừa trong OverEngineeredSingleDiscount")
    void q04_overEngineeringTypeCount_prediction() {
        assertPrediction("Q4_OVERENGINEERED_TYPES_FOR_SINGLE_RULE", 4,
                Ex02_ExtensionPoint.Q4_OVERENGINEERED_TYPES_FOR_SINGLE_RULE, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: if trực tiếp thắng abstraction sớm khi rule 2 nhánh chưa ổn định")
    void q05_unstableRequirement_prediction() {
        assertEquals(500L, Ex02_ExtensionPoint.unstableTwoBranchPromoDiscount(10_000, true));
        assertPrediction("Q5_DIRECT_IF_WINS_FOR_UNSTABLE_TWO_BRANCHES", true,
                Ex02_ExtensionPoint.Q5_DIRECT_IF_WINS_FOR_UNSTABLE_TWO_BRANCHES, HINT_Q5);
    }
}
