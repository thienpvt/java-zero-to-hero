package phase03.d11_factory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d11_factory.Ex02_WhenNewIsFine.Difference;
import phase03.d11_factory.Ex02_WhenNewIsFine.MoneyCoupon;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_WhenNewIsFineTest {

    private static final String HINT_Q2 =
            "Một lớp cụ thể như MoneyCoupon không có biến thể thì dùng new trực tiếp là đủ rõ.";
    private static final String HINT_Q3 =
            "Factory chọn lớp đa hình theo contract; Builder ráp nhiều tham số tùy chọn cho một lớp.";

    @Test
    @DisplayName("Q2 dự đoán: new trực tiếp hợp lý với value object không biến thể")
    void q02_prediction() {
        assertPrediction("Q2_NEW_IS_FINE", true, Ex02_WhenNewIsFine.Q2_NEW_IS_FINE, HINT_Q2);
    }

    @Test
    @DisplayName("Q2: MoneyCoupon tính đúng giảm giá theo chia nguyên cắt phần thập phân")
    void q02_moneyCouponAppliesPercentWithIntegerTruncation() {
        assertEquals(900L, new MoneyCoupon("SALE10", 10).apply(1_000L));
        assertEquals(900L, new MoneyCoupon("SALE10", 10).apply(999L));
        assertEquals(0L, new MoneyCoupon("FREE", 100).apply(1_234L));
        assertEquals(0L, new MoneyCoupon("SALE10", 10).apply(0L));
    }

    @Test
    @DisplayName("Q2: MoneyCoupon từ chối code trống, percentOff ngoài 1..100 và amount âm")
    void q02_moneyCouponRejectsInvalidInputs() {
        MoneyCoupon valid = new MoneyCoupon("SALE10", 10);
        assertEquals(90L, valid.apply(100L));

        assertThrows(IllegalArgumentException.class, () -> new MoneyCoupon(" ", 10));
        assertThrows(IllegalArgumentException.class, () -> new MoneyCoupon(null, 10));
        assertThrows(IllegalArgumentException.class, () -> new MoneyCoupon("ZERO", 0));
        assertThrows(IllegalArgumentException.class, () -> new MoneyCoupon("OVER", 101));
        assertThrows(IllegalArgumentException.class, () -> valid.apply(-1L));
    }

    @Test
    @DisplayName("Q3 dự đoán: Factory khác Builder thế nào")
    void q03_prediction() {
        assertPrediction("Q3_FACTORY_VS_BUILDER",
                Difference.FACTORY_CHOOSES_SUBTYPE_BUILDER_ASSEMBLES_MANY_PARAMS,
                Ex02_WhenNewIsFine.Q3_FACTORY_VS_BUILDER, HINT_Q3);
    }
}
