package phase06.d04_mockito_fundamentals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static phase06.support.Predictions.assertPrediction;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.mockito.MockitoSession;
import org.mockito.exceptions.misusing.UnnecessaryStubbingException;
import org.mockito.quality.Strictness;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.DispatchFailedException;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.EmailGateway;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.EmailMessage;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.GatewayUnavailableException;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.Invoice;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.InvoiceDispatcher;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.InvoiceRepository;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.InvoiceStatus;
import phase06.d04_mockito_fundamentals.Ex01_StubbingAndCaptor.Money;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_StubbingAndCaptorTest {

    private static final String HINT_Q1 =
            "Mockito STRICT_STUBS ném UnnecessaryStubbingException khi finishMocking() thấy stub không được gọi.";
    private static final String HINT_Q4 =
            "when(voidMethod()) không biên dịch được nên phải dùng doThrow(...).when(mock).voidMethod(...).";
    private static final String HINT_Q5 =
            "Record bất biến như Money nên khởi tạo thật (new Money(...)), không bao giờ mock.";

    @Test
    @DisplayName("Q1 dự đoán: STRICT_STUBS ném UnnecessaryStubbingException cho stub không dùng")
    void q01_strictStubbingCatchesUnusedStub() {
        MockitoSession session = Mockito.mockitoSession()
                .strictness(Strictness.STRICT_STUBS)
                .startMocking();
        boolean finished = false;
        String actualSimpleName = "";
        try {
            InvoiceRepository probeRepo = mock(InvoiceRepository.class);
            when(probeRepo.findById("UNUSED-ID")).thenReturn(Optional.empty());
            finished = true;
            session.finishMocking();
        } catch (UnnecessaryStubbingException ex) {
            actualSimpleName = ex.getClass().getSimpleName();
        } finally {
            if (!finished) {
                session.finishMocking();
            }
        }
        assertPrediction("Q1_UNUSED_STUB_EXCEPTION_SIMPLE_NAME", actualSimpleName,
                Ex01_StubbingAndCaptor.Q1_UNUSED_STUB_EXCEPTION_SIMPLE_NAME, HINT_Q1);
    }

    @Test
    @DisplayName("Q2: ArgumentCaptor kiểm tra chi tiết EmailMessage và bỏ qua hóa đơn đã SENT")
    void q02_dispatchCapturesEmailMessageAndMarksSent() {
        InvoiceRepository repo = mock(InvoiceRepository.class);
        EmailGateway emailGateway = mock(EmailGateway.class);
        InvoiceDispatcher dispatcher = new InvoiceDispatcher(repo, emailGateway);

        Invoice pending = new Invoice("INV-100", "khach@example.com",
                new Money(new BigDecimal("45.00"), "USD"), InvoiceStatus.PENDING);
        Invoice alreadySent = new Invoice("INV-101", "khach@example.com",
                new Money(new BigDecimal("10.00"), "USD"), InvoiceStatus.SENT);

        when(repo.findById("INV-100")).thenReturn(Optional.of(pending));
        when(repo.findById("INV-101")).thenReturn(Optional.of(alreadySent));

        assertTrue(dispatcher.dispatch("INV-100"));
        assertFalse(dispatcher.dispatch("INV-101"));

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailGateway).send(captor.capture());
        EmailMessage captured = captor.getValue();
        assertEquals("khach@example.com", captured.to());
        assertEquals("Invoice INV-100", captured.subject());
        assertEquals("Total: 45.00 USD", captured.body());

        verify(repo).markSent("INV-100");
        verify(repo, never()).markSent("INV-101");
    }

    @Test
    @DisplayName("Q3: khi EmailGateway.send ném lỗi qua doThrow, markSent không được gọi")
    void q03_gatewayFailureDoesNotMarkSent() {
        InvoiceRepository repo = mock(InvoiceRepository.class);
        EmailGateway emailGateway = mock(EmailGateway.class);
        InvoiceDispatcher dispatcher = new InvoiceDispatcher(repo, emailGateway);

        Invoice ok = new Invoice("INV-OK", "ok@example.com",
                new Money(new BigDecimal("12.00"), "USD"), InvoiceStatus.PENDING);
        Invoice failing = new Invoice("INV-FAIL", "fail@example.com",
                new Money(new BigDecimal("99.00"), "USD"), InvoiceStatus.PENDING);

        when(repo.findById("INV-OK")).thenReturn(Optional.of(ok));
        when(repo.findById("INV-FAIL")).thenReturn(Optional.of(failing));

        // Positive control trước khi assertThrows.
        assertTrue(dispatcher.dispatch("INV-OK"));

        doThrow(new GatewayUnavailableException("SMTP down"))
                .when(emailGateway)
                .send(new EmailMessage("fail@example.com", "Invoice INV-FAIL", "Total: 99.00 USD"));

        DispatchFailedException ex = assertThrows(DispatchFailedException.class,
                () -> dispatcher.dispatch("INV-FAIL"));
        assertThat(ex.getCause()).isInstanceOf(GatewayUnavailableException.class);
        verify(repo, never()).markSent("INV-FAIL");
    }

    @Test
    @DisplayName("Q4 dự đoán: hàm void phải dùng doThrow().when(mock).method(...) thay vì when(...)")
    void q04_doThrowForVoidMethodPrediction() {
        assertPrediction("Q4_DO_THROW_REQUIRED_FOR_VOID", true,
                Ex01_StubbingAndCaptor.Q4_DO_THROW_REQUIRED_FOR_VOID, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: không mock value record như Money")
    void q05_valueRecordShouldNotBeMockedPrediction() {
        Money m1 = new Money(new BigDecimal("25.00"), "USD");
        Money m2 = new Money(new BigDecimal("25.00"), "USD");
        assertEquals(m1, m2);
        assertPrediction("Q5_SHOULD_MOCK_VALUE_RECORD", false,
                Ex01_StubbingAndCaptor.Q5_SHOULD_MOCK_VALUE_RECORD, HINT_Q5);
    }
}
