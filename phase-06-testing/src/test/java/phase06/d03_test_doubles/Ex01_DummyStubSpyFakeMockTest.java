package phase06.d03_test_doubles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase06.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase06.d03_test_doubles.Ex01_DummyStubSpyFakeMock.InMemoryLedgerFake;
import phase06.d03_test_doubles.Ex01_DummyStubSpyFakeMock.InsufficientBalanceException;
import phase06.d03_test_doubles.Ex01_DummyStubSpyFakeMock.Notifier;
import phase06.d03_test_doubles.Ex01_DummyStubSpyFakeMock.RecordingAuditSpy;
import phase06.d03_test_doubles.Ex01_DummyStubSpyFakeMock.StrictDummyNotifier;
import phase06.d03_test_doubles.Ex01_DummyStubSpyFakeMock.TransferOutcome;
import phase06.d03_test_doubles.Ex01_DummyStubSpyFakeMock.TransferService;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_DummyStubSpyFakeMockTest {

    private static final String HINT_Q1 =
            "Trong 5 loại của Meszaros, Fake là bản cài đặt rút gọn hoạt động thật (ví dụ InMemory Map).";
    private static final String HINT_Q2 =
            "Kiểm tra trạng thái cuối cùng ít gãy hơn khi đổi cấu trúc gọi bên trong.";
    private static final String HINT_Q5 =
            "StrictDummyNotifier.send(...) ném UnsupportedOperationException ngay khi bị gọi.";

    @Test
    @DisplayName("Q1 dự đoán: Fake là Test Double có logic rút gọn trong bộ nhớ")
    void q01_testDoubleTaxonomyPrediction() {
        assertPrediction("Q1_STATEFUL_IN_MEMORY_DOUBLE", "Fake",
                Ex01_DummyStubSpyFakeMock.Q1_STATEFUL_IN_MEMORY_DOUBLE, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: State verification bền vững hơn Behavior verification khi refactor nội bộ")
    void q02_stateVsBehaviorVerificationPrediction() {
        String actual = Ex01_DummyStubSpyFakeMock.compareStateVsBehaviorFragility();
        assertPrediction("Q2_MORE_RESILIENT_VERIFICATION", actual,
                Ex01_DummyStubSpyFakeMock.Q2_MORE_RESILIENT_VERIFICATION, HINT_Q2);
    }

    @Test
    @DisplayName("Q3: InMemoryLedgerFake giữ invariant số dư và idempotency")
    void q03_inMemoryLedgerFakeEnforcesBalanceAndIdempotency() {
        InMemoryLedgerFake fake = new InMemoryLedgerFake();
        fake.seedBalance("alice", 1000L);
        fake.seedBalance("bob", 200L);

        assertTrue(fake.applyTransfer("tx-1", "alice", "bob", 400L));
        assertFalse(fake.applyTransfer("tx-1", "alice", "bob", 400L), "Duplicate transferId phải bị bỏ qua.");
        assertEquals(600L, fake.balanceOf("alice"));
        assertEquals(600L, fake.balanceOf("bob"));

        assertThrows(InsufficientBalanceException.class,
                () -> fake.applyTransfer("tx-2", "alice", "bob", 700L));
        assertEquals(600L, fake.balanceOf("alice"));
    }

    @Test
    @DisplayName("Q4: TransferService dùng Fake + Spy chặn thông báo trùng khi duplicate")
    void q04_transferServiceWithFakeAndSpyAvoidsDuplicateNotification() {
        InMemoryLedgerFake ledger = new InMemoryLedgerFake();
        ledger.seedBalance("alice", 1000L);
        RecordingAuditSpy auditSpy = new RecordingAuditSpy();
        List<String> sentNotifications = new ArrayList<>();
        Notifier notifierSpy = (recipient, message) -> sentNotifications.add(recipient + ":" + message);

        TransferService service = new TransferService(ledger, auditSpy, notifierSpy);

        assertEquals(TransferOutcome.APPLIED, service.transfer("tx-99", "alice", "bob", 300L));
        assertEquals(TransferOutcome.DUPLICATE, service.transfer("tx-99", "alice", "bob", 300L));

        assertEquals(700L, ledger.balanceOf("alice"));
        assertEquals(300L, ledger.balanceOf("bob"));
        assertEquals(List.of("TRANSFER:tx-99:300", "DUPLICATE:tx-99"), auditSpy.events());
        assertEquals(List.of("bob:Received 300"), sentNotifications);
    }

    @Test
    @DisplayName("Q5 dự đoán: StrictDummyNotifier ném UnsupportedOperationException nếu bị gọi nhầm")
    void q05_strictDummyThrowsOnUnexpectedCallPrediction() {
        boolean threw;
        try {
            new StrictDummyNotifier().send("bob", "hello");
            threw = false;
        } catch (UnsupportedOperationException expected) {
            threw = true;
        }
        assertPrediction("Q5_STRICT_DUMMY_THROWS_IF_CALLED", threw,
                Ex01_DummyStubSpyFakeMock.Q5_STRICT_DUMMY_THROWS_IF_CALLED, HINT_Q5);
    }
}
