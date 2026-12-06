package phase03.d06_di;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_GraphAndManualWiringTest {

    private static final String HINT_Q5 =
            "Nhiều dependency là tín hiệu class gộp nhiều nhóm trách nhiệm, không phải lý do giấu bằng container.";
    private static final String HINT_Q6 =
            "Container chỉ tự động hóa việc nối graph; DI bằng tay trong Java thuần vẫn là DI đầy đủ.";

    @Test
    @DisplayName("Q5 dự đoán: constructor có 12 dependencies là dấu hiệu gì")
    void q05_prediction() {
        assertPrediction("Q5_TWELVE_DEPS_SIGNAL",
                Ex02_GraphAndManualWiring.Signal.MANY_RESPONSIBILITIES,
                Ex02_GraphAndManualWiring.Q5_TWELVE_DEPS_SIGNAL, HINT_Q5);
    }

    @Test
    @DisplayName("Q6 dự đoán: DI container có bắt buộc để áp dụng DI")
    void q06_prediction() {
        assertPrediction("Q6_CONTAINER_REQUIRED", false,
                Ex02_GraphAndManualWiring.Q6_CONTAINER_REQUIRED, HINT_Q6);
    }

    @Test
    @DisplayName("Q7: AppWiring.assemble nối đồ thị 3 tầng dùng chung AuditStore")
    void q07_manualWiringAssemblesThreeStageGraph() {
        Ex02_GraphAndManualWiring.ReportFacade facade =
                Ex02_GraphAndManualWiring.AppWiring.assemble(
                        new Ex01_InjectionStyles.FixedClock("2026-09-30"));

        String report = facade.publish("q3");
        assertEquals("q3@2026-09-30", report);
        assertEquals(List.of("generated:q3@2026-09-30", "published:q3"), facade.auditLog(),
                "ReportGenerator và ReportFacade phải dùng chung cùng một AuditStore.");
    }

    @Test
    @DisplayName("Q7: AppWiring.assemble từ chối clock null")
    void q07_manualWiringRejectsNullClock() {
        Ex02_GraphAndManualWiring.ReportFacade valid =
                Ex02_GraphAndManualWiring.AppWiring.assemble(
                        new Ex01_InjectionStyles.FixedClock("t1"));
        assertEquals("a@t1", valid.publish("a"));

        assertThrows(IllegalArgumentException.class,
                () -> Ex02_GraphAndManualWiring.AppWiring.assemble(null));
    }
}
