package phase05.d02_beans_lifecycle;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase05.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ScopeAndStateTest {

    private static final String HINT_Q1_SINGLETON =
            "Bean mặc định (singleton) trả về cùng một instance cho mọi lần getBean trong cùng context.";
    private static final String HINT_Q1_PROTOTYPE =
            "Bean @Scope(\"prototype\") tạo instance mới mỗi lần container cung cấp bean.";
    private static final String HINT_Q2 =
            "BrokenStatefulCartService dùng chung field currentUser; lệnh ghi của Bob ghi đè dữ liệu của Alice.";
    private static final String HINT_Q3_SINGLETON =
            "Container quản lý trọn vòng đời singleton nên sẽ gọi destroy() khi context.close() chạy.";
    private static final String HINT_Q3_PROTOTYPE =
            "Spring trao prototype bean cho caller xong thì không giữ tham chiếu để gọi destroy() lúc đóng context.";

    @Test
    @DisplayName("Q1 dự đoán: bean identity của singleton vs prototype trong AnnotationConfigApplicationContext")
    void q01_singletonAndPrototypeIdentity() {
        try (var context = new AnnotationConfigApplicationContext(
                Ex01_ScopeAndState.ScopeExamples.class)) {
            var s1 = context.getBean(Ex01_ScopeAndState.SingletonExample.class);
            var s2 = context.getBean(Ex01_ScopeAndState.SingletonExample.class);
            var p1 = context.getBean(Ex01_ScopeAndState.PrototypeExample.class);
            var p2 = context.getBean(Ex01_ScopeAndState.PrototypeExample.class);

            assertPrediction("Q1_SINGLETON_SAME_REFERENCE", s1 == s2,
                    Ex01_ScopeAndState.Q1_SINGLETON_SAME_REFERENCE, HINT_Q1_SINGLETON);
            assertPrediction("Q1_PROTOTYPE_SAME_REFERENCE", p1 == p2,
                    Ex01_ScopeAndState.Q1_PROTOTYPE_SAME_REFERENCE, HINT_Q1_PROTOTYPE);
        }
    }

    @Test
    @DisplayName("Q2 dự đoán: field mutable trên singleton gây rò dữ liệu giữa Alice và Bob")
    void q02_sharedSingletonMutableFieldLeaksBetweenUsers() {
        var brokenShared = new Ex01_ScopeAndState.BrokenStatefulCartService();
        brokenShared.startRequest("alice");
        brokenShared.startRequest("bob");

        String observedByAlice = brokenShared.currentOwner();
        assertPrediction("Q2_LEAKED_USER_FOR_ALICE", observedByAlice,
                Ex01_ScopeAndState.Q2_LEAKED_USER_FOR_ALICE, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: context.close() hủy singleton (1 lần) nhưng không hủy prototype (0 lần)")
    void q03_prototypeDestroyNotCalledOnContextClose() {
        Ex01_ScopeAndState.LifecycleProbe probe;
        try (var context = new AnnotationConfigApplicationContext(
                Ex01_ScopeAndState.ScopeExamples.class)) {
            context.getBean(Ex01_ScopeAndState.SingletonExample.class);
            context.getBean(Ex01_ScopeAndState.PrototypeExample.class);
            context.getBean(Ex01_ScopeAndState.PrototypeExample.class);
            probe = context.getBean(Ex01_ScopeAndState.LifecycleProbe.class);
        }

        assertPrediction("Q3_SINGLETON_DESTROY_CALLED_ON_CLOSE", probe.singletonDestroyCount() == 1,
                Ex01_ScopeAndState.Q3_SINGLETON_DESTROY_CALLED_ON_CLOSE, HINT_Q3_SINGLETON);
        assertPrediction("Q3_PROTOTYPE_DESTROY_CALLED_ON_CLOSE", probe.prototypeDestroyCount() > 0,
                Ex01_ScopeAndState.Q3_PROTOTYPE_DESTROY_CALLED_ON_CLOSE, HINT_Q3_PROTOTYPE);
        assertEquals(1, probe.singletonDestroyCount());
        assertEquals(0, probe.prototypeDestroyCount());
    }

    @Test
    @DisplayName("B02: OrderPricingGreetingService stateless nhận principal và tham số qua method")
    void b02_orderPricingGreetingServiceIsStatelessAndValidatesInput() {
        var service = new Ex01_ScopeAndState.OrderPricingGreetingService();

        assertEquals("alice:items=3,total=12.50",
                service.formatSummary("  alice ", 3, new BigDecimal("4.166")));
        assertEquals("bob:items=1,total=0.00",
                service.formatSummary("bob", 1, BigDecimal.ZERO));
        assertEquals("alice:items=2,total=10.00",
                service.formatSummary("alice", 2, new BigDecimal("5")));

        assertThrows(IllegalArgumentException.class,
                () -> service.formatSummary(null, 1, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> service.formatSummary(" ", 1, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> service.formatSummary("alice", 0, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> service.formatSummary("alice", 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.formatSummary("alice", 1, new BigDecimal("-0.01")));
    }

    @Test
    @DisplayName("B02: statelessService truyền identity theo từng lời gọi và từ chối user rỗng")
    void b02_requestIdentityIsPassedToOperation() {
        var service = Ex01_ScopeAndState.statelessService();

        assertEquals("hello:alice", service.greet(" alice "));
        assertEquals("hello:bob", service.greet("bob"));
        assertEquals("hello:alice", service.greet("alice"));

        assertThrows(IllegalArgumentException.class, () -> service.greet(null));
        assertThrows(IllegalArgumentException.class, () -> service.greet("  "));
    }
}
