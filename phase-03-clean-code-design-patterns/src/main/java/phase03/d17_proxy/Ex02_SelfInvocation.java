package phase03.d17_proxy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Proxy — Bài 2: self-invocation bỏ qua proxy AOP và Virtual Proxy cho lazy loading
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 17 (Proxy Pattern), câu 3, 4.
 * Cần làm trước: {@code Ex01_ManualProxy}.
 * Cách làm: làm Q3 rồi Q4; chạy test trong {@code Ex02_SelfInvocationTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Self-invocation có thể gây vấn đề với proxy-based AOP vì sao?
 *   Bắt đầu   : đọc {@code OrderWorkflow} và {@code DefaultOrderWorkflow} bên dưới:
 *               {@code DefaultOrderWorkflow.outerCheckout(id)} gọi nội bộ {@code this.innerSave(id)}.
 *               Điền các dự đoán:
 *               - {@code Q3_SELF_INVOCATION}: lý do self-invocation không qua proxy.
 *               - {@code Q3_DIRECT_INNER_TX_LOG_SIZE}: số phần tử trong {@code txLog} khi caller gọi
 *                 trực tiếp {@code proxy.innerSave("o1")}.
 *               - {@code Q3_OUTER_SELF_INVOCATION_TX_LOG_SIZE}: số phần tử trong {@code txLog} khi caller
 *                 gọi {@code proxy.outerCheckout("o1")} (bên trong {@code outerCheckout} gọi {@code this.innerSave}).
 *   Code      : cài {@code TransactionBoundaryProxy} (cài {@code OrderWorkflow}):
 *               - {@code outerCheckout(String id)}: ghi {@code "tx:begin:outerCheckout"} vào {@code txLog},
 *                 gọi {@code target.outerCheckout(id)}, rồi trong {@code finally} ghi {@code "tx:commit:outerCheckout"}.
 *               - {@code innerSave(String id)}: ghi {@code "tx:begin:innerSave"} vào {@code txLog},
 *                 gọi {@code target.innerSave(id)}, rồi trong {@code finally} ghi {@code "tx:commit:innerSave"}.
 *   Kiểm chứng: chạy {@code q03_prediction} và {@code q03_selfInvocationBypassesTransactionProxy}.
 *   Hoàn thành khi: các test {@code q03_*} xanh và {@code ANSWER Q3} giải thích vì sao {@code this.innerSave}
 *               bỏ qua proxy và cách khắc phục (tách bean khác hoặc tự inject qua boundary).
 * <p>
 * Q4 [CODE + DỰ ĐOÁN] Lazy-loading proxy trong Hibernate hoạt động ở mức khái niệm thế nào?
 *   Bắt đầu   : điền {@code Q4_LAZY_PROXY} bằng một giá trị của {@code Idea}.
 *   Code      : cài {@code LazyOrderSummaryProxy} (cài {@code OrderSummaryView}):
 *               - Giữ sẵn {@code orderId} và {@code Supplier<String> expensiveLoader} trong constructor.
 *               - {@code orderId()}: trả {@code orderId} ngay lập tức, KHÔNG được gọi {@code expensiveLoader}.
 *               - {@code fullReport()}: ở lần gọi đầu tiên mới gọi {@code expensiveLoader.get()} (ném
 *                 {@code NullPointerException} nếu loader trả null), lưu cache kết quả và các lần sau
 *                 trả lại giá trị đã cache (tối đa 1 lần gọi loader).
 *   Kiểm chứng: chạy {@code q04_prediction} và {@code q04_lazyProxyLoadsAtMostOnceOnFirstFullReport}.
 *   Hoàn thành khi: các test {@code q04_*} xanh và {@code ANSWER Q4} nêu cơ chế giữ khóa chính và nạp trì hoãn.
 */
public class Ex02_SelfInvocation {

    /** Vì sao self-invocation không đi qua proxy AOP. */
    public enum Reason {
        SAME_THREAD,
        CALL_GOES_DIRECTLY_ON_THE_TARGET_OBJECT,
        PROXY_IS_DISABLED_FOR_PRIVATE_ONLY
    }

    /** Ý tưởng cốt lõi của lazy-loading proxy. */
    public enum Idea {
        LOAD_EVERYTHING_EAGERLY,
        PROXY_HOLDS_MINIMAL_DATA_AND_LOADS_ON_CALL,
        NO_PROXY_IS_USED
    }

    /** Hợp đồng workflow dùng để minh họa proxy transaction và self-invocation. */
    public interface OrderWorkflow {

        String outerCheckout(String id);

        String innerSave(String id);
    }

    /**
     * Cho sẵn: implementation thật mô phỏng một Spring bean có {@code outerCheckout} gọi
     * {@code this.innerSave(id)} trực tiếp trên chính {@code this}.
     */
    public static final class DefaultOrderWorkflow implements OrderWorkflow {

        public final List<String> executed = new ArrayList<>();

        @Override
        public String outerCheckout(String id) {
            executed.add("outer:" + id);
            return "outer->" + this.innerSave(id);
        }

        @Override
        public String innerSave(String id) {
            executed.add("inner:" + id);
            return "saved:" + id;
        }
    }

    /**
     * Proxy mô phỏng AOP transaction boundary quanh {@link OrderWorkflow}.
     * Mọi lời gọi đi từ bên ngoài qua proxy đều ghi cặp {@code tx:begin:<method>} và
     * {@code tx:commit:<method>} vào {@link #txLog}.
     */
    public static final class TransactionBoundaryProxy implements OrderWorkflow {

        private final OrderWorkflow target;
        public final List<String> txLog = new ArrayList<>();

        public TransactionBoundaryProxy(OrderWorkflow target) {
            this.target = Objects.requireNonNull(target, "target must not be null");
        }

        @Override
        public String outerCheckout(String id) {
            // SOLUTION-BEGIN throw Q3
            txLog.add("tx:begin:outerCheckout");
            try {
                return target.outerCheckout(id);
            } finally {
                txLog.add("tx:commit:outerCheckout");
            }
            // SOLUTION-END
        }

        @Override
        public String innerSave(String id) {
            // SOLUTION-BEGIN throw Q3
            txLog.add("tx:begin:innerSave");
            try {
                return target.innerSave(id);
            } finally {
                txLog.add("tx:commit:innerSave");
            }
            // SOLUTION-END
        }
    }

    /** View tóm tắt đơn hàng: có {@code orderId} sẵn, nhưng {@code fullReport} tốn kém khi nạp. */
    public interface OrderSummaryView {

        String orderId();

        String fullReport();
    }

    /**
     * Virtual Proxy cho lazy loading: giữ sẵn {@code orderId} không cần tải,
     * chỉ gọi {@code expensiveLoader} đúng một lần khi {@link #fullReport()} được gọi lần đầu.
     */
    public static final class LazyOrderSummaryProxy implements OrderSummaryView {

        private final String orderId;
        private final Supplier<String> expensiveLoader;
        private String cachedReport;

        public LazyOrderSummaryProxy(String orderId, Supplier<String> expensiveLoader) {
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("orderId must not be null or blank");
            }
            this.orderId = orderId;
            this.expensiveLoader = Objects.requireNonNull(expensiveLoader, "expensiveLoader must not be null");
        }

        @Override
        public String orderId() {
            // SOLUTION-BEGIN throw Q4
            return orderId;
            // SOLUTION-END
        }

        @Override
        public String fullReport() {
            // SOLUTION-BEGIN throw Q4
            if (cachedReport == null) {
                cachedReport = Objects.requireNonNull(expensiveLoader.get(), "expensiveLoader returned null");
            }
            return cachedReport;
            // SOLUTION-END
        }
    }

    // Q3a — Vì sao self-invocation bỏ qua proxy AOP.
    static final Reason Q3_SELF_INVOCATION = Reason.CALL_GOES_DIRECTLY_ON_THE_TARGET_OBJECT; // SOLUTION-VALUE
    // Q3b — Số log transaction khi gọi proxy.innerSave("o1") trực tiếp từ ngoài.
    static final Integer Q3_DIRECT_INNER_TX_LOG_SIZE = 2; // SOLUTION-VALUE
    // Q3c — Số log transaction khi gọi proxy.outerCheckout("o1") (chỉ outer đi qua proxy, this.innerSave bỏ qua proxy).
    static final Integer Q3_OUTER_SELF_INVOCATION_TX_LOG_SIZE = 2; // SOLUTION-VALUE
    // Q4 — Ý tưởng lazy-loading proxy trong Hibernate.
    static final Idea Q4_LAZY_PROXY = Idea.PROXY_HOLDS_MINIMAL_DATA_AND_LOADS_ON_CALL; // SOLUTION-VALUE
}

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Khi caller ngoài gọi proxy.innerSave("o1"), lời gọi đi qua TransactionBoundaryProxy nên có đủ
 * tx:begin:innerSave và tx:commit:innerSave (2 dòng). Nhưng khi caller gọi proxy.outerCheckout("o1"),
 * proxy chỉ chặn ở cửa ngoài (2 dòng cho outerCheckout); bên trong outerCheckout, lệnh this.innerSave("o1")
 * gọi thẳng lên đối tượng target chứ không quay lại proxy nên @Transactional trên innerSave hoàn toàn
 * bị bỏ qua. Cách sửa thực tế là tách innerSave sang bean/collaborator riêng để gọi qua proxy của nó.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Lazy-loading proxy (Virtual Proxy) trong Hibernate ban đầu chỉ giữ dữ liệu tối thiểu như khóa chính
 * (orderId) mà chưa query bảng liên quan. Chỉ khi code thực sự gọi method cần dữ liệu đầy đủ
 * (như fullReport()), proxy mới kích hoạt truy vấn DB một lần rồi cache lại kết quả cho các lần gọi sau.
 * SOLUTION-END
 */
