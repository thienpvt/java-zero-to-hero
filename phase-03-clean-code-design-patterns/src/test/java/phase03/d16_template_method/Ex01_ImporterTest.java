package phase03.d16_template_method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.lang.reflect.Modifier;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d16_template_method.Ex01_Importer.CsvImporter;
import phase03.d16_template_method.Ex01_Importer.DataImporter;
import phase03.d16_template_method.Ex01_Importer.JsonArrayImporter;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ImporterTest {

    private static final String HINT_Q1 =
            "Lớp cha giữ bộ khung thuật toán cố định; subclass chỉ cài từng bước biến đổi.";
    private static final String HINT_Q2 =
            "Template Method dựa trên kế thừa cố định luồng; Strategy dựa trên thành phần lắp ghép lúc chạy.";
    private static final String HINT_Q3 =
            "Từ khóa final trên template method ngăn lớp con phá thứ tự các bước.";

    @Test
    @DisplayName("Q1 dự đoán: Template Method giải quyết vấn đề gì")
    void q01_prediction() {
        assertPrediction("Q1_TEMPLATE_PROBLEM",
                Ex01_Importer.Problem.FIXED_ALGORITHM_WITH_VARIABLE_STEPS,
                Ex01_Importer.Q1_TEMPLATE_PROBLEM, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: Template Method khác Strategy thế nào")
    void q02_prediction() {
        assertPrediction("Q2_TEMPLATE_VS_STRATEGY",
                Ex01_Importer.Difference.INHERITANCE_FIXED_FLOW_VS_COMPOSITION_SWAPPABLE_STEPS,
                Ex01_Importer.Q2_TEMPLATE_VS_STRATEGY, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: inheritance và bất biến final của template method")
    void q03_prediction() throws NoSuchMethodException {
        assertPrediction("Q3_USES_INHERITANCE", true, Ex01_Importer.Q3_USES_INHERITANCE, HINT_Q3);
        boolean isFinal = Modifier.isFinal(DataImporter.class.getMethod("importData", String.class).getModifiers());
        assertPrediction("Q3_IMPORT_DATA_IS_FINAL", isFinal,
                Ex01_Importer.Q3_IMPORT_DATA_IS_FINAL, HINT_Q3);
    }

    @Test
    @DisplayName("Q3: CsvImporter và JsonArrayImporter chạy chung khung final và ghi đúng thứ tự bước")
    void q03_csvAndJsonShareFinalSkeletonAndTraceOrder() {
        CsvImporter csv = new CsvImporter();
        assertEquals(List.of("csv:a", "csv:b"), csv.importData(" a , b "));
        assertEquals(List.of("read", "validate", "validate", "formatRecord", "formatRecord"), csv.stepTrace());

        JsonArrayImporter json = new JsonArrayImporter();
        assertEquals(List.of("json:x", "json:y"), json.importData(" [ x , y ] "));
        assertEquals(List.of("read", "validate", "validate", "formatRecord", "formatRecord"), json.stepTrace());
    }

    @Test
    @DisplayName("Q3: đầu vào rỗng trả danh sách rỗng; phần tử rỗng hoặc sai cú pháp bị từ chối")
    void q03_blankInputAndInvalidRowsHandled() {
        CsvImporter csv = new CsvImporter();
        assertTrue(csv.importData("   ").isEmpty());
        assertEquals(List.of("read"), csv.stepTrace());
        assertThrows(IllegalArgumentException.class, () -> csv.importData("a, ,b"));
        assertThrows(IllegalArgumentException.class, () -> csv.importData(null));

        JsonArrayImporter json = new JsonArrayImporter();
        assertTrue(json.importData("[  ]").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> json.importData("not-an-array"));
        assertThrows(IllegalArgumentException.class, () -> json.importData("[a, ]"));
    }
}
