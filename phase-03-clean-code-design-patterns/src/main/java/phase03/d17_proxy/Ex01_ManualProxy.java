package phase03.d17_proxy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Proxy — Bài 1: kiểm soát truy cập (Protection Proxy) vs Decorator và cross-cutting concerns
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 17 (Proxy Pattern), câu 1, 2, 5.
 * Cần làm trước: d16_template_method.
 * Cách làm: làm lần lượt Q1, Q2, Q5; chạy test trong {@code Ex01_ManualProxyTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [DỰ ĐOÁN + CODE] Proxy khác Decorator thế nào?
 *   Bắt đầu   : điền {@code Q1_PROXY_VS_DECORATOR} bằng một giá trị của {@code Difference}
 *               và {@code Q1_PROTECTION_PROXY_MAY_BLOCK} (true nếu Protection Proxy có thể chặn
 *               lời gọi không cho chạm tới target, còn Decorator luôn chuyển tiếp).
 *   Code      : cài {@code GuardWalletProxy.withdraw(long)}:
 *               - Chỉ cho phép vai trò {@code "OWNER"}; mọi vai trò khác (gồm {@code "GUEST"} hoặc null)
 *                 phải ném {@code SecurityException} trước khi chạm tới {@code target}.
 *               - Nếu là {@code "OWNER"}, ủy quyền sang {@code target.withdraw(amountCents)}.
 *   Kiểm chứng: chạy {@code q01_prediction} và {@code q01_guardProxyControlsWithdrawAccess}.
 *   Hoàn thành khi: các test {@code q01_*} xanh và {@code ANSWER Q1} phân biệt rõ Proxy và Decorator.
 * <p>
 * Q2 [DỰ ĐOÁN] Spring {@code @Transactional} có liên quan proxy như thế nào?
 *   Bắt đầu   : điền {@code Q2_TRANSACTIONAL_PROXY} bằng một giá trị của {@code Mechanism}.
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} nêu Spring bọc bean trong proxy để mở/commit/rollback transaction.
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Proxy có thể thêm cross-cutting concern nào?
 *   Bắt đầu   : điền {@code Q5_CROSS_CUTTING} bằng một giá trị của {@code Concern}.
 *   Code      : cài {@code GuardWalletProxy.balance()}:
 *               - Áp dụng cùng kiểm tra bảo mật như {@code withdraw}: chỉ {@code "OWNER"} mới đọc được
 *                 số dư, mọi vai trò khác ném {@code SecurityException} và không chạm {@code target}.
 *   Kiểm chứng: chạy {@code q05_prediction} và {@code q05_guardProxyBlocksUnauthorizedBalanceRead}.
 *   Hoàn thành khi: các test {@code q05_*} xanh và {@code ANSWER Q5} liệt kê các cross-cutting concerns phổ biến.
 */
public class Ex01_ManualProxy {

    /** Proxy khác Decorator ở điểm cốt lõi nào. */
    public enum Difference {
        SAME_THING,
        CONTROLS_ACCESS_VS_ENHANCES_BEHAVIOR,
        PROXY_IS_ALWAYS_CACHED
    }

    /** Cơ chế phía sau {@code @Transactional}. */
    public enum Mechanism {
        COMPILER_REWRITE,
        PROXY_AROUND_THE_BEAN,
        DATABASE_TRIGGER
    }

    /** Cross-cutting concern proxy thường bổ sung. */
    public enum Concern {
        BUSINESS_PRICING,
        SECURITY_TRANSACTION_LAZY_LOADING_LOGGING_REMOTE,
        DOMAIN_ENTITY_VALIDATION
    }

    /** Hợp đồng ví tiền chung giữa object thật và protection proxy. */
    public interface WalletAccount {

        /**
         * Rút {@code amountCents} từ ví.
         *
         * @param amountCents số tiền cần rút (> 0)
         */
        void withdraw(long amountCents);

        /**
         * Trả về số dư hiện tại tính bằng cent.
         *
         * @return số dư hiện tại (>= 0)
         */
        long balance();
    }

    /** Cho sẵn: ví thật ghi lại lịch sử mọi lời gọi đã lọt tới target. */
    public static final class RealWalletAccount implements WalletAccount {

        public final List<String> audit = new ArrayList<>();
        private long balanceCents;

        public RealWalletAccount(long initialBalanceCents) {
            if (initialBalanceCents < 0) {
                throw new IllegalArgumentException("initialBalanceCents must be >= 0");
            }
            this.balanceCents = initialBalanceCents;
        }

        @Override
        public void withdraw(long amountCents) {
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents must be > 0");
            }
            if (amountCents > balanceCents) {
                throw new IllegalStateException("Insufficient balance");
            }
            audit.add("withdraw:" + amountCents);
            balanceCents -= amountCents;
        }

        @Override
        public long balance() {
            audit.add("balance");
            return balanceCents;
        }
    }

    // Q1a — Proxy khác Decorator ở ý định và quyền chặn lời gọi.
    static final Difference Q1_PROXY_VS_DECORATOR = Difference.CONTROLS_ACCESS_VS_ENHANCES_BEHAVIOR; // SOLUTION-VALUE
    // Q1b — Protection Proxy có thể chặn không gọi tới target; Decorator luôn chuyển tiếp.
    static final Boolean Q1_PROTECTION_PROXY_MAY_BLOCK = true; // SOLUTION-VALUE
    // Q2 — Spring @Transactional bọc bean bằng proxy.
    static final Mechanism Q2_TRANSACTIONAL_PROXY = Mechanism.PROXY_AROUND_THE_BEAN; // SOLUTION-VALUE
    // Q5 — Các cross-cutting concern proxy hay đảm nhận.
    static final Concern Q5_CROSS_CUTTING = Concern.SECURITY_TRANSACTION_LAZY_LOADING_LOGGING_REMOTE; // SOLUTION-VALUE

    /**
     * Protection Proxy kiểm soát truy cập theo vai trò.
     * Chỉ vai trò {@code "OWNER"} mới được phép gọi {@code withdraw} và {@code balance};
     * mọi vai trò khác (như {@code "GUEST"} hoặc null) đều bị chặn bằng {@link SecurityException}
     * trước khi chạm tới {@code target}.
     */
    public static final class GuardWalletProxy implements WalletAccount {

        private final WalletAccount target;
        private final String callerRole;

        public GuardWalletProxy(WalletAccount target, String callerRole) {
            this.target = Objects.requireNonNull(target, "target must not be null");
            this.callerRole = callerRole;
        }

        @Override
        public void withdraw(long amountCents) {
            // SOLUTION-BEGIN throw Q1
            requireOwner();
            target.withdraw(amountCents);
            // SOLUTION-END
        }

        @Override
        public long balance() {
            // SOLUTION-BEGIN throw Q5
            requireOwner();
            return target.balance();
            // SOLUTION-END
        }

        private void requireOwner() {
            if (!"OWNER".equals(callerRole)) {
                throw new SecurityException("Access denied for role: " + callerRole);
            }
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Về cấu trúc code, Proxy và Decorator đều bọc cùng interface với target. Khác biệt nằm ở mục đích:
 * Protection Proxy kiểm soát truy cập (có thể chặn hoàn toàn bằng SecurityException hoặc trì hoãn khởi tạo),
 * còn Decorator bổ sung hành vi phụ (logging, metrics, caching) và luôn chuyển tiếp lời gọi tới target.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Spring tạo một proxy (JDK dynamic proxy hoặc CGLIB subclass) bọc quanh bean có @Transactional.
 * Khi code bên ngoài gọi method trên bean, lời gọi đi qua proxy để mở transaction trước khi vào method
 * thật, rồi commit nếu thành công hoặc rollback nếu có exception phù hợp.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Proxy thường dùng cho các cross-cutting concern tách khỏi nghiệp vụ chính: bảo mật/phân quyền
 * (Protection Proxy), quản lý transaction (@Transactional), lazy loading (Hibernate), logging/tracing
 * và gọi dịch vụ từ xa (Remote Proxy).
 * SOLUTION-END
 */
