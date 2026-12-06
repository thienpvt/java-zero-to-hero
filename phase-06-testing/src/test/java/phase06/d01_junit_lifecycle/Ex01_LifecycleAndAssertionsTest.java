package phase06.d01_junit_lifecycle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase06.support.Predictions.assertPrediction;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase06.d01_junit_lifecycle.Ex01_LifecycleAndAssertions.InvalidAmountException;
import phase06.d01_junit_lifecycle.Ex01_LifecycleAndAssertions.OrderLine;
import phase06.d01_junit_lifecycle.Ex01_LifecycleAndAssertions.OrderValidationException;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_LifecycleAndAssertionsTest {

    private static final String HINT_Q1 =
            "Dưới PER_METHOD, mỗi ca test nhận một instance mới nên counter luôn bắt đầu lại từ 0 và tăng lên 1.";
    private static final String HINT_Q2 =
            "JUnit 5 vẫn chạy @AfterEach ngay cả khi @BeforeEach ném lỗi để bảo đảm cleanup tài nguyên.";
    private static final String HINT_Q5 =
            "BigDecimal.equals so sánh cả scale (10.0 có scale 1 khác 10.00 có scale 2).";

    private int instanceCounter = 0;

    @BeforeEach
    void setUp() {
        instanceCounter++;
    }

    @Test
    @DisplayName("Q1 dự đoán: PER_METHOD tạo instance mới cho mỗi ca test nên counter ở test thứ hai vẫn bằng 1")
    void q01_perMethodLifecycleCreatesFreshInstance() {
        assertEquals(1, instanceCounter, "JUnit 5 PER_METHOD luôn khởi tạo instance mới cho từng ca test.");
        int actual = Ex01_LifecycleAndAssertions.simulateSecondTestCounterUnderPerMethod();
        assertPrediction("Q1_SECOND_TEST_COUNTER", actual,
                Ex01_LifecycleAndAssertions.Q1_SECOND_TEST_COUNTER, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: @AfterEach vẫn chạy khi @BeforeEach ném lỗi")
    void q02_afterEachRunsWhenBeforeEachFails() {
        assertEquals(1, instanceCounter, "Mỗi ca test có instanceCounter độc lập = 1.");
        List<String> events = Ex01_LifecycleAndAssertions.simulateLifecycleWhenBeforeEachFails();
        boolean actual = events.equals(List.of("BeforeAll", "BeforeEach", "AfterEach", "AfterAll"));
        assertPrediction("Q2_AFTER_EACH_RUNS_WHEN_BEFORE_EACH_FAILS", actual,
                Ex01_LifecycleAndAssertions.Q2_AFTER_EACH_RUNS_WHEN_BEFORE_EACH_FAILS, HINT_Q2);
    }

    @Test
    @DisplayName("Q3: validateOrderLine gom mọi lỗi thay vì fail sớm; assertAll kiểm chứng đồng thời")
    void q03_validateOrderLineCollectsAllErrors() {
        OrderLine valid = Ex01_LifecycleAndAssertions.validateOrderLine(" SKU-101 ", 3, new BigDecimal("19.995"));
        assertAll("valid order line",
                () -> assertEquals("SKU-101", valid.sku()),
                () -> assertEquals(3, valid.quantity()),
                () -> assertThat(valid.unitPrice()).isEqualByComparingTo("20.00")
        );

        OrderValidationException ex = assertThrows(OrderValidationException.class,
                () -> Ex01_LifecycleAndAssertions.validateOrderLine("  ", 0, BigDecimal.ZERO));
        assertAll("all validation errors collected",
                () -> assertEquals(3, ex.errors().size()),
                () -> assertEquals(List.of(
                        "sku must not be blank",
                        "quantity must be > 0",
                        "unitPrice must be > 0"
                ), ex.errors())
        );
    }

    @Test
    @DisplayName("Q4: assertThrows trả về exception để kiểm tra rawInput và getCause()")
    void q04_parsePositiveAmountExposesCauseAndRawInput() {
        BigDecimal valid = Ex01_LifecycleAndAssertions.parsePositiveAmount(" 42.50 ");
        assertThat(valid).isEqualByComparingTo("42.50");

        InvalidAmountException malformed = assertThrows(InvalidAmountException.class,
                () -> Ex01_LifecycleAndAssertions.parsePositiveAmount("12abc"));
        assertAll("malformed number exception",
                () -> assertEquals("12abc", malformed.rawInput()),
                () -> assertThat(malformed.getCause()).isInstanceOf(NumberFormatException.class)
        );

        InvalidAmountException nonPositive = assertThrows(InvalidAmountException.class,
                () -> Ex01_LifecycleAndAssertions.parsePositiveAmount("-5"));
        assertEquals("-5", nonPositive.rawInput());
        assertThat(nonPositive.getCause()).isNull();
    }

    @Test
    @DisplayName("Q5 dự đoán + code: BigDecimal.equals phân biệt scale; so sánh tiền bằng compareTo và chuẩn hóa scale 2")
    void q05_bigDecimalScaleTrapAndMonetaryComparison() {
        BigDecimal tenOneDecimal = new BigDecimal("10.0");
        BigDecimal tenTwoDecimals = new BigDecimal("10.00");

        boolean actualIgnoresScale = tenOneDecimal.equals(tenTwoDecimals);
        assertPrediction("Q5_BIG_DECIMAL_EQUALS_IGNORES_SCALE", actualIgnoresScale,
                Ex01_LifecycleAndAssertions.Q5_BIG_DECIMAL_EQUALS_IGNORES_SCALE, HINT_Q5);

        assertTrue(Ex01_LifecycleAndAssertions.hasSameMonetaryValue(tenOneDecimal, tenTwoDecimals));
        assertFalse(Ex01_LifecycleAndAssertions.hasSameMonetaryValue(tenOneDecimal, new BigDecimal("10.01")));
        assertEquals(new BigDecimal("10.00"), Ex01_LifecycleAndAssertions.normalizeMoney(tenOneDecimal));
        assertEquals(new BigDecimal("10.01"), Ex01_LifecycleAndAssertions.normalizeMoney(new BigDecimal("10.005")));
    }
}
