package phase06.d05_overmocking_refactoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static phase06.support.Predictions.assertPrediction;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase06.d05_overmocking_refactoring.Ex01_FragileMockVsStateTest.BrokenCheckoutWithSignBug;
import phase06.d05_overmocking_refactoring.Ex01_FragileMockVsStateTest.CheckoutOrchestrator;
import phase06.d05_overmocking_refactoring.Ex01_FragileMockVsStateTest.InMemoryReceiptStore;
import phase06.d05_overmocking_refactoring.Ex01_FragileMockVsStateTest.OvermockingDetector;
import phase06.d05_overmocking_refactoring.Ex01_FragileMockVsStateTest.PaymentGateway;
import phase06.d05_overmocking_refactoring.Ex01_FragileMockVsStateTest.PureDiscountCalculator;
import phase06.d05_overmocking_refactoring.Ex01_FragileMockVsStateTest.Receipt;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_FragileMockVsStateTestTest {

    private static final String HINT_Q1 =
            "Mock thay thế toàn bộ helper thật nên không thể bắt bug logic bên trong bản thân helper.";
    private static final String HINT_Q2 =
            "demonstrateTautologicalMockPass() trả true: test xanh giả dù BrokenCheckoutWithSignBug cộng nhầm dấu '+'.";

    @Test
    @DisplayName("Q1 dự đoán: over-mocked test không bắt được bug trong helper thật")
    void q01_overmockedTestMissesHelperBugPrediction() {
        assertPrediction("Q1_OVERMOCKED_TEST_CATCHES_REAL_HELPER_BUG", false,
                Ex01_FragileMockVsStateTest.Q1_OVERMOCKED_TEST_CATCHES_REAL_HELPER_BUG, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: mock-only test vẫn xanh dù service có bug cộng nhầm giảm giá")
    void q02_tautologicalMockPassesWithSignBugPrediction() {
        boolean actual = BrokenCheckoutWithSignBug.demonstrateTautologicalMockPass();
        assertPrediction("Q2_MOCK_ONLY_TEST_PASSES_DESPITE_SIGN_BUG", actual,
                Ex01_FragileMockVsStateTest.Q2_MOCK_ONLY_TEST_PASSES_DESPITE_SIGN_BUG, HINT_Q2);
    }

    @Test
    @DisplayName("Q3: Functional Core (PureDiscountCalculator) test trực tiếp không cần mock")
    void q03_pureDiscountCalculatorNeedsZeroMocks() {
        PureDiscountCalculator calculator = new PureDiscountCalculator();
        assertEquals(850L, calculator.computeTotalCents(1000L, 20, 50L));
        assertEquals(1050L, calculator.computeTotalCents(1000L, 0, 50L));
        assertEquals(50L, calculator.computeTotalCents(1000L, 100, 50L));

        assertThrows(IllegalArgumentException.class, () -> calculator.computeTotalCents(-1L, 10, 0L));
        assertThrows(IllegalArgumentException.class, () -> calculator.computeTotalCents(1000L, 101, 0L));
    }

    @Test
    @DisplayName("Q4: Imperative Shell dùng core thật + Fake store + mock boundary PaymentGateway")
    void q04_checkoutOrchestratorWithFakeStoreAndBoundaryStub() {
        PureDiscountCalculator core = new PureDiscountCalculator();
        InMemoryReceiptStore store = new InMemoryReceiptStore();
        PaymentGateway gateway = mock(PaymentGateway.class);

        when(gateway.charge("ORD-1", 850L)).thenReturn(true);
        when(gateway.charge("ORD-2", 900L)).thenReturn(false);

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(core, store, gateway);

        Optional<Receipt> ok = orchestrator.checkout("ORD-1", 1000L, 20, 50L);
        Optional<Receipt> declined = orchestrator.checkout("ORD-2", 1000L, 10, 0L);

        assertTrue(ok.isPresent());
        assertEquals(new Receipt("ORD-1", 850L), ok.get());
        assertTrue(declined.isEmpty());
        assertEquals(1, store.findAll().size());
        verify(gateway).charge("ORD-1", 850L);
        verify(gateway).charge("ORD-2", 900L);
    }

    @Test
    @DisplayName("Q5: OvermockingDetector gắn cờ các test profile lạm dụng mock/verify nội bộ")
    void q05_overmockingDetectorFlagsFragileProfiles() {
        assertFalse(OvermockingDetector.isSuspiciousTestProfile(1, 2, 1, 3));
        assertTrue(OvermockingDetector.isSuspiciousTestProfile(2, 3, 0, 0));
        assertTrue(OvermockingDetector.isSuspiciousTestProfile(2, 2, 4, 2));
        assertTrue(OvermockingDetector.isSuspiciousTestProfile(5, 10, 1, 2));
        assertThrows(IllegalArgumentException.class,
                () -> OvermockingDetector.isSuspiciousTestProfile(-1, 0, 0, 1));
    }
}
