package phase03.d08_concerns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_PolicyPlacementTest {

    private static final String HINT_Q2 =
            "Business rule độc lập với giao thức và lưu trữ nên thuộc về domain.";
    private static final String HINT_Q4 =
            "Entity phụ thuộc HTTP request sẽ không thể khởi tạo sạch sẽ ngoài web server.";
    private static final String HINT_Q6 =
            "Các tầng chỉ chuyển tiếp 1-1 mà không thêm giá trị là dấu hiệu phân layer quá mức.";

    @Test
    @DisplayName("Q2 dự đoán: validation business rule nên nằm ở đâu")
    void q02_prediction() {
        assertPrediction("Q2_VALIDATION_LOCATION", Ex02_PolicyPlacement.Location.DOMAIN,
                Ex02_PolicyPlacement.Q2_VALIDATION_LOCATION, HINT_Q2);
    }

    @Test
    @DisplayName("Q2: OrderDomainPolicy tính tiền hợp lệ và kiểm tra đủ bất biến domain")
    void q02_validateOrderEnforcesInvariants() {
        List<Ex02_PolicyPlacement.LineItem> items = List.of(
                new Ex02_PolicyPlacement.LineItem("sku-1", 2, 500),
                new Ex02_PolicyPlacement.LineItem("sku-2", 1, 300));
        assertEquals(1_100L, Ex02_PolicyPlacement.OrderDomainPolicy.validateOrder(items, 200));
        assertEquals(0L, Ex02_PolicyPlacement.OrderDomainPolicy.validateOrder(items, 1_300));

        assertThrows(IllegalArgumentException.class,
                () -> Ex02_PolicyPlacement.OrderDomainPolicy.validateOrder(List.of(), 0));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_PolicyPlacement.OrderDomainPolicy.validateOrder(
                        List.of(new Ex02_PolicyPlacement.LineItem("sku-1", 0, 500)), 0));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_PolicyPlacement.OrderDomainPolicy.validateOrder(
                        List.of(new Ex02_PolicyPlacement.LineItem("sku-1", 1, -1)), 0));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_PolicyPlacement.OrderDomainPolicy.validateOrder(items, -1));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_PolicyPlacement.OrderDomainPolicy.validateOrder(items, 1_301));
    }

    @Test
    @DisplayName("Q4 dự đoán: entity không nên phụ thuộc HTTP request")
    void q04_prediction() {
        assertPrediction("Q4_ENTITY_DEPENDS_ON_REQUEST", false,
                Ex02_PolicyPlacement.Q4_ENTITY_DEPENDS_ON_REQUEST, HINT_Q4);
    }

    @Test
    @DisplayName("Q6 dự đoán: có thể phân layer quá mức")
    void q06_prediction() {
        assertPrediction("Q6_OVER_LAYERING_POSSIBLE", true,
                Ex02_PolicyPlacement.Q6_OVER_LAYERING_POSSIBLE, HINT_Q6);
    }
}
