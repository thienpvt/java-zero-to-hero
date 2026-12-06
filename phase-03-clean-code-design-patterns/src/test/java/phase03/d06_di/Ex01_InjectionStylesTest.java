package phase03.d06_di;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_InjectionStylesTest {

    private static final String HINT_Q1 =
            "DI giải quyết việc object tự gọi new cho dependency của nó bên trong.";
    private static final String HINT_Q2 =
            "IoC là nguyên lý đảo quyền điều khiển; DI chỉ là một cách thực hiện IoC ở mức dependency.";
    private static final String HINT_Q3 =
            "Setter injection cho phép object tồn tại khi clock còn null nên gọi render sớm sẽ ném NPE.";
    private static final String HINT_Q4 =
            "Không có container hay reflection, field private của FieldInjectedService vẫn là null.";

    @Test
    @DisplayName("Q1 dự đoán: DI giải quyết vấn đề gì")
    void q01_prediction() {
        assertPrediction("Q1_DI_PROBLEM",
                Ex01_InjectionStyles.Problem.OBJECT_BUILDS_ITS_OWN_DEPENDENCIES,
                Ex01_InjectionStyles.Q1_DI_PROBLEM, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: IoC rộng hơn DI")
    void q02_prediction() {
        assertPrediction("Q2_IOC_BROADER_THAN_DI", true,
                Ex01_InjectionStyles.Q2_IOC_BROADER_THAN_DI, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: gọi SetterInjectedService trước khi setClock ném NPE")
    void q03_setterBeforeSet_prediction() {
        Ex01_InjectionStyles.SetterInjectedService setterService =
                new Ex01_InjectionStyles.SetterInjectedService();
        boolean threwNpe;
        try {
            setterService.render("bc");
            threwNpe = false;
        } catch (NullPointerException expected) {
            threwNpe = true;
        }
        assertPrediction("Q3_SETTER_BEFORE_SET_THROWS_NPE", true,
                Ex01_InjectionStyles.Q3_SETTER_BEFORE_SET_THROWS_NPE, HINT_Q3);
        assertEquals(true, threwNpe);
    }

    @Test
    @DisplayName("Q3: ConstructorInjectedService fail-fast khi clock null và render đúng định dạng")
    void q03_ctorFailsFastAndRenders() {
        Ex01_InjectionStyles.ConstructorInjectedService service =
                new Ex01_InjectionStyles.ConstructorInjectedService(
                        new Ex01_InjectionStyles.FixedClock("2026-09-30"));
        assertEquals("doanh thu@2026-09-30", service.render("doanh thu"));

        assertThrows(IllegalArgumentException.class,
                () -> new Ex01_InjectionStyles.ConstructorInjectedService(null));
        assertThrows(IllegalArgumentException.class, () -> service.render(" "));
    }

    @Test
    @DisplayName("Q3: withClock trả service mới dùng clock mới và giữ nguyên service cũ")
    void q03_withClockSwapsWithoutMutatingOriginal() {
        Ex01_InjectionStyles.ConstructorInjectedService original =
                new Ex01_InjectionStyles.ConstructorInjectedService(
                        new Ex01_InjectionStyles.FixedClock("t1"));
        Ex01_InjectionStyles.ConstructorInjectedService swapped =
                original.withClock(new Ex01_InjectionStyles.FixedClock("t2"));

        assertNotSame(original, swapped);
        assertEquals("x@t2", swapped.render("x"));
        assertEquals("x@t1", original.render("x"), "Service gốc phải giữ nguyên clock cũ.");
        assertThrows(IllegalArgumentException.class, () -> original.withClock(null));
    }

    @Test
    @DisplayName("Q4 dự đoán: FieldInjectedService ném NPE khi tạo bằng Java thuần")
    void q04_prediction() {
        Ex01_InjectionStyles.FieldInjectedService fieldService =
                new Ex01_InjectionStyles.FieldInjectedService();
        boolean threwNpe;
        try {
            fieldService.render("bc");
            threwNpe = false;
        } catch (NullPointerException expected) {
            threwNpe = true;
        }
        assertPrediction("Q4_FIELD_INJECTED_WITHOUT_CONTAINER_THROWS_NPE", true,
                Ex01_InjectionStyles.Q4_FIELD_INJECTED_WITHOUT_CONTAINER_THROWS_NPE, HINT_Q4);
        assertEquals(true, threwNpe);
    }
}
