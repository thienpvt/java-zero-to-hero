package phase03.d21_capstone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d21_capstone.PatternSelectionLab.AuthorizationProxy;
import phase03.d21_capstone.PatternSelectionLab.LegacyStripeSdk;
import phase03.d21_capstone.PatternSelectionLab.LoggingDecorator;
import phase03.d21_capstone.PatternSelectionLab.MetricsDecorator;
import phase03.d21_capstone.PatternSelectionLab.OrderActionService;
import phase03.d21_capstone.PatternSelectionLab.PaymentMethodFactory;
import phase03.d21_capstone.PatternSelectionLab.PaymentPort;
import phase03.d21_capstone.PatternSelectionLab.RealOrderActionService;
import phase03.d21_capstone.PatternSelectionLab.StrategyImportFlow;
import phase03.d21_capstone.PatternSelectionLab.StripePaymentAdapter;

@TestMethodOrder(MethodOrderer.MethodName.class)
class PatternSelectionLabTest {

    private static final String HINT_CASE1 =
            "Strategy tách biến thể thuật toán; Factory ánh xạ mã runtime sang Strategy.";
    private static final String HINT_CASE2 =
            "AuthorizationProxy nằm ngoài cùng để chặn caller trái phép trước khi log/metric/execute.";
    private static final String HINT_CASE3 =
            "Adapter dịch SDK ngoài sang PaymentPort của domain để business layer không import SDK.";
    private static final String HINT_CASE4 =
            "Strategy composition cho phép ghép reader/validator/transformer/persister độc lập không bùng nổ subclass.";

    @Test
    @DisplayName("B7 Case 1: Strategy theo phương thức + Factory tra cứu theo mã runtime")
    void b07_case1_strategyAndFactoryLookup() {
        assertPrediction("B7_CASE1_STRATEGY_WITH_FACTORY", true,
                PatternSelectionLab.B7_CASE1_STRATEGY_WITH_FACTORY, HINT_CASE1);

        assertEquals(200L, PaymentMethodFactory.forCode("CARD").feeCents(10_000));
        assertEquals(1_000L, PaymentMethodFactory.forCode("BANK").feeCents(10_000));
        assertEquals(0L, PaymentMethodFactory.forCode("WALLET").feeCents(10_000));
        assertThrows(IllegalArgumentException.class, () -> PaymentMethodFactory.forCode("CRYPTO"));
        assertThrows(IllegalArgumentException.class, () -> PaymentMethodFactory.forCode(null));
    }

    @Test
    @DisplayName("B7 Case 2: AuthorizationProxy chặn trước; Logging và Metrics Decorator bọc bên trong")
    void b07_case2_authProxyGuardsLoggingAndMetricsDecorators() {
        assertPrediction("B7_CASE2_OUTERMOST_IS_AUTH_PROXY", true,
                PatternSelectionLab.B7_CASE2_OUTERMOST_IS_AUTH_PROXY, HINT_CASE2);

        List<String> telemetry = new ArrayList<>();
        RealOrderActionService real = new RealOrderActionService();
        OrderActionService pipeline = new AuthorizationProxy(
                new LoggingDecorator(new MetricsDecorator(real, telemetry), telemetry));

        assertThrows(SecurityException.class, () -> pipeline.execute("GUEST", "cancel-order"));
        assertTrue(telemetry.isEmpty(), "Caller bị AuthorizationProxy chặn không được sinh log hay metric.");
        assertTrue(real.executed.isEmpty());

        assertEquals("ok:ship-order", pipeline.execute("ADMIN", "ship-order"));
        assertEquals(List.of("log:ship-order", "metric:ship-order", "exec:ship-order"),
                List.of(telemetry.get(0), telemetry.get(1), real.executed.get(0)));
    }

    @Test
    @DisplayName("B7 Case 3: StripePaymentAdapter cách ly LegacyStripeSdk khỏi PaymentPort")
    void b07_case3_adapterIsolatesThirdPartySdk() {
        assertPrediction("B7_CASE3_ADAPTER_ISOLATES_SDK", true,
                PatternSelectionLab.B7_CASE3_ADAPTER_ISOLATES_SDK, HINT_CASE3);

        PaymentPort port = new StripePaymentAdapter(new LegacyStripeSdk());
        assertEquals("stripe:o-42:1500", port.charge("o-42", 1_500L));
    }

    @Test
    @DisplayName("B7 Case 4: StrategyImportFlow ghép các bước thay đổi độc lập không cần bùng nổ subclass")
    void b07_case4_strategyImportFlowComposesIndependentSteps() {
        assertPrediction("B7_CASE4_STRATEGY_AVOIDS_SUBCLASS_EXPLOSION", true,
                PatternSelectionLab.B7_CASE4_STRATEGY_AVOIDS_SUBCLASS_EXPLOSION, HINT_CASE4);

        StrategyImportFlow upperToKafka = new StrategyImportFlow(
                raw -> raw.isBlank() ? List.of() : List.of(raw.split(",")),
                String::strip,
                String::toUpperCase,
                transformed -> "kafka:" + transformed);
        assertEquals(List.of("kafka:A", "kafka:B"), upperToKafka.run(" a , b "));

        StrategyImportFlow lowerToDb = new StrategyImportFlow(
                raw -> raw.isBlank() ? List.of() : List.of(raw.split(",")),
                String::strip,
                String::toLowerCase,
                transformed -> "db:" + transformed);
        assertEquals(List.of("db:a", "db:b"), lowerToDb.run(" A , B "));
        assertThrows(IllegalArgumentException.class, () -> lowerToDb.run(null));
    }
}
