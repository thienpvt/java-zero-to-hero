package phase05.d01_di;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase05.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ConstructorInjectionTest {

    private static final String HINT_Q1_RELATION =
            "IoC là nguyên lý container giữ quyền tạo/vòng đời object; DI chỉ là một cách đưa dependency vào.";
    private static final String HINT_Q1_IDENTITY =
            "Spring container mặc định quản lý @Bean theo singleton scope nên hai lần getBean trả về cùng tham chiếu.";

    @Test
    @DisplayName("Q1 dự đoán: IoC vs DI và bean identity trong AnnotationConfigApplicationContext")
    void q01_prediction() {
        assertPrediction("Q1_IOC_PRINCIPLE_DI_IS_IMPLEMENTATION", true,
                Ex01_ConstructorInjection.Q1_IOC_PRINCIPLE_DI_IS_IMPLEMENTATION, HINT_Q1_RELATION);
        try (var context = new AnnotationConfigApplicationContext(
                Ex01_ConstructorInjection.ProvidedContainerConfig.class)) {
            var first = context.getBean(Ex01_ConstructorInjection.OrderRepository.class);
            var second = context.getBean(Ex01_ConstructorInjection.OrderRepository.class);
            assertPrediction("Q1_CONTAINER_SAME_BEAN_IDENTITY", first == second,
                    Ex01_ConstructorInjection.Q1_CONTAINER_SAME_BEAN_IDENTITY, HINT_Q1_IDENTITY);
        }
    }

    @Test
    @DisplayName("B01: service nhận fake repository qua constructor, không cần Spring")
    void b01_serviceUsesHandWrittenFakeWithoutSpring() {
        List<String> saved = new ArrayList<>();
        Ex01_ConstructorInjection.OrderRepository fake = (id, qty) -> saved.add(id + ":" + qty);
        var service = Ex01_ConstructorInjection.service(fake);

        service.place("  order-1  ", 3);

        assertEquals(List.of("order-1:3"), saved);
    }

    @Test
    @DisplayName("B01: constructor từ chối repository null và place kiểm tra orderId, quantity")
    void b01_serviceRequiresRepositoryAndValidatesInput() {
        List<String> saved = new ArrayList<>();
        var service = Ex01_ConstructorInjection.service((id, qty) -> saved.add(id + ":" + qty));
        service.place("control", 1);
        assertEquals(List.of("control:1"), saved);

        assertThrows(NullPointerException.class, () -> Ex01_ConstructorInjection.service(null));
        assertThrows(IllegalArgumentException.class, () -> service.place(null, 1));
        assertThrows(IllegalArgumentException.class, () -> service.place("   ", 1));
        assertThrows(IllegalArgumentException.class, () -> service.place("order-2", 0));
        assertThrows(IllegalArgumentException.class, () -> service.place("order-2", -1));
        assertThrows(IllegalArgumentException.class, () -> service.place("order-2", 1001));
        assertEquals(List.of("control:1"), saved);
    }

    @Test
    @DisplayName("Q4: wiring thủ công bằng @Configuration/@Bean không cần @ComponentScan")
    void q04_manualWiringWithoutComponentScan() {
        assertFalse(Ex01_ConstructorInjection.OrderWiringConfig.class.isAnnotationPresent(ComponentScan.class),
                "OrderWiringConfig không được dùng @ComponentScan");
        try (var context = new AnnotationConfigApplicationContext(
                Ex01_ConstructorInjection.OrderWiringConfig.class)) {
            var service = context.getBean(Ex01_ConstructorInjection.OrderService.class);
            @SuppressWarnings("unchecked")
            List<String> savedOrders = (List<String>) context.getBean("savedOrders");

            service.place("ORD-4", 5);

            assertEquals(List.of("ORD-4:5"), savedOrders);
        }
    }
}
