package phase03.d17_proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d17_proxy.Ex02_SelfInvocation.DefaultOrderWorkflow;
import phase03.d17_proxy.Ex02_SelfInvocation.LazyOrderSummaryProxy;
import phase03.d17_proxy.Ex02_SelfInvocation.OrderSummaryView;
import phase03.d17_proxy.Ex02_SelfInvocation.TransactionBoundaryProxy;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_SelfInvocationTest {

    private static final String HINT_Q3 =
            "proxy.outerCheckout mở 1 tx cho outerCheckout; this.innerSave() gọi thẳng trên target nên không mở thêm tx nào.";
    private static final String HINT_Q4 =
            "Lazy proxy giữ sẵn orderId và chỉ gọi expensiveLoader một lần khi fullReport() được yêu cầu.";

    @Test
    @DisplayName("Q3 dự đoán: lý do và số log tx khi self-invocation bỏ qua proxy")
    void q03_prediction() {
        assertPrediction("Q3_SELF_INVOCATION",
                Ex02_SelfInvocation.Reason.CALL_GOES_DIRECTLY_ON_THE_TARGET_OBJECT,
                Ex02_SelfInvocation.Q3_SELF_INVOCATION, HINT_Q3);
        assertPrediction("Q3_DIRECT_INNER_TX_LOG_SIZE", 2,
                Ex02_SelfInvocation.Q3_DIRECT_INNER_TX_LOG_SIZE, HINT_Q3);
        assertPrediction("Q3_OUTER_SELF_INVOCATION_TX_LOG_SIZE", 2,
                Ex02_SelfInvocation.Q3_OUTER_SELF_INVOCATION_TX_LOG_SIZE, HINT_Q3);
    }

    @Test
    @DisplayName("Q3: proxy.innerSave mở tx; proxy.outerCheckout gọi this.innerSave nên innerSave không có tx mới")
    void q03_selfInvocationBypassesTransactionProxy() {
        DefaultOrderWorkflow directTarget = new DefaultOrderWorkflow();
        TransactionBoundaryProxy directProxy = new TransactionBoundaryProxy(directTarget);
        assertEquals("saved:o1", directProxy.innerSave("o1"));
        assertEquals(List.of("tx:begin:innerSave", "tx:commit:innerSave"), directProxy.txLog);

        DefaultOrderWorkflow outerTarget = new DefaultOrderWorkflow();
        TransactionBoundaryProxy outerProxy = new TransactionBoundaryProxy(outerTarget);
        assertEquals("outer->saved:o1", outerProxy.outerCheckout("o1"));
        assertEquals(List.of("outer:o1", "inner:o1"), outerTarget.executed);
        assertEquals(List.of("tx:begin:outerCheckout", "tx:commit:outerCheckout"), outerProxy.txLog,
                "this.innerSave() gọi thẳng trên target nên không đi qua TransactionBoundaryProxy.");
    }

    @Test
    @DisplayName("Q4 dự đoán: cơ chế lazy-loading proxy")
    void q04_prediction() {
        assertPrediction("Q4_LAZY_PROXY",
                Ex02_SelfInvocation.Idea.PROXY_HOLDS_MINIMAL_DATA_AND_LOADS_ON_CALL,
                Ex02_SelfInvocation.Q4_LAZY_PROXY, HINT_Q4);
    }

    @Test
    @DisplayName("Q4: đọc orderId không trigger loader; gọi fullReport 3 lần chỉ nạp đúng 1 lần")
    void q04_lazyProxyLoadsAtMostOnceOnFirstFullReport() {
        AtomicInteger loadCount = new AtomicInteger();
        OrderSummaryView view = new LazyOrderSummaryProxy("o-99", () -> {
            loadCount.incrementAndGet();
            return "report:o-99:items=3";
        });

        assertEquals("o-99", view.orderId());
        assertEquals(0, loadCount.get(), "Truy cập orderId không được kích hoạt expensiveLoader.");

        assertEquals("report:o-99:items=3", view.fullReport());
        assertEquals("report:o-99:items=3", view.fullReport());
        assertEquals("report:o-99:items=3", view.fullReport());
        assertEquals(1, loadCount.get(), "fullReport() chỉ được gọi expensiveLoader đúng 1 lần rồi cache.");
    }
}
