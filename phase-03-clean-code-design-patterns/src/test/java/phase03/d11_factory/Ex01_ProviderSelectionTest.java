package phase03.d11_factory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d11_factory.Ex01_ProviderSelection.ExtensibleProviderRegistry;
import phase03.d11_factory.Ex01_ProviderSelection.PaymentProvider;
import phase03.d11_factory.Ex01_ProviderSelection.Problem;
import phase03.d11_factory.Ex01_ProviderSelection.SimpleProviderFactory;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ProviderSelectionTest {

    private static final String HINT_Q1 =
            "Factory gom chỗ quyết định lớp cụ thể cần tạo để caller chỉ thấy interface.";
    private static final String HINT_Q4 =
            "Dữ liệu cấu hình lúc chạy là đầu vào để factory trả đúng implementation.";
    private static final String HINT_Q5 =
            "Switch khổng lồ vẫn buộc sửa chính factory mỗi khi thêm một provider mới.";

    @Test
    @DisplayName("Q1 dự đoán: Factory giải quyết vấn đề gì")
    void q01_prediction() {
        assertPrediction("Q1_FACTORY_PROBLEM",
                Problem.CENTRALIZE_WHICH_CONCRETE_CLASS_TO_CREATE,
                Ex01_ProviderSelection.Q1_FACTORY_PROBLEM, HINT_Q1);
    }

    @Test
    @DisplayName("Q4 dự đoán: Factory chọn implementation dựa trên runtime data")
    void q04_prediction() {
        assertPrediction("Q4_RUNTIME_DATA_SELECTION", true,
                Ex01_ProviderSelection.Q4_RUNTIME_DATA_SELECTION, HINT_Q4);
    }

    @Test
    @DisplayName("Q4: SimpleProviderFactory chuẩn hóa trim/case-insensitive và chọn đúng provider")
    void q04_simpleFactorySelectsProviderCaseInsensitively() {
        PaymentProvider stripe = SimpleProviderFactory.create("  StRiPe ");
        PaymentProvider momo = SimpleProviderFactory.create("MOMO");
        assertEquals("stripe:250", stripe.charge(250));
        assertEquals("momo:500", momo.charge(500));
    }

    @Test
    @DisplayName("Q4: SimpleProviderFactory và provider từ chối tham số không hợp lệ")
    void q04_simpleFactoryRejectsInvalidInput() {
        assertEquals("stripe:100", SimpleProviderFactory.create("stripe").charge(100));

        assertThrows(IllegalArgumentException.class, () -> SimpleProviderFactory.create(null));
        assertThrows(IllegalArgumentException.class, () -> SimpleProviderFactory.create("paypal"));
        assertThrows(IllegalArgumentException.class, () -> SimpleProviderFactory.create("stripe").charge(0));
        assertThrows(IllegalArgumentException.class, () -> SimpleProviderFactory.create("momo").charge(-10));
    }

    @Test
    @DisplayName("Q5 dự đoán: switch khổng lồ có còn extensible không")
    void q05_prediction() {
        assertPrediction("Q5_GIANT_SWITCH_EXTENSIBLE", false,
                Ex01_ProviderSelection.Q5_GIANT_SWITCH_EXTENSIBLE, HINT_Q5);
    }

    @Test
    @DisplayName("Q5: ExtensibleProviderRegistry cho phép đăng ký provider mới mà không sửa registry")
    void q05_registrySupportsRuntimeExtensionWithoutModifyingRegistry() {
        ExtensibleProviderRegistry registry = new ExtensibleProviderRegistry()
                .register("stripe", Ex01_ProviderSelection.StripeProvider::new)
                .register("momo", Ex01_ProviderSelection.MomoProvider::new)
                .register("vnpay", () -> new PaymentProvider() {
                    @Override
                    public String charge(long amountCents) {
                        return "vnpay:" + amountCents;
                    }
                });

        PaymentProvider p1 = registry.create(" VNPay ");
        PaymentProvider p2 = registry.create("vnpay");
        assertNotSame(p1, p2, "Mỗi lần create phải gọi supplier để tạo instance mới.");
        assertEquals("vnpay:750", p1.charge(750));
        assertEquals("stripe:200", registry.create("STRIPE").charge(200));
    }

    @Test
    @DisplayName("Q5: ExtensibleProviderRegistry chặn key trùng, key lạ và supplier trả null")
    void q05_registryRejectsDuplicateUnknownAndNullSupplierResult() {
        ExtensibleProviderRegistry registry = new ExtensibleProviderRegistry()
                .register("stripe", Ex01_ProviderSelection.StripeProvider::new);
        assertEquals("stripe:100", registry.create("stripe").charge(100));

        assertThrows(IllegalArgumentException.class,
                () -> registry.register("STRIPE", Ex01_ProviderSelection.StripeProvider::new));
        assertThrows(IllegalArgumentException.class, () -> registry.register(" ", () -> a -> "x"));
        assertThrows(IllegalArgumentException.class, () -> registry.register("zalo", null));
        assertThrows(IllegalArgumentException.class, () -> registry.create("unknown"));
        assertThrows(IllegalArgumentException.class, () -> registry.create(null));

        registry.register("broken", () -> null);
        assertThrows(IllegalStateException.class, () -> registry.create("broken"));
    }
}
