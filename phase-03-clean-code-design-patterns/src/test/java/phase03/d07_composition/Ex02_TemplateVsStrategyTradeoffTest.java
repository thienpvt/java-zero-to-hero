package phase03.d07_composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_TemplateVsStrategyTradeoffTest {

    private static final String HINT_Q5 =
            "Template Method cố định khung thuật toán trong lớp cha; Strategy cho phép hoán đổi từng bước lúc runtime.";

    @Test
    @DisplayName("Q5 dự đoán: trade-off giữa Template Method và Strategy")
    void q05_prediction() {
        assertPrediction("Q5_TEMPLATE_VS_STRATEGY",
                Ex02_TemplateVsStrategyTradeoff.Tradeoff.FIXED_SKELETON_VS_SWAPPABLE_STEPS,
                Ex02_TemplateVsStrategyTradeoff.Q5_TEMPLATE_VS_STRATEGY, HINT_Q5);
    }

    @Test
    @DisplayName("Q5: CsvTemplateImporter và StrategyImporter cho cùng kết quả chuẩn")
    void q05_sameResultBothWays() {
        String templateResult = new Ex02_TemplateVsStrategyTradeoff.CsvTemplateImporter().importData();
        String strategyResult = new Ex02_TemplateVsStrategyTradeoff.StrategyImporter(
                () -> "csv-row",
                raw -> "valid:" + raw,
                valid -> "saved:" + valid
        ).importData();

        assertEquals("saved:valid:csv-row", templateResult);
        assertEquals("saved:valid:csv-row", strategyResult);
    }

    @Test
    @DisplayName("Q5: StrategyImporter hoán đổi từng bước lúc runtime và từ chối dòng trống")
    void q05_strategySwapsStepsAndRejectsBlank() {
        Ex02_TemplateVsStrategyTradeoff.StrategyImporter jsonImporter =
                new Ex02_TemplateVsStrategyTradeoff.StrategyImporter(
                        () -> "json-doc",
                        raw -> "valid:" + raw,
                        valid -> "saved:" + valid);
        assertEquals("saved:valid:json-doc", jsonImporter.importData());

        Ex02_TemplateVsStrategyTradeoff.StrategyImporter blankReader =
                new Ex02_TemplateVsStrategyTradeoff.StrategyImporter(
                        () -> "   ",
                        raw -> "valid:" + raw,
                        valid -> "saved:" + valid);
        assertThrows(IllegalArgumentException.class, blankReader::importData);

        Ex02_TemplateVsStrategyTradeoff.CsvTemplateImporter csv =
                new Ex02_TemplateVsStrategyTradeoff.CsvTemplateImporter();
        assertThrows(IllegalArgumentException.class, () -> csv.validate(" "));
    }
}
