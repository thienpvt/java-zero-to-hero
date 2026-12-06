package phase03.d13_adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d13_adapter.Ex01_ProviderAdapters.ChargeResult;
import phase03.d13_adapter.Ex01_ProviderAdapters.CheckoutClient;
import phase03.d13_adapter.Ex01_ProviderAdapters.Difference;
import phase03.d13_adapter.Ex01_ProviderAdapters.LegacyBankAdapter;
import phase03.d13_adapter.Ex01_ProviderAdapters.LegacyBankSdk;
import phase03.d13_adapter.Ex01_ProviderAdapters.PaymentGateway;
import phase03.d13_adapter.Ex01_ProviderAdapters.ProblemType;
import phase03.d13_adapter.Ex01_ProviderAdapters.StripeAdapter;
import phase03.d13_adapter.Ex01_ProviderAdapters.StripeSdk;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ProviderAdaptersTest {

    private static final String HINT_Q1 =
            "Adapter chuyển interface không tương thích của hệ ngoài về interface của application.";
    private static final String HINT_Q2 =
            "Adapter đổi interface và kiểu trả về; Decorator giữ nguyên cùng interface.";
    private static final String HINT_Q3 =
            "Adapter cô lập kiểu dữ liệu và quy ước lỗi của SDK khỏi code nghiệp vụ.";
    private static final String HINT_Q4 =
            "CheckoutClient phụ thuộc port PaymentGateway nên test dễ dàng thay bằng fake.";
    private static final String HINT_Q5 =
            "Khi StripeSdk đổi API, chỉ StripeAdapter và test của nó đổi; CheckoutClient giữ nguyên.";

    @Test
    @DisplayName("Q1 dự đoán: Adapter giải quyết vấn đề gì")
    void q01_prediction() {
        assertPrediction("Q1_ADAPTER_PROBLEM",
                ProblemType.EXTERNAL_INTERFACE_DIFFERS_FROM_APP_INTERFACE,
                Ex01_ProviderAdapters.Q1_ADAPTER_PROBLEM, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: Adapter khác Decorator thế nào")
    void q02_prediction() {
        assertPrediction("Q2_ADAPTER_VS_DECORATOR",
                Difference.ADAPTER_CHANGES_INTERFACE_DECORATOR_KEEPS_IT,
                Ex01_ProviderAdapters.Q2_ADAPTER_VS_DECORATOR, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: bọc SDK bằng adapter mang lại lợi ích cô lập")
    void q03_prediction() {
        assertPrediction("Q3_WRAP_SDK_BENEFIT", true,
                Ex01_ProviderAdapters.Q3_WRAP_SDK_BENEFIT, HINT_Q3);
    }

    @Test
    @DisplayName("Q3: StripeAdapter chuyển long sang int+VND và chuẩn hóa txId/-1")
    void q03_stripeAdapterTranslatesSuccessDeclineAndOverflow() {
        StripeSdk sdk = new StripeSdk();
        PaymentGateway gateway = new StripeAdapter(sdk);

        assertEquals(new ChargeResult(true, "stripe:1001"), gateway.charge(4_000L));
        assertEquals(4_000, sdk.lastCents());
        assertEquals("VND", sdk.lastCurrency());

        sdk.setApproved(false);
        assertEquals(new ChargeResult(false, "stripe:declined"), gateway.charge(4_000L));

        assertThrows(IllegalArgumentException.class, () -> gateway.charge(0L));
        assertThrows(ArithmeticException.class, () -> gateway.charge((long) Integer.MAX_VALUE + 1L));
    }

    @Test
    @DisplayName("Q3: LegacyBankAdapter chuyển BigDecimal và phân tích OK:/ERR:")
    void q03_legacyBankAdapterTranslatesOkAndErr() {
        LegacyBankSdk sdk = new LegacyBankSdk();
        PaymentGateway gateway = new LegacyBankAdapter(sdk);

        assertEquals(new ChargeResult(true, "bank:REF-25000"), gateway.charge(25_000L));
        assertEquals(BigDecimal.valueOf(25_000L), sdk.lastAmountVnd());

        sdk.setHealthy(false);
        assertEquals(new ChargeResult(false, "bank:err:503"), gateway.charge(25_000L));

        assertThrows(IllegalArgumentException.class, () -> gateway.charge(-1L));
    }

    @Test
    @DisplayName("Q4 dự đoán: Adapter giúp tách nghiệp vụ khỏi SDK để unit test bằng fake")
    void q04_prediction() {
        assertPrediction("Q4_ADAPTER_HELPS_TESTING", true,
                Ex01_ProviderAdapters.Q4_ADAPTER_HELPS_TESTING, HINT_Q4);
    }

    @Test
    @DisplayName("Q4: CheckoutClient hoạt động đồng nhất với StripeAdapter, LegacyBankAdapter và Fake")
    void q04_checkoutClientWorksWithBothAdaptersAndDeterministicFake() {
        CheckoutClient stripeClient = new CheckoutClient(new StripeAdapter(new StripeSdk()));
        assertEquals("PAID:stripe:1001", stripeClient.payOrder(1_500L));

        CheckoutClient bankClient = new CheckoutClient(new LegacyBankAdapter(new LegacyBankSdk()));
        assertEquals("PAID:bank:REF-1500", bankClient.payOrder(1_500L));

        CheckoutClient approvedFake = new CheckoutClient(
                amount -> new ChargeResult(true, "fake:" + amount));
        assertEquals("PAID:fake:900", approvedFake.payOrder(900L));

        CheckoutClient declinedFake = new CheckoutClient(
                amount -> new ChargeResult(false, "fake:limit"));
        assertEquals("FAILED:fake:limit", declinedFake.payOrder(900L));
    }

    @Test
    @DisplayName("Q5 dự đoán: blast radius khi StripeSdk đổi API không lan ra CheckoutClient")
    void q05_prediction() {
        assertPrediction("Q5_NON_ADAPTER_CALLERS_TO_CHANGE", 0,
                Ex01_ProviderAdapters.Q5_NON_ADAPTER_CALLERS_TO_CHANGE, HINT_Q5);
    }
}
