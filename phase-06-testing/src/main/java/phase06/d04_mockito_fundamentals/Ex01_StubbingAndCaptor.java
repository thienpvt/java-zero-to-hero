package phase06.d04_mockito_fundamentals;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

/**
 * Mockito 5 Fundamentals — Bài 4: Stubbing, ArgumentCaptor, doThrow và STRICT_STUBS
 *
 * <p>Nguồn: 06-testing.md, mục 4 (Mockito 5 Fundamentals), câu 1–5.
 * Cần làm trước: d03_test_doubles.
 * Cách làm: điền dự đoán Q1, Q4, Q5; cài đặt {@code InvoiceDispatcher.dispatch} cho Q2–Q3
 * và hoàn thành ANSWER Q1–Q5; chạy {@code Ex01_StubbingAndCaptorTest}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code Money} là value record bất biến ({@code BigDecimal amount, String currency}) — không dùng Mockito để mock value record này.</li>
 *   <li>{@code Invoice(String id, String customerEmail, Money total, InvoiceStatus status)} là domain record.</li>
 *   <li>{@code InvoiceDispatcher.dispatch(String invoiceId)}:
 *       <ul>
 *         <li>Nếu {@code invoiceId == null || invoiceId.isBlank()} ném {@link IllegalArgumentException}.</li>
 *         <li>Tìm qua {@code repo.findById(invoiceId)}; không thấy ném {@link InvoiceNotFoundException}.</li>
 *         <li>Nếu {@code invoice.status() == InvoiceStatus.SENT}, trả về {@code false} và KHÔNG gọi {@code emailGateway.send} hay {@code repo.markSent}.</li>
 *         <li>Nếu {@code PENDING}, dựng {@code EmailMessage(invoice.customerEmail(), "Invoice " + invoice.id(), "Total: " + invoice.total().amount() + " " + invoice.total().currency())},
 *             gọi {@code emailGateway.send(msg)}.</li>
 *         <li>Nếu {@code emailGateway.send} ném {@link GatewayUnavailableException}, KHÔNG gọi {@code repo.markSent} và ném {@link DispatchFailedException} bọc nguyên nhân gốc.</li>
 *         <li>Nếu gửi thành công, gọi {@code repo.markSent(invoice.id())} và trả về {@code true}.</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Chế độ {@code STRICT_STUBS} mặc định của Mockito 5 phát hiện lỗi gì khi có stub không được gọi?
 *   Bắt đầu   : khi dùng {@code @ExtendWith(MockitoExtension.class)} và khai báo {@code when(...).thenReturn(...)}
 *               nhưng test không bao giờ gọi method đó, Mockito ném exception tên đơn giản là gì?
 *               Điền {@code Q1_UNUSED_STUB_EXCEPTION_SIMPLE_NAME}.
 *   Kiểm chứng: chạy {@code q01_strictStubbingCatchesUnusedStub} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [CODE + TỰ TRẢ LỜI] Khi nào nên dùng {@code ArgumentCaptor} thay cho {@code any()} trong {@code verify}?
 *   Bắt đầu   : cài đặt {@code InvoiceDispatcher.dispatch(String)} cho luồng thành công và đã gửi ({@code SENT}).
 *               Test sẽ dùng {@code ArgumentCaptor<EmailMessage>} kiểm tra chính xác {@code to}, {@code subject}, {@code body}.
 *   Kiểm chứng: chạy {@code q02_dispatchCapturesEmailMessageAndMarksSent} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE + TỰ TRẢ LỜI] Cách kiểm chứng nhánh lỗi không gây tác dụng phụ ngoài ý muốn bằng {@code doThrow} và {@code verify(..., never())} là gì?
 *   Bắt đầu   : hoàn thiện nhánh xử lý {@link GatewayUnavailableException} trong {@code InvoiceDispatcher.dispatch(String)}
 *               để không gọi {@code repo.markSent} khi gửi mail thất bại.
 *   Kiểm chứng: chạy {@code q03_gatewayFailureDoesNotMarkSent} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao {@code when(mock.voidMethod(...))} không biên dịch và cần dùng {@code doThrow}?
 *   Bắt đầu   : hàm {@code EmailGateway.send(EmailMessage)} trả về {@code void} nên không thể truyền làm đối số cho {@code Mockito.when(...)}.
 *               Vậy dùng {@code doThrow(...).when(emailGateway).send(...)} có phải là cách chuẩn trong Mockito không?
 *               Điền {@code Q4_DO_THROW_REQUIRED_FOR_VOID}.
 *   Kiểm chứng: chạy {@code q04_doThrowForVoidMethodPrediction} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao việc mock value object hoặc Java {@code record} là một anti-pattern?
 *   Bắt đầu   : xem record {@code Money} và {@code Invoice} bên dưới. Có nên dùng {@code Mockito.mock(Money.class)} thay vì
 *               {@code new Money(...)} trong unit test không? Điền {@code Q5_SHOULD_MOCK_VALUE_RECORD}.
 *   Kiểm chứng: chạy {@code q05_valueRecordShouldNotBeMockedPrediction} và viết {@code ANSWER Q5}.
 */
public final class Ex01_StubbingAndCaptor {

    private Ex01_StubbingAndCaptor() {
    }

    // Q1 — Tên simple class của exception Mockito 5 ném ra khi có stub khai báo nhưng không được gọi dưới STRICT_STUBS.
    static final String Q1_UNUSED_STUB_EXCEPTION_SIMPLE_NAME = null;

    // Q4 — Phương thức trả void bắt buộc dùng họ doThrow/doNothing().when(mock)... thay cho when(mock.voidMethod())?
    static final Boolean Q4_DO_THROW_REQUIRED_FOR_VOID = null;

    // Q5 — Có nên dùng Mockito.mock(...) để tạo value object / Java record như Money không?
    static final Boolean Q5_SHOULD_MOCK_VALUE_RECORD = null;

    public enum InvoiceStatus {
        PENDING,
        SENT
    }

    public record Money(BigDecimal amount, String currency) {
        public Money {
            Objects.requireNonNull(amount, "amount");
            Objects.requireNonNull(currency, "currency");
        }
    }

    public record Invoice(String id, String customerEmail, Money total, InvoiceStatus status) {
    }

    public record EmailMessage(String to, String subject, String body) {
    }

    public interface InvoiceRepository {
        Optional<Invoice> findById(String invoiceId);

        void markSent(String invoiceId);
    }

    public interface EmailGateway {
        void send(EmailMessage message);
    }

    public static final class InvoiceNotFoundException extends RuntimeException {
        public InvoiceNotFoundException(String invoiceId) {
            super("Invoice not found: " + invoiceId);
        }
    }

    public static final class GatewayUnavailableException extends RuntimeException {
        public GatewayUnavailableException(String message) {
            super(message);
        }
    }

    public static final class DispatchFailedException extends RuntimeException {
        public DispatchFailedException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static final class InvoiceDispatcher {
        private final InvoiceRepository repo;
        private final EmailGateway emailGateway;

        public InvoiceDispatcher(InvoiceRepository repo, EmailGateway emailGateway) {
            this.repo = Objects.requireNonNull(repo, "repo");
            this.emailGateway = Objects.requireNonNull(emailGateway, "emailGateway");
        }

        public boolean dispatch(String invoiceId) {
            throw new UnsupportedOperationException("TODO Q2");
        }
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
