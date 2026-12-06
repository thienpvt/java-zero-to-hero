package phase03.d09_layers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_DependencyDirectionTest {

    private static final String HINT_Q4 =
            "Controller phụ thuộc HTTP nên không dùng lại được cho job nền và khó unit test.";
    private static final String HINT_Q5 =
            "Chỉ thêm layer khi nó cô lập một trục thay đổi độc lập thật sự.";
    private static final String HINT_Q6 =
            "Nhiều layer kéo theo nhiều lớp trung gian chuyển tiếp và mapping dữ liệu qua lại.";

    private static final Set<String> FORBIDDEN = Set.of(
            "java.sql.",
            "phase03.d09_layers.Ex02_DependencyDirection$WebDto"
    );

    @Test
    @DisplayName("Q4 dự đoán: business logic có nên nằm ở controller")
    void q04_prediction() {
        assertPrediction("Q4_BUSINESS_IN_CONTROLLER", false,
                Ex02_DependencyDirection.Q4_BUSINESS_IN_CONTROLLER, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: mọi project có cần đủ 5 layer")
    void q05_prediction() {
        assertPrediction("Q5_ALWAYS_FIVE_LAYERS", false,
                Ex02_DependencyDirection.Q5_ALWAYS_FIVE_LAYERS, HINT_Q5);
    }

    @Test
    @DisplayName("Q6 dự đoán: nhược điểm của layered architecture")
    void q06_prediction() {
        assertPrediction("Q6_LAYER_DOWNFALL",
                Ex02_DependencyDirection.LayerDownfall.INDIRECTION_AND_MAPPING_OVERHEAD,
                Ex02_DependencyDirection.Q6_LAYER_DOWNFALL, HINT_Q6);
    }

    @Test
    @DisplayName("Q6: ArchitectureCheck phát hiện vi phạm ở BadDomainOrder và sạch ở CleanDomainOrder")
    void q06_reflectionDetectsOutwardViolations() {
        List<String> badViolations = Ex02_DependencyDirection.ArchitectureCheck.violatingDependencies(
                Ex02_DependencyDirection.BadDomainOrder.class, FORBIDDEN);
        assertEquals(List.of(
                "java.sql.Connection",
                "phase03.d09_layers.Ex02_DependencyDirection$WebDto"), badViolations);

        List<String> cleanViolations = Ex02_DependencyDirection.ArchitectureCheck.violatingDependencies(
                Ex02_DependencyDirection.CleanDomainOrder.class, FORBIDDEN);
        assertEquals(List.of(), cleanViolations);
    }

    @Test
    @DisplayName("Q6: ArchitectureCheck từ chối tham số null")
    void q06_rejectsNullArguments() {
        assertEquals(List.of(), Ex02_DependencyDirection.ArchitectureCheck.violatingDependencies(
                Ex02_DependencyDirection.CleanDomainOrder.class, FORBIDDEN));

        assertThrows(IllegalArgumentException.class,
                () -> Ex02_DependencyDirection.ArchitectureCheck.violatingDependencies(null, FORBIDDEN));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_DependencyDirection.ArchitectureCheck.violatingDependencies(
                        Ex02_DependencyDirection.CleanDomainOrder.class, null));
    }
}
