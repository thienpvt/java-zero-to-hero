package phase03.d10_strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d10_strategy.Ex01_DiscountPolicy.BulkCampaignDiscount;
import phase03.d10_strategy.Ex01_DiscountPolicy.DiscountPolicy;
import phase03.d10_strategy.Ex01_DiscountPolicy.LegacyPricingSwitch;
import phase03.d10_strategy.Ex01_DiscountPolicy.NormalDiscount;
import phase03.d10_strategy.Ex01_DiscountPolicy.Order;
import phase03.d10_strategy.Ex01_DiscountPolicy.Problem;
import phase03.d10_strategy.Ex01_DiscountPolicy.VipDiscount;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_DiscountPolicyTest {

    private static final String HINT_Q1 =
            "Strategy tách thuật toán biến thiên khỏi caller qua một interface chung.";
    private static final String HINT_Q2 =
            "Xem lại điều kiện ngưỡng subtotalCents >= 20_000 trong LegacyPricingSwitch.";
    private static final String HINT_Q3 =
            "Hai nhánh ổn định và đơn giản như express/standard thì if ngắn gọn hơn interface.";
    private static final String HINT_Q4 =
            "Với Strategy, thêm policy mới là thêm class implement interface, không sửa caller.";

    @Test
    @DisplayName("Q1 dự đoán: Strategy giải quyết vấn đề gì")
    void q01_prediction() {
        assertPrediction("Q1_STRATEGY_PROBLEM",
                Problem.SEPARATE_INTERCHANGEABLE_ALGORITHMS_FROM_CALLER,
                Ex01_DiscountPolicy.Q1_STRATEGY_PROBLEM, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: đọc bug ngưỡng trong LegacyPricingSwitch")
    void q02_prediction() {
        long actual = LegacyPricingSwitch.discountCents("vip_or_campaign", new Order(10_000, false, 3));
        assertPrediction("Q2_LEGACY_BUGGY_DISCOUNT_FOR_NON_VIP_BULK", actual,
                Ex01_DiscountPolicy.Q2_LEGACY_BUGGY_DISCOUNT_FOR_NON_VIP_BULK, HINT_Q2);
    }

    @Test
    @DisplayName("Q2: Normal, Vip và BulkCampaign cho đúng code và mức giảm ở các biên")
    void q02_policiesGiveExpectedDiscounts() {
        DiscountPolicy normal = new NormalDiscount();
        DiscountPolicy vip = new VipDiscount();
        DiscountPolicy campaign = new BulkCampaignDiscount();

        assertEquals("normal", normal.code());
        assertEquals("vip", vip.code());
        assertEquals("campaign", campaign.code());

        Order vipAndBulk = new Order(10_000, true, 3);
        assertEquals(0L, normal.discountCents(vipAndBulk));
        assertEquals(1_000L, vip.discountCents(vipAndBulk));
        assertEquals(1_000L, campaign.discountCents(vipAndBulk));

        Order nonVipBulk = new Order(5_000, false, 3);
        assertEquals(0L, vip.discountCents(nonVipBulk));
        assertEquals(1_000L, campaign.discountCents(nonVipBulk));

        assertEquals(0L, campaign.discountCents(new Order(4_999, false, 3)));
        assertEquals(0L, campaign.discountCents(new Order(5_000, false, 2)));
    }

    @Test
    @DisplayName("Q2: truyền order null vào policy ném NullPointerException")
    void q02_policiesRejectNullOrder() {
        DiscountPolicy vip = new VipDiscount();
        assertEquals(1_000L, vip.discountCents(new Order(10_000, true, 1)));
        assertThrows(NullPointerException.class, () -> new NormalDiscount().discountCents(null));
        assertThrows(NullPointerException.class, () -> vip.discountCents(null));
        assertThrows(NullPointerException.class, () -> new BulkCampaignDiscount().discountCents(null));
    }

    @Test
    @DisplayName("Q3 dự đoán: hai nhánh ổn định đã cần Strategy chưa")
    void q03_prediction() {
        assertPrediction("Q3_TWO_STABLE_BRANCHES_NEED_STRATEGY", false,
                Ex01_DiscountPolicy.Q3_TWO_STABLE_BRANCHES_NEED_STRATEGY, HINT_Q3);
    }

    @Test
    @DisplayName("Q4 dự đoán: thêm policy mới có phải sửa caller không")
    void q04_prediction() {
        assertPrediction("Q4_ADDING_NEW_POLICY_MODIFIES_CALLER", false,
                Ex01_DiscountPolicy.Q4_ADDING_NEW_POLICY_MODIFIES_CALLER, HINT_Q4);
    }
}
