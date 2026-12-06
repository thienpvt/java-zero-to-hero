package phase06.d03_test_doubles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Test Doubles (Dummy, Stub, Spy, Fake, Mock) — Bài 3: Tự viết Fake và Spy không cần framework
 *
 * <p>Nguồn: 06-testing.md, mục 3 (Test Doubles), câu 1–5.
 * Cần làm trước: d02_parameterized_bva.
 * Cách làm: điền dự đoán Q1, Q2, Q5; cài đặt {@code InMemoryLedgerFake}, {@code RecordingAuditSpy},
 * {@code TransferService} cho Q3–Q4 và hoàn thành ANSWER Q1–Q5; chạy {@code Ex01_DummyStubSpyFakeMockTest}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code InMemoryLedgerFake implements LedgerRepository}:
 *       <ul>
 *         <li>{@code seedBalance(String accountId, long balanceCents)}: khởi tạo số dư ({@code >= 0}, account non-blank).</li>
 *         <li>{@code balanceOf(String accountId)}: trả số dư hiện tại (hoặc {@code 0L} nếu chưa có).</li>
 *         <li>{@code applyTransfer(String transferId, String fromAccount, String toAccount, long amountCents)}:
 *             <ul>
 *               <li>Validate {@code transferId}, {@code fromAccount}, {@code toAccount} non-blank,
 *                   {@code !fromAccount.equals(toAccount)}, {@code amountCents > 0} (sai ném {@link IllegalArgumentException}).</li>
 *               <li>Nếu {@code transferId} đã xử lý trước đó -> giữ nguyên số dư, trả về {@code false} (duplicate / idempotent).</li>
 *               <li>Nếu số dư {@code fromAccount < amountCents} -> ném {@link InsufficientBalanceException}, không ghi nhận {@code transferId}.</li>
 *               <li>Hợp lệ -> trừ {@code fromAccount}, cộng {@code toAccount}, ghi nhận {@code transferId}, trả về {@code true}.</li>
 *             </ul>
 *         </li>
 *       </ul>
 *   </li>
 *   <li>{@code RecordingAuditSpy implements AuditTrail}: ghi lại từng event non-blank vào danh sách theo đúng thứ tự nhận và trả bản sao bất biến qua {@code events()}.</li>
 *   <li>{@code TransferService(LedgerRepository ledger, AuditTrail audit, Notifier notifier)}:
 *       <ul>
 *         <li>{@code transfer(String transferId, String fromAccount, String toAccount, long amountCents)} trả về {@link TransferOutcome}:
 *             nếu giao dịch mới được áp dụng ({@code applied == true}), ghi audit {@code "TRANSFER:" + transferId + ":" + amountCents}
 *             và gọi {@code notifier.send(toAccount, "Received " + amountCents)}; nếu duplicate ({@code applied == false}),
 *             KHÔNG gọi {@code notifier.send} và ghi audit {@code "DUPLICATE:" + transferId}.</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Phân biệt 5 loại Test Double ({@code Dummy}, {@code Stub}, {@code Spy}, {@code Fake}, {@code Mock});
 * loại nào có logic hoạt động rút gọn trong bộ nhớ?
 *   Bắt đầu   : điền tên đúng một loại Test Double bằng tiếng Anh viết hoa chữ đầu ({@code "Dummy"}, {@code "Stub"},
 *               {@code "Spy"}, {@code "Fake"} hoặc {@code "Mock"}) vào {@code Q1_STATEFUL_IN_MEMORY_DOUBLE}.
 *   Kiểm chứng: chạy {@code q01_testDoubleTaxonomyPrediction} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] State verification khác behavior verification ở điểm nào và loại nào ít gãy hơn khi refactor nội bộ?
 *   Bắt đầu   : xem mô phỏng {@code compareStateVsBehaviorFragility()}. Khi logic nội bộ thay đổi tên helper gọi
 *               nhưng trạng thái số dư cuối cùng vẫn không đổi, cách kiểm chứng nào bền vững hơn?
 *               Điền {@code "State verification"} hoặc {@code "Behavior verification"} vào {@code Q2_MORE_RESILIENT_VERIFICATION}.
 *   Kiểm chứng: chạy {@code q02_stateVsBehaviorVerificationPrediction} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE] Viết một Fake repository trong bộ nhớ giữ invariant số dư và idempotency như thế nào?
 *   Bắt đầu   : cài đặt các method của {@code InMemoryLedgerFake}.
 *   Kiểm chứng: chạy {@code q03_inMemoryLedgerFakeEnforcesBalanceAndIdempotency} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Dùng Spy kết hợp Fake để kiểm tra service chuyển khoản không gửi thông báo trùng khi nhận duplicate transferId.
 *   Bắt đầu   : cài đặt {@code RecordingAuditSpy} và {@code TransferService.transfer(...)}.
 *   Kiểm chứng: chạy {@code q04_transferServiceWithFakeAndSpyAvoidsDuplicateNotification} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Điều gì xảy ra khi truyền một strict Dummy vào luồng code lại vô tình gọi tới nó?
 *   Bắt đầu   : đọc {@code StrictDummyNotifier} bên dưới. Nếu luồng chuyển khoản mới có gọi {@code notifier.send(...)}
 *               nhưng caller truyền nhầm {@code StrictDummyNotifier}, hàm có ném exception ngay không?
 *               Điền {@code Q5_STRICT_DUMMY_THROWS_IF_CALLED}.
 *   Kiểm chứng: chạy {@code q05_strictDummyThrowsOnUnexpectedCallPrediction} và viết {@code ANSWER Q5}.
 */
public final class Ex01_DummyStubSpyFakeMock {

    private Ex01_DummyStubSpyFakeMock() {
    }

    // Q1 — Tên loại Test Double có cài đặt rút gọn nhưng chạy thật trong bộ nhớ.
    static final String Q1_STATEFUL_IN_MEMORY_DOUBLE = "Fake"; // SOLUTION-VALUE

    // Q2 — Loại kiểm chứng ít gãy hơn khi refactor cấu trúc gọi nội bộ nhưng kết quả giữ nguyên.
    static final String Q2_MORE_RESILIENT_VERIFICATION = "State verification"; // SOLUTION-VALUE

    // Q5 — StrictDummyNotifier có ném UnsupportedOperationException nếu bị code gọi tới không?
    static final Boolean Q5_STRICT_DUMMY_THROWS_IF_CALLED = true; // SOLUTION-VALUE

    public enum TransferOutcome {
        APPLIED,
        DUPLICATE
    }

    public static final class InsufficientBalanceException extends RuntimeException {
        public InsufficientBalanceException(String message) {
            super(message);
        }
    }

    public interface LedgerRepository {
        boolean applyTransfer(String transferId, String fromAccount, String toAccount, long amountCents);

        long balanceOf(String accountId);
    }

    public interface AuditTrail {
        void record(String event);
    }

    public interface Notifier {
        void send(String recipient, String message);
    }

    /** Strict Dummy: dùng khi tham số bắt buộc phải có nhưng luồng đang test không được phép gọi tới. */
    public static final class StrictDummyNotifier implements Notifier {
        @Override
        public void send(String recipient, String message) {
            throw new UnsupportedOperationException("Dummy Notifier must not be invoked in this test path");
        }
    }

    /** Stub ví dụ: trả số dư cố định bất chấp tham số. */
    public static final class FixedBalanceStub implements LedgerRepository {
        private final long fixedBalance;

        public FixedBalanceStub(long fixedBalance) {
            this.fixedBalance = fixedBalance;
        }

        @Override
        public boolean applyTransfer(String transferId, String fromAccount, String toAccount, long amountCents) {
            return true;
        }

        @Override
        public long balanceOf(String accountId) {
            return fixedBalance;
        }
    }

    static String compareStateVsBehaviorFragility() {
        // State verification kiểm tra số dư cuối cùng (400 & 600);
        // Behavior verification ép thứ tự/số lần gọi nội bộ nên gãy dù số dư không đổi.
        return "State verification";
    }

    public static final class InMemoryLedgerFake implements LedgerRepository {
        private final Map<String, Long> balances = new HashMap<>();
        private final Set<String> processedTransferIds = new HashSet<>();

        public void seedBalance(String accountId, long balanceCents) {
            // SOLUTION-BEGIN throw Q3
            if (accountId == null || accountId.isBlank() || balanceCents < 0) {
                throw new IllegalArgumentException("Invalid seed account or balance");
            }
            balances.put(accountId, balanceCents);
            // SOLUTION-END
        }

        @Override
        public long balanceOf(String accountId) {
            // SOLUTION-BEGIN throw Q3
            return balances.getOrDefault(accountId, 0L);
            // SOLUTION-END
        }

        @Override
        public boolean applyTransfer(String transferId, String fromAccount, String toAccount, long amountCents) {
            // SOLUTION-BEGIN throw Q3
            if (transferId == null || transferId.isBlank()
                    || fromAccount == null || fromAccount.isBlank()
                    || toAccount == null || toAccount.isBlank()
                    || fromAccount.equals(toAccount)
                    || amountCents <= 0) {
                throw new IllegalArgumentException("Invalid transfer parameters");
            }
            if (processedTransferIds.contains(transferId)) {
                return false;
            }
            long fromBalance = balances.getOrDefault(fromAccount, 0L);
            if (fromBalance < amountCents) {
                throw new InsufficientBalanceException("Insufficient balance on " + fromAccount);
            }
            balances.put(fromAccount, fromBalance - amountCents);
            balances.put(toAccount, balances.getOrDefault(toAccount, 0L) + amountCents);
            processedTransferIds.add(transferId);
            return true;
            // SOLUTION-END
        }
    }

    public static final class RecordingAuditSpy implements AuditTrail {
        private final List<String> recorded = new ArrayList<>();

        @Override
        public void record(String event) {
            // SOLUTION-BEGIN throw Q4
            if (event == null || event.isBlank()) {
                throw new IllegalArgumentException("event must not be blank");
            }
            recorded.add(event);
            // SOLUTION-END
        }

        public List<String> events() {
            // SOLUTION-BEGIN throw Q4
            return List.copyOf(recorded);
            // SOLUTION-END
        }
    }

    public static final class TransferService {
        private final LedgerRepository ledger;
        private final AuditTrail audit;
        private final Notifier notifier;

        public TransferService(LedgerRepository ledger, AuditTrail audit, Notifier notifier) {
            this.ledger = Objects.requireNonNull(ledger, "ledger");
            this.audit = Objects.requireNonNull(audit, "audit");
            this.notifier = Objects.requireNonNull(notifier, "notifier");
        }

        public TransferOutcome transfer(String transferId, String fromAccount, String toAccount, long amountCents) {
            // SOLUTION-BEGIN throw Q4
            boolean applied = ledger.applyTransfer(transferId, fromAccount, toAccount, amountCents);
            if (applied) {
                audit.record("TRANSFER:" + transferId + ":" + amountCents);
                notifier.send(toAccount, "Received " + amountCents);
                return TransferOutcome.APPLIED;
            }
            audit.record("DUPLICATE:" + transferId);
            return TransferOutcome.DUPLICATE;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Dummy chỉ lấp chỗ tham số và không được dùng; Stub trả dữ liệu cố định; Spy ghi nhận lịch sử cuộc gọi để assert sau;
 * Fake có logic hoạt động rút gọn trong bộ nhớ (như Map thay cho DB); Mock tự kiểm chứng tương tác kỳ vọng đã cấu hình trước.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * State verification kiểm tra kết quả và trạng thái cuối cùng sau thao tác (ví dụ balanceOf), nên không phụ thuộc cách gọi nội bộ.
 * Behavior verification kiểm tra chi tiết phương thức nào được gọi với thứ tự nào, dễ vỡ khi refactor nội bộ dù kết quả nghiệp vụ không đổi.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * InMemoryLedgerFake dùng Map lưu số dư và Set lưu các transferId đã xử lý để thực thi đầy đủ invariant không âm và idempotency ngay trong bộ nhớ, cho tốc độ test chỉ vài mili-giây mà không cần DB thật.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Fake xử lý chuyển khoản và idempotency thật, còn Spy ghi lại mọi sự kiện audit và thông báo đã phát. Nhờ đó test xác minh được cùng lúc số dư đúng và notifier không bị gọi lần thứ hai khi trùng transferId.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Strict Dummy ném UnsupportedOperationException ngay khi bị gọi nhầm, giúp phát hiện tức thì giả định sai rằng nhánh test hiện tại không chạm vào dependency đó.
 * SOLUTION-END
 */
