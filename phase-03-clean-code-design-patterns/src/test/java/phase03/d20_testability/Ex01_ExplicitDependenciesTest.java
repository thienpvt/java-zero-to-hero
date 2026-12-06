package phase03.d20_testability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ExplicitDependenciesTest {

    private static final String HINT_Q1 =
            "Truyền dependency qua constructor giúp thay bằng Clock cố định và fake port trong test.";
    private static final String HINT_Q2 =
            "Static utility thuần không giữ trạng thái và không gọi I/O thì test trực tiếp rất dễ.";
    private static final String HINT_Q3 =
            "HardToTestCouponValidator gọi LocalDate.now() và RemoteBlacklist tĩnh nên không thay được trong unit test.";

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-09-30T10:00:00Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("Q1 dự đoán: vì sao constructor injection tăng testability")
    void q01_prediction() {
        assertPrediction("Q1_CTOR_INJECTION_TESTABILITY",
                Ex01_ExplicitDependencies.Reason.DEPENDENCIES_REPLACEABLE_AT_CREATION,
                Ex01_ExplicitDependencies.Q1_CTOR_INJECTION_TESTABILITY, HINT_Q1);
    }

    @Test
    @DisplayName("Q1: CouponService kiểm tra hạn dùng và blacklist tất định bằng Clock và Fake")
    void q01_couponServiceUsesInjectedClockAndBlacklist() {
        Ex01_ExplicitDependencies.CouponService service =
                new Ex01_ExplicitDependencies.CouponService(
                        FIXED_CLOCK, customerId -> "blocked-user".equals(customerId));

        Ex01_ExplicitDependencies.Coupon onExpiryDate =
                new Ex01_ExplicitDependencies.Coupon("SAVE20", 20, LocalDate.of(2026, 9, 30));
        assertEquals(8_000L, service.applyCoupon("alice", 10_000L, onExpiryDate));

        Ex01_ExplicitDependencies.Coupon expired =
                new Ex01_ExplicitDependencies.Coupon("OLD10", 10, LocalDate.of(2026, 9, 29));
        assertThrows(IllegalStateException.class,
                () -> service.applyCoupon("alice", 10_000L, expired));
        assertThrows(IllegalStateException.class,
                () -> service.applyCoupon("blocked-user", 10_000L, onExpiryDate));
        assertThrows(IllegalArgumentException.class,
                () -> service.applyCoupon(" ", 10_000L, onExpiryDate));
    }

    @Test
    @DisplayName("Q2 dự đoán: static utility thuần có luôn xấu")
    void q02_prediction() {
        assertPrediction("Q2_STATIC_ALWAYS_BAD", false,
                Ex01_ExplicitDependencies.Q2_STATIC_ALWAYS_BAD, HINT_Q2);
    }

    @Test
    @DisplayName("Q2: PriceMath.applyPercentDiscount là static thuần dễ test, không cần mock")
    void q02_pureStaticMathWorksAndValidates() {
        assertEquals(8_500L, Ex01_ExplicitDependencies.PriceMath.applyPercentDiscount(10_000L, 15));
        assertEquals(10_000L, Ex01_ExplicitDependencies.PriceMath.applyPercentDiscount(10_000L, 0));
        assertEquals(0L, Ex01_ExplicitDependencies.PriceMath.applyPercentDiscount(10_000L, 100));

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_ExplicitDependencies.PriceMath.applyPercentDiscount(-1L, 10));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_ExplicitDependencies.PriceMath.applyPercentDiscount(1_000L, 101));
    }

    @Test
    @DisplayName("Q3 dự đoán: gọi trực tiếp LocalDate.now() và external API làm test khó")
    void q03_prediction() {
        assertPrediction("Q3_DIRECT_EXTERNAL_CALL",
                Ex01_ExplicitDependencies.Why.HIDDEN_CLOCK_AND_EXTERNAL_NETWORK,
                Ex01_ExplicitDependencies.Q3_DIRECT_EXTERNAL_CALL, HINT_Q3);
    }
}
