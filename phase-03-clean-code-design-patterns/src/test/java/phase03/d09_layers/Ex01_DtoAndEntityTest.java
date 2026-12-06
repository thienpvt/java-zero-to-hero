package phase03.d09_layers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_DtoAndEntityTest {

    private static final String HINT_Q1 =
            "Xem các field nhạy cảm trong OrderEntity không tồn tại ở OrderResponse.";
    private static final String HINT_Q2 =
            "DTO tách hợp đồng API ra khỏi mô hình lưu trữ để hai bên đổi độc lập.";
    private static final String HINT_Q3 =
            "Mapping thủ công minh bạch, kiểm soát tường minh và debug bằng breakpoint rất dễ.";

    private static final Ex01_DtoAndEntity.OrderEntity ENTITY =
            new Ex01_DtoAndEntity.OrderEntity("o-1", "cust-7", 4_000, 2_500, "secret-audit-token");

    @Test
    @DisplayName("Q1 dự đoán: những field nội bộ nào sẽ lộ nếu expose OrderEntity trực tiếp")
    void q01_prediction() {
        assertPrediction("Q1_LEAKED_INTERNAL_FIELDS",
                Set.of("internalCostCents", "auditToken"),
                Ex01_DtoAndEntity.Q1_LEAKED_INTERNAL_FIELDS, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: DTO giải quyết vấn đề gì")
    void q02_prediction() {
        assertPrediction("Q2_DTO_PURPOSE",
                Ex01_DtoAndEntity.Purpose.SEPARATE_API_CONTRACT_FROM_STORAGE_MODEL,
                Ex01_DtoAndEntity.Q2_DTO_PURPOSE, HINT_Q2);
    }

    @Test
    @DisplayName("Q2: OrderDtoMapper map đúng trường công khai và ẩn trường nội bộ")
    void q02_mapperHidesInternalFields() {
        Ex01_DtoAndEntity.OrderResponse response = Ex01_DtoAndEntity.OrderDtoMapper.toResponse(ENTITY);
        assertEquals(new Ex01_DtoAndEntity.OrderResponse("o-1", "cust-7", 4_000), response);

        List<String> componentNames = Arrays.stream(Ex01_DtoAndEntity.OrderResponse.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();
        assertEquals(List.of("id", "customerId", "subtotalCents"), componentNames);
        assertFalse(componentNames.contains("internalCostCents"));
        assertFalse(componentNames.contains("auditToken"));

        List<Ex01_DtoAndEntity.OrderResponse> list =
                Ex01_DtoAndEntity.OrderDtoMapper.toResponses(List.of(ENTITY));
        assertEquals(List.of(response), list);
    }

    @Test
    @DisplayName("Q2: OrderDtoMapper từ chối entity hoặc danh sách null")
    void q02_mapperRejectsNull() {
        assertEquals("o-1", Ex01_DtoAndEntity.OrderDtoMapper.toResponse(ENTITY).id());

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_DtoAndEntity.OrderDtoMapper.toResponse(null));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_DtoAndEntity.OrderDtoMapper.toResponses(null));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_DtoAndEntity.OrderDtoMapper.toResponses(Arrays.asList(ENTITY, null)));
    }

    @Test
    @DisplayName("Q3 dự đoán: thế mạnh của mapping thủ công")
    void q03_prediction() {
        assertPrediction("Q3_MANUAL_MAPPING_STRENGTH",
                Ex01_DtoAndEntity.MappingStrength.EXPLICIT_CONTROL_AND_DEBUGGABILITY,
                Ex01_DtoAndEntity.Q3_MANUAL_MAPPING_STRENGTH, HINT_Q3);
    }
}
