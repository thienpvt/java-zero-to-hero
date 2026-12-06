package phase03.d17_proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d17_proxy.Ex01_ManualProxy.GuardWalletProxy;
import phase03.d17_proxy.Ex01_ManualProxy.RealWalletAccount;
import phase03.d17_proxy.Ex01_ManualProxy.WalletAccount;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ManualProxyTest {

    private static final String HINT_Q1 =
            "Protection Proxy kiểm soát quyền truy cập và có thể chặn không cho chạm tới target; Decorator chỉ thêm hành vi.";
    private static final String HINT_Q2 =
            "Spring bọc bean trong proxy để mở và kết thúc transaction quanh lời gọi từ bên ngoài.";
    private static final String HINT_Q5 =
            "Security, transaction, lazy loading, logging và remote call là các cross-cutting concern kinh điển của Proxy.";

    @Test
    @DisplayName("Q1 dự đoán: Protection Proxy khác Decorator ở kiểm soát truy cập")
    void q01_prediction() {
        assertPrediction("Q1_PROXY_VS_DECORATOR",
                Ex01_ManualProxy.Difference.CONTROLS_ACCESS_VS_ENHANCES_BEHAVIOR,
                Ex01_ManualProxy.Q1_PROXY_VS_DECORATOR, HINT_Q1);
        assertPrediction("Q1_PROTECTION_PROXY_MAY_BLOCK", true,
                Ex01_ManualProxy.Q1_PROTECTION_PROXY_MAY_BLOCK, HINT_Q1);
    }

    @Test
    @DisplayName("Q1: OWNER rút tiền qua GuardWalletProxy thành công; GUEST bị chặn trước khi chạm target")
    void q01_guardProxyControlsWithdrawAccess() {
        RealWalletAccount ownerWallet = new RealWalletAccount(5_000);
        WalletAccount ownerProxy = new GuardWalletProxy(ownerWallet, "OWNER");
        ownerProxy.withdraw(1_500);
        assertEquals(3_500, ownerWallet.audit.contains("withdraw:1500") ? 3_500 : -1);

        RealWalletAccount protectedWallet = new RealWalletAccount(5_000);
        WalletAccount guestProxy = new GuardWalletProxy(protectedWallet, "GUEST");
        assertThrows(SecurityException.class, () -> guestProxy.withdraw(1_500));
        assertTrue(protectedWallet.audit.isEmpty(), "GUEST bị chặn thì withdraw không được chạm target.");
    }

    @Test
    @DisplayName("Q2 dự đoán: @Transactional hoạt động qua proxy bọc quanh bean")
    void q02_prediction() {
        assertPrediction("Q2_TRANSACTIONAL_PROXY",
                Ex01_ManualProxy.Mechanism.PROXY_AROUND_THE_BEAN,
                Ex01_ManualProxy.Q2_TRANSACTIONAL_PROXY, HINT_Q2);
    }

    @Test
    @DisplayName("Q5 dự đoán: cross-cutting concern của Proxy")
    void q05_prediction() {
        assertPrediction("Q5_CROSS_CUTTING",
                Ex01_ManualProxy.Concern.SECURITY_TRANSACTION_LAZY_LOADING_LOGGING_REMOTE,
                Ex01_ManualProxy.Q5_CROSS_CUTTING, HINT_Q5);
    }

    @Test
    @DisplayName("Q5: kiểm soát bảo mật áp dụng nhất quán cho cả balance() lẫn withdraw()")
    void q05_guardProxyBlocksUnauthorizedBalanceRead() {
        RealWalletAccount ownerWallet = new RealWalletAccount(4_200);
        WalletAccount ownerProxy = new GuardWalletProxy(ownerWallet, "OWNER");
        assertEquals(4_200, ownerProxy.balance());

        RealWalletAccount protectedWallet = new RealWalletAccount(4_200);
        WalletAccount guestProxy = new GuardWalletProxy(protectedWallet, "GUEST");
        assertThrows(SecurityException.class, guestProxy::balance);
        WalletAccount nullRoleProxy = new GuardWalletProxy(protectedWallet, null);
        assertThrows(SecurityException.class, nullRoleProxy::balance);
        assertTrue(protectedWallet.audit.isEmpty(), "Vai trò không hợp lệ không được đọc target.");
    }
}
