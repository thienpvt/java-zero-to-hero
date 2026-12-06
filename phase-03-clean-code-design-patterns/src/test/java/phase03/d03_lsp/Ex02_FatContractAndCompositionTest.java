package phase03.d03_lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d03_lsp.Ex02_FatContractAndComposition.AuditedPaymentProcessor;
import phase03.d03_lsp.Ex02_FatContractAndComposition.Rectangle;
import phase03.d03_lsp.Ex02_FatContractAndComposition.Rotatable;
import phase03.d03_lsp.Ex02_FatContractAndComposition.Shape;
import phase03.d03_lsp.Ex02_FatContractAndComposition.Square;
import phase03.d03_lsp.Ex02_FatContractAndComposition.StripeProcessor;
import phase03.d03_lsp.Ex02_FatContractAndComposition.WalletProcessor;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_FatContractAndCompositionTest {

    @Test
    @DisplayName("Q4: AuditedPaymentProcessor dùng composition bọc bất kỳ PaymentProcessor nào")
    void q04_auditedProcessorWrapsAnyDelegate() {
        AuditedPaymentProcessor auditedStripe = new AuditedPaymentProcessor(new StripeProcessor());
        assertEquals("stripe:o-1:5000", auditedStripe.charge("o-1", 5_000));

        AuditedPaymentProcessor auditedWallet = new AuditedPaymentProcessor(new WalletProcessor());
        assertEquals("wallet:o-2:1200", auditedWallet.charge("o-2", 1_200));

        assertEquals(List.of("CHARGE:o-1:5000->stripe:o-1:5000"), auditedStripe.auditLog());
        assertEquals(List.of("CHARGE:o-2:1200->wallet:o-2:1200"), auditedWallet.auditLog());

        assertThrows(IllegalArgumentException.class, () -> new AuditedPaymentProcessor(null));
        assertThrows(IllegalArgumentException.class, () -> auditedStripe.charge(" ", 100));
        assertThrows(IllegalArgumentException.class, () -> auditedStripe.charge("o-3", 0));
    }

    @Test
    @DisplayName("Q5: tách Rotatable khỏi Shape để Square không phải cài rotate90 giả")
    void q05_segregatedRotatableContract() {
        Rectangle rect = new Rectangle(3, 5);
        assertEquals(15L, rect.areaMm2());
        Rectangle rotated = rect.rotate90();
        assertEquals(5, rotated.widthMm());
        assertEquals(3, rotated.heightMm());
        assertEquals(15L, rotated.areaMm2());

        Shape square = new Square(4);
        assertEquals(16L, square.areaMm2());
        assertFalse(square instanceof Rotatable,
                "Square không được implements Rotatable.");

        assertThrows(IllegalArgumentException.class, () -> new Rectangle(0, 5));
        assertThrows(IllegalArgumentException.class, () -> new Square(-2));
    }
}
