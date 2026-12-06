package phase03.d20_testability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_StaticAndMockSymptomTest {

    private static final String HINT_Q4 =
            "Nhiều collaborator phải mock là dấu hiệu class gộp nhiều trách nhiệm cần tách nhỏ.";
    private static final String HINT_Q5 =
            "Unit test khó viết phản ánh coupling cao và trạng thái/phụ thuộc ẩn trong thiết kế.";
    private static final String HINT_Q6 =
            "OverMockedTestDemo chỉ kiểm tra số lượt gọi nên vẫn trả true dù BuggyCheckout quên trừ giảm giá.";

    @Test
    @DisplayName("Q4 dự đoán: mock quá nhiều dependency báo hiệu gì")
    void q04_prediction() {
        assertPrediction("Q4_TOO_MANY_MOCKS",
                Ex02_StaticAndMockSymptom.Signal.CLASS_HAS_TOO_MANY_RESPONSIBILITIES,
                Ex02_StaticAndMockSymptom.Q4_TOO_MANY_MOCKS, HINT_Q4);
    }

    @Test
    @DisplayName("Q4: PricingEngine thuần không cần mock và OrderFinalizer chỉ lưu khi thu tiền xong")
    void q04_pricingEngineAndOrderFinalizer() {
        Ex02_StaticAndMockSymptom.PricingEngine pricing =
                new Ex02_StaticAndMockSymptom.PricingEngine();
        long netTotal = pricing.computeNetTotal(
                List.of(
                        new Ex02_StaticAndMockSymptom.OrderLine("book", 1_000, 2),
                        new Ex02_StaticAndMockSymptom.OrderLine("pen", 500, 2)),
                10);
        assertEquals(2_700L, netTotal);

        List<String> saved = new ArrayList<>();
        Ex02_StaticAndMockSymptom.OrderFinalizer finalizer =
                new Ex02_StaticAndMockSymptom.OrderFinalizer(
                        (orderId, total, txId) -> saved.add(orderId + ":" + total + ":" + txId),
                        (orderId, amount) -> "tx-" + orderId);
        assertEquals("tx-o-1", finalizer.finalizeOrder("o-1", netTotal));
        assertEquals(List.of("o-1:2700:tx-o-1"), saved);
    }

    @Test
    @DisplayName("Q4: PricingEngine từ chối đầu vào lỗi và OrderFinalizer không lưu nếu charge lỗi")
    void q04_validationAndPaymentFailureSkipsSave() {
        Ex02_StaticAndMockSymptom.PricingEngine pricing =
                new Ex02_StaticAndMockSymptom.PricingEngine();
        assertEquals(900L, pricing.computeNetTotal(
                List.of(new Ex02_StaticAndMockSymptom.OrderLine("item", 1_000, 1)), 10));

        assertThrows(IllegalArgumentException.class,
                () -> pricing.computeNetTotal(List.of(), 10));
        assertThrows(IllegalArgumentException.class,
                () -> pricing.computeNetTotal(
                        List.of(new Ex02_StaticAndMockSymptom.OrderLine("item", 1_000, 1)), 120));

        List<String> saved = new ArrayList<>();
        Ex02_StaticAndMockSymptom.OrderFinalizer failingFinalizer =
                new Ex02_StaticAndMockSymptom.OrderFinalizer(
                        (orderId, total, txId) -> saved.add(orderId),
                        (orderId, amount) -> {
                            throw new IllegalStateException("payment declined");
                        });
        assertThrows(IllegalStateException.class,
                () -> failingFinalizer.finalizeOrder("o-2", 900L));
        assertEquals(List.of(), saved, "Khi payment thất bại thì OrderStore không được lưu.");
        assertThrows(IllegalArgumentException.class,
                () -> failingFinalizer.finalizeOrder("o-2", 0L));
    }

    @Test
    @DisplayName("Q5 dự đoán: unit test khó viết phản ánh vấn đề thiết kế nào")
    void q05_prediction() {
        assertPrediction("Q5_HARD_TO_TEST_SIGNAL",
                Ex02_StaticAndMockSymptom.DesignSignal.HIGH_COUPLING_AND_HIDDEN_STATE,
                Ex02_StaticAndMockSymptom.Q5_HARD_TO_TEST_SIGNAL, HINT_Q5);
    }

    @Test
    @DisplayName("Q6 dự đoán: test over-mocked vẫn xanh dù BuggyCheckout tính sai kết quả")
    void q06_prediction() {
        boolean overMockedPassed =
                Ex02_StaticAndMockSymptom.OverMockedTestDemo.overMockedInteractionTestPasses();
        boolean fakeCaughtBug =
                !Ex02_StaticAndMockSymptom.OverMockedTestDemo.observableFakeTestPasses();

        assertPrediction("Q6_OVERMOCKED_PASSES_DESPITE_BUG", overMockedPassed,
                Ex02_StaticAndMockSymptom.Q6_OVERMOCKED_PASSES_DESPITE_BUG, HINT_Q6);
        assertFalse(Ex02_StaticAndMockSymptom.OverMockedTestDemo.observableFakeTestPasses(),
                "Test dùng fake kiểm tra tổng tiền thực sự lưu phải phát hiện ra bug.");
        assertEquals(true, fakeCaughtBug);
    }
}
