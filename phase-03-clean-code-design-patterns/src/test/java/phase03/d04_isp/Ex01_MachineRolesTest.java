package phase03.d04_isp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d04_isp.Ex01_MachineRoles.AllInOneFat;
import phase03.d04_isp.Ex01_MachineRoles.BasicLaserPrinter;
import phase03.d04_isp.Ex01_MachineRoles.MultiFunctionMachine;
import phase03.d04_isp.Ex01_MachineRoles.SimplePrinter;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_MachineRolesTest {

    private static final String HINT_Q2 =
            "Mọi caller quản lý transaction đều cần cả begin, commit, rollback cùng lúc nên TransactionControl là cohesive.";
    private static final String HINT_Q3 =
            "BasicLaserPrinter cài FatMachine nhưng scan() ném UnsupportedOperationException.";
    private static final String HINT_Q4 =
            "Printer đã tách khỏi Fax nên đổi chữ ký Fax không ảnh hưởng client chỉ dùng Printer.";
    private static final String HINT_Q5 =
            "Xem chữ ký FragmentedTxCaller.execute: cần TxBeginner, TxCommitter, TxRollbacker (3 tham số interface).";

    @Test
    @DisplayName("Q1: SimplePrinter, MultiFunctionMachine và runPrintBatch dùng chung role Printer")
    void q01_segregatedRolesAndBatchPrint() {
        SimplePrinter simple = new SimplePrinter();
        MultiFunctionMachine mfp = new MultiFunctionMachine();

        assertEquals("print:hd-01", simple.print("hd-01"));
        assertEquals("scan:hd-01", mfp.scan("hd-01"));
        assertEquals("fax:hd-01", mfp.fax("hd-01"));
        assertEquals(List.of("print:hd-01", "print:hd-01"),
                Ex01_MachineRoles.runPrintBatch(List.of(simple, mfp), "hd-01"));

        assertThrows(IllegalArgumentException.class, () -> simple.print(" "));
        assertThrows(IllegalArgumentException.class, () -> mfp.scan(null));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_MachineRoles.runPrintBatch(List.of(simple), ""));
    }

    @Test
    @DisplayName("Q2 dự đoán: interface TransactionControl gắn kết 3 method không vi phạm ISP")
    void q02_cohesiveInterfaceNotViolation_prediction() {
        assertPrediction("Q2_TRANSACTION_CONTROL_VIOLATES_ISP", false,
                Ex01_MachineRoles.Q2_TRANSACTION_CONTROL_VIOLATES_ISP, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: runFatScanBatch ném UnsupportedOperationException khi gặp BasicLaserPrinter")
    void q03_fatScanBatchFailure_prediction() {
        boolean threw;
        try {
            Ex01_MachineRoles.runFatScanBatch(
                    List.of(new AllInOneFat(), new BasicLaserPrinter()), "inv-1");
            threw = false;
        } catch (UnsupportedOperationException ignored) {
            threw = true;
        }
        assertPrediction("Q3_FAT_SCAN_BATCH_THROWS_UNSUPPORTED", threw,
                Ex01_MachineRoles.Q3_FAT_SCAN_BATCH_THROWS_UNSUPPORTED, HINT_Q3);
    }

    @Test
    @DisplayName("Q4 dự đoán: đổi Fax ảnh hưởng 0 client chỉ phụ thuộc Printer")
    void q04_ispCohesionIsolation_prediction() {
        assertPrediction("Q4_PRINTER_CLIENTS_AFFECTED_WHEN_FAX_CHANGES", 0,
                Ex01_MachineRoles.Q4_PRINTER_CLIENTS_AFFECTED_WHEN_FAX_CHANGES, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: FragmentedTxCaller phải nhận 3 interface rời cho 1 transaction")
    void q05_fragmentationParamCount_prediction() {
        assertPrediction("Q5_FRAGMENTED_TX_PARAM_COUNT", 3,
                Ex01_MachineRoles.Q5_FRAGMENTED_TX_PARAM_COUNT, HINT_Q5);
    }
}
