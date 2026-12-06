package phase03.d10_strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d10_strategy.Ex01_DiscountPolicy.BulkCampaignDiscount;
import phase03.d10_strategy.Ex01_DiscountPolicy.DiscountPolicy;
import phase03.d10_strategy.Ex01_DiscountPolicy.NormalDiscount;
import phase03.d10_strategy.Ex01_DiscountPolicy.Order;
import phase03.d10_strategy.Ex01_DiscountPolicy.VipDiscount;
import phase03.d10_strategy.Ex02_StrategySelectionAndRegistry.AppliedDiscount;
import phase03.d10_strategy.Ex02_StrategySelectionAndRegistry.DiscountPolicyRegistry;
import phase03.d10_strategy.Ex02_StrategySelectionAndRegistry.PricingContext;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_StrategySelectionAndRegistryTest {

    private static final String HINT_Q5 =
            "Cả hai đều giảm 1_000L; tie-breaker giữ policy xuất hiện trước trong danh sách.";

    @Test
    @DisplayName("Q5 dự đoán: khi hòa mức giảm, policy đứng trước thắng")
    void q05_prediction() {
        PricingContext context = new PricingContext(List.of(
                new VipDiscount(), new BulkCampaignDiscount()));
        AppliedDiscount actual = context.bestPolicy(new Order(10_000, true, 3));
        assertPrediction("Q5_TIE_WINNER_CODE", actual.code(),
                Ex02_StrategySelectionAndRegistry.Q5_TIE_WINNER_CODE, HINT_Q5);
    }

    @Test
    @DisplayName("Q5: bestPolicy chọn mức giảm cao nhất và giữ phần tử trước khi hòa")
    void q05_bestPolicyPicksMaxAndBreaksTiesByOrder() {
        PricingContext vipFirst = new PricingContext(List.of(
                new NormalDiscount(), new VipDiscount(), new BulkCampaignDiscount()));
        assertEquals(new AppliedDiscount("vip", 2_000L),
                vipFirst.bestPolicy(new Order(20_000, true, 3)));
        assertEquals(new AppliedDiscount("campaign", 1_000L),
                vipFirst.bestPolicy(new Order(10_000, false, 3)));
        assertEquals(new AppliedDiscount("vip", 1_000L),
                vipFirst.bestPolicy(new Order(10_000, true, 3)));

        PricingContext campaignFirst = new PricingContext(List.of(
                new BulkCampaignDiscount(), new VipDiscount()));
        assertEquals(new AppliedDiscount("campaign", 1_000L),
                campaignFirst.bestPolicy(new Order(10_000, true, 3)));
    }

    @Test
    @DisplayName("Q5: danh sách policy rỗng hoặc order null ném ngoại lệ đúng contract")
    void q05_emptyContextThrows() {
        PricingContext nonEmpty = new PricingContext(List.of(new NormalDiscount()));
        assertEquals(new AppliedDiscount("normal", 0L),
                nonEmpty.bestPolicy(new Order(1_000, false, 1)));

        PricingContext empty = new PricingContext(List.of());
        assertThrows(NoSuchElementException.class,
                () -> empty.bestPolicy(new Order(1_000, false, 1)));
        assertThrows(NullPointerException.class, () -> nonEmpty.bestPolicy(null));
    }

    @Test
    @DisplayName("Q6: DiscountPolicyRegistry tra cứu theo code như Spring Map bean injection")
    void q06_registryLookupAndDiscountFor() {
        DiscountPolicy normal = new NormalDiscount();
        DiscountPolicy vip = new VipDiscount();
        DiscountPolicy campaign = new BulkCampaignDiscount();
        DiscountPolicyRegistry registry = new DiscountPolicyRegistry(List.of(normal, vip, campaign));

        assertSame(vip, registry.get("vip"));
        assertSame(campaign, registry.get("campaign"));
        assertEquals(1_500L, registry.discountFor("vip", new Order(15_000, true, 1)));
        assertEquals(1_000L, registry.discountFor("campaign", new Order(5_000, false, 3)));
        assertEquals(0L, registry.discountFor("normal", new Order(5_000, true, 3)));
    }

    @Test
    @DisplayName("Q6: từ chối code trùng, code không tồn tại và policy rỗng")
    void q06_registryRejectsDuplicateOrUnknownCode() {
        DiscountPolicyRegistry valid = new DiscountPolicyRegistry(List.of(new NormalDiscount()));
        assertEquals(0L, valid.discountFor("normal", new Order(1_000, false, 1)));

        assertThrows(IllegalArgumentException.class, () -> valid.get("unknown"));
        assertThrows(IllegalArgumentException.class, () -> valid.get(null));
        assertThrows(IllegalArgumentException.class,
                () -> new DiscountPolicyRegistry(List.of(new VipDiscount(), new VipDiscount())));
        assertThrows(IllegalArgumentException.class, () -> new DiscountPolicyRegistry(null));
    }
}
