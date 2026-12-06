package phase03.d01_srp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_CohesionAndCouplingTest {

    private static final String HINT_Q1 =
            "Money có 3 method (add, subtract, formatVnd) nhưng tất cả phục vụ chung một biểu diễn tiền tệ.";
    private static final String HINT_Q2 =
            "Đếm các nguồn yêu cầu độc lập trong CoupledOrderHelper: chính sách VIP, header SMTP, câu SQL.";
    private static final String HINT_Q3 =
            "BloatedReportService có 4 nhóm field/method tách rời: thuế, email SMTP, audit, SQL.";
    private static final String HINT_Q4 =
            "Lượt 1: (10_000 - 1_000) * 110 / 100 = 9_900. Lượt 2 chạy tiếp trên 9_900.";

    @Test
    @DisplayName("Q1 dự đoán: class 3 method gắn kết vẫn chỉ có 1 lý do thay đổi")
    void q01_moneyCohesion_prediction() {
        Ex01_CohesionAndCoupling.Money total =
                new Ex01_CohesionAndCoupling.Money(2_000).add(new Ex01_CohesionAndCoupling.Money(500));
        assertEquals("2500 VND", total.formatVnd());
        assertPrediction("Q1_MONEY_REASONS_TO_CHANGE", 1,
                Ex01_CohesionAndCoupling.Q1_MONEY_REASONS_TO_CHANGE, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: class ít method vẫn có thể trộn 3 lý do thay đổi")
    void q02_coupledHelperReasons_prediction() {
        Ex01_CohesionAndCoupling.CoupledOrderHelper helper =
                new Ex01_CohesionAndCoupling.CoupledOrderHelper();
        assertEquals("To: a@b.c\r\nX-Amount-Cents: 900",
                helper.applyVipAndBuildSmtpHeader("a@b.c", 1_000, true));
        assertPrediction("Q2_COUPLED_HELPER_REASON_COUNT", 3,
                Ex01_CohesionAndCoupling.Q2_COUPLED_HELPER_REASON_COUNT, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: BloatedReportService có 4 nhóm trách nhiệm rời rạc")
    void q03_bloatedSignal_prediction() {
        Ex01_CohesionAndCoupling.BloatedReportService bloated =
                new Ex01_CohesionAndCoupling.BloatedReportService();
        assertEquals("AUDIT:o-1", bloated.buildAuditLine("o-1"));
        assertPrediction("Q3_DISJOINT_RESPONSIBILITY_GROUPS", 4,
                Ex01_CohesionAndCoupling.Q3_DISJOINT_RESPONSIBILITY_GROUPS, HINT_Q3);
    }

    @Test
    @DisplayName("Q3 code: tách riêng extractCohesiveAuditLine và validate input")
    void q03_extractCohesiveAuditLine() {
        assertEquals("AUDIT:o-42",
                Ex01_CohesionAndCoupling.extractCohesiveAuditLine("o-42", "AUDIT"));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_CohesionAndCoupling.extractCohesiveAuditLine(" ", "AUDIT"));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_CohesionAndCoupling.extractCohesiveAuditLine("o-42", null));
    }

    @Test
    @DisplayName("Q4 dự đoán: tái dùng shared mutable box trong luồng tách vụn làm sai số")
    void q04_fragmentedSharedState_prediction() {
        long actual = new Ex01_CohesionAndCoupling.FragmentedDiscountFlow()
                .previewThenApplyReusingSharedBox(10_000);
        assertPrediction("Q4_REUSED_SHARED_BOX_FINAL_CENTS", actual,
                Ex01_CohesionAndCoupling.Q4_REUSED_SHARED_BOX_FINAL_CENTS, HINT_Q4);
    }
}
