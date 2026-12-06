package phase03.d18_singleton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d18_singleton.Ex02_ScopeVsPattern.InvoiceService;
import phase03.d18_singleton.Ex02_ScopeVsPattern.MiniDiContainer;
import phase03.d18_singleton.Ex02_ScopeVsPattern.StatefulSingletonPricer;
import phase03.d18_singleton.Ex02_ScopeVsPattern.StatelessSingletonPricer;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_ScopeVsPatternTest {

    private static final String HINT_Q5 =
            "Spring singleton có 1 instance trên mỗi DI container (ApplicationContext), không phải 1 cho toàn ClassLoader.";
    private static final String HINT_Q6 =
            "Caller B setDiscountCents(100) ghi đè field chung trước khi Caller A gọi applyDiscount(2000).";

    @Test
    @DisplayName("Q5 dự đoán: DI container singleton scope tạo 1 instance cho mỗi container")
    void q05_prediction() {
        assertPrediction("Q5_SPRING_SINGLETON_SAME_AS_GOF",
                Ex02_ScopeVsPattern.Verdict.SAME_IDEA_BUT_PER_CONTAINER_VS_PER_CLASSLOADER,
                Ex02_ScopeVsPattern.Q5_SPRING_SINGLETON_SAME_AS_GOF, HINT_Q5);

        MiniDiContainer container1 = new MiniDiContainer();
        MiniDiContainer container2 = new MiniDiContainer();
        InvoiceService s1a = container1.getInvoiceService();
        InvoiceService s1b = container1.getInvoiceService();
        InvoiceService s2 = container2.getInvoiceService();
        assertSame(s1a, s1b, "Cùng container phải trả về cùng instance.");
        assertNotSame(s1a, s2, "Hai container khác nhau có 2 instance độc lập.");
        int distinct = (s1a != s2) ? 2 : 1;
        assertPrediction("Q5_DISTINCT_INSTANCES_ACROSS_TWO_CONTAINERS", distinct,
                Ex02_ScopeVsPattern.Q5_DISTINCT_INSTANCES_ACROSS_TWO_CONTAINERS, HINT_Q5);
    }

    @Test
    @DisplayName("Q6 dự đoán: mutable field trên singleton bị caller xen kẽ ghi đè")
    void q06_prediction() {
        assertPrediction("Q6_MUTABLE_FIELD_IN_SINGLETON_BEAN", true,
                Ex02_ScopeVsPattern.Q6_MUTABLE_FIELD_IN_SINGLETON_BEAN, HINT_Q6);

        StatefulSingletonPricer broken = new StatefulSingletonPricer();
        broken.setDiscountCents(500);  // Caller A
        broken.setDiscountCents(100);  // Caller B xen vào
        long callerAResult = broken.applyDiscount(2_000);
        assertPrediction("Q6_CALLER_A_CORRUPTED_TOTAL_CENTS", callerAResult,
                Ex02_ScopeVsPattern.Q6_CALLER_A_CORRUPTED_TOTAL_CENTS, HINT_Q6);
    }

    @Test
    @DisplayName("Q6: StatelessSingletonPricer giữ state theo tham số, không rò giữa các caller")
    void q06_statelessPricerIsolatesCallers() {
        StatelessSingletonPricer pricer = new StatelessSingletonPricer();
        assertEquals(1_500L, pricer.finalPriceCents(2_000L, 500L));
        assertEquals(1_900L, pricer.finalPriceCents(2_000L, 100L));
        assertEquals(0L, pricer.finalPriceCents(300L, 500L));
        assertThrows(IllegalArgumentException.class, () -> pricer.finalPriceCents(-1L, 0L));
        assertThrows(IllegalArgumentException.class, () -> pricer.finalPriceCents(100L, -1L));
    }
}
