package phase03.d16_template_method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d16_template_method.Ex02_OverridableSteps.ComposableImportPipeline;
import phase03.d16_template_method.Ex02_OverridableSteps.ForgottenSuperHookImporter;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_OverridableStepsTest {

    private static final String HINT_Q4 =
            "Subclass override beforeImport() mà không gọi super khiến trace chỉ có subclass:custom-prep.";
    private static final String HINT_Q5 =
            "Composition cho phép ghép và thay từng bước độc lập lúc runtime mà không tạo subclass mới.";

    @Test
    @DisplayName("Q4 dự đoán: hook bị override quên super làm vỡ bất biến lớp cha")
    void q04_prediction() {
        assertPrediction("Q4_FRAGILE_HOOK_BREAKS_BASE_INVARIANT", true,
                Ex02_OverridableSteps.Q4_FRAGILE_HOOK_BREAKS_BASE_INVARIANT, HINT_Q4);

        ForgottenSuperHookImporter broken = new ForgottenSuperHookImporter();
        assertEquals(List.of("item:a", "item:b"), broken.importData("a,b"));
        int initCount = (int) broken.trace.stream().filter("audit:init"::equals).count();
        assertPrediction("Q4_FORGOTTEN_SUPER_INIT_COUNT", initCount,
                Ex02_OverridableSteps.Q4_FORGOTTEN_SUPER_INIT_COUNT, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: Strategy composition hoán đổi bước lúc runtime")
    void q05_prediction() {
        assertPrediction("Q5_STRATEGY_SWAPPABLE_AT_RUNTIME", true,
                Ex02_OverridableSteps.Q5_STRATEGY_SWAPPABLE_AT_RUNTIME, HINT_Q5);
    }

    @Test
    @DisplayName("Q5: ComposableImportPipeline chạy và đổi bước formatter độc lập không cần subclass")
    void q05_composablePipelineSwapsStepsWithoutSubclassing() {
        ComposableImportPipeline csvPipeline = new ComposableImportPipeline(
                raw -> raw.isBlank() ? List.of() : List.of(raw.split(",", -1)),
                row -> {
                    String s = row.strip();
                    if (s.isEmpty()) {
                        throw new IllegalArgumentException("blank row");
                    }
                    return s;
                },
                clean -> "csv:" + clean);

        assertEquals(List.of("csv:a", "csv:b"), csvPipeline.run(" a , b "));

        ComposableImportPipeline upperPipeline = csvPipeline.withFormatter(clean -> "UPPER:" + clean.toUpperCase());
        assertEquals(List.of("UPPER:A", "UPPER:B"), upperPipeline.run(" a , b "));
        assertThrows(IllegalArgumentException.class, () -> upperPipeline.run(null));
        assertThrows(IllegalArgumentException.class, () -> upperPipeline.run("a, "));
    }
}
