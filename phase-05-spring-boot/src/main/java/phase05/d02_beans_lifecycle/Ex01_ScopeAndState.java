package phase05.d02_beans_lifecycle;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

/**
 * <h2>Chủ đề 2 — Bean scope và state</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §2 Beans, cấu hình và lifecycle, Q1–Q5 và B02.</p>
 * <p>Tiên quyết: bean, singleton và prototype.</p>
 * <p>Cách làm: làm lần lượt từng câu; chạy test tương ứng trong {@code Ex01_ScopeAndStateTest}.
 * Câu trước xanh mới sang câu sau.</p>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Spring singleton scope bảo đảm điều gì và không bảo đảm điều gì?
 *   Bắt đầu   : đọc {@code ScopeExamples}; dự đoán hai lần {@code getBean} trên {@code singleton}
 *               và {@code prototype} có trả về cùng tham chiếu không qua
 *               {@code Q1_SINGLETON_SAME_REFERENCE} và {@code Q1_PROTOTYPE_SAME_REFERENCE}.
 *   Kiểm chứng: chạy {@code q01_singletonAndPrototypeIdentity}.
 *   Hoàn thành khi: test {@code q01_singletonAndPrototypeIdentity} xanh và viết xong {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN] Vì sao field mutable trong controller/service có thể hỏng dưới tải đồng thời?
 *   Bắt đầu   : đọc phản ví dụ {@code BrokenStatefulCartService} giữ field {@code currentUser};
 *               khi User A bắt đầu request rồi User B ghi đè trước khi User A đọc lại, dự đoán giá trị
 *               User A đọc được vào {@code Q2_LEAKED_USER_FOR_ALICE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q02_sharedSingletonMutableFieldLeaksBetweenUsers}.
 *   Hoàn thành khi: test {@code q02_sharedSingletonMutableFieldLeaksBetweenUsers} xanh và viết xong {@code ANSWER Q2}.
 * <p>
 * Q3 [DỰ ĐOÁN] Scope {@code prototype} có nghĩa là Spring quản lý toàn bộ lifecycle sau khi inject không?
 *   Bắt đầu   : đọc {@code SingletonExample} và {@code PrototypeExample} (cài {@code DisposableBean});
 *               dự đoán khi gọi {@code context.close()}, {@code destroy()} có chạy cho singleton và
 *               prototype không qua {@code Q3_SINGLETON_DESTROY_CALLED_ON_CLOSE} và
 *               {@code Q3_PROTOTYPE_DESTROY_CALLED_ON_CLOSE}.
 *   Kiểm chứng: chạy {@code q03_prototypeDestroyNotCalledOnContextClose}.
 *   Hoàn thành khi: test {@code q03_prototypeDestroyNotCalledOnContextClose} xanh và viết xong {@code ANSWER Q3}.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Khi nào chọn {@code @Bean} thay vì {@code @Component}?
 *   Hoàn thành khi: viết xong {@code ANSWER Q4}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Có thể giải quyết mọi state bằng cách đổi bean sang request scope không?
 *   Hoàn thành khi: viết xong {@code ANSWER Q5}.
 */
public final class Ex01_ScopeAndState {
    private Ex01_ScopeAndState() {}

    /** Q1 dự đoán: hai lần getBean trên singleton bean cùng context trả về cùng instance. */
    public static final Boolean Q1_SINGLETON_SAME_REFERENCE = true; // SOLUTION-VALUE

    /** Q1 dự đoán: hai lần getBean trên prototype bean trả về hai instance khác nhau. */
    public static final Boolean Q1_PROTOTYPE_SAME_REFERENCE = false; // SOLUTION-VALUE

    /** Q2 dự đoán: trên singleton dùng chung, ghi đè từ Bob làm Alice đọc nhầm thành {@code "bob"}. */
    public static final String Q2_LEAKED_USER_FOR_ALICE = "bob"; // SOLUTION-VALUE

    /** Q3 dự đoán: khi đóng context, Spring gọi {@code destroy()} trên singleton bean. */
    public static final Boolean Q3_SINGLETON_DESTROY_CALLED_ON_CLOSE = true; // SOLUTION-VALUE

    /** Q3 dự đoán: khi đóng context, Spring KHÔNG gọi {@code destroy()} trên prototype bean. */
    public static final Boolean Q3_PROTOTYPE_DESTROY_CALLED_ON_CLOSE = false; // SOLUTION-VALUE

    /** Đếm số lần {@code destroy()} được Spring gọi khi đóng context. */
    public static final class LifecycleProbe {
        private final AtomicInteger singletonDestroys = new AtomicInteger();
        private final AtomicInteger prototypeDestroys = new AtomicInteger();

        public int singletonDestroyCount() {
            return singletonDestroys.get();
        }

        public int prototypeDestroyCount() {
            return prototypeDestroys.get();
        }
    }

    public static final class SingletonExample implements DisposableBean {
        private final LifecycleProbe probe;

        public SingletonExample(LifecycleProbe probe) {
            this.probe = probe;
        }

        @Override
        public void destroy() {
            probe.singletonDestroys.incrementAndGet();
        }
    }

    public static final class PrototypeExample implements DisposableBean {
        private final LifecycleProbe probe;

        public PrototypeExample(LifecycleProbe probe) {
            this.probe = probe;
        }

        @Override
        public void destroy() {
            probe.prototypeDestroys.incrementAndGet();
        }
    }

    @Configuration(proxyBeanMethods = false)
    public static class ScopeExamples {
        @Bean
        LifecycleProbe lifecycleProbe() {
            return new LifecycleProbe();
        }

        @Bean
        @Scope("singleton")
        SingletonExample singletonExample(LifecycleProbe probe) {
            return new SingletonExample(probe);
        }

        @Bean
        @Scope("prototype")
        PrototypeExample prototypeExample(LifecycleProbe probe) {
            return new PrototypeExample(probe);
        }
    }

    /**
     * Phản ví dụ Q2: singleton service giữ state từng request trong field mutable {@code currentUser}.
     * Hai request chạy xen kẽ sẽ ghi đè lẫn nhau và làm rò dữ liệu user.
     */
    public static final class BrokenStatefulCartService {
        private String currentUser;

        public void startRequest(String user) {
            this.currentUser = user;
        }

        public String currentOwner() {
            return currentUser;
        }
    }

    @FunctionalInterface
    public interface GreetingService {
        String greet(String user);
    }

    /**
     * B02: service stateless nhận toàn bộ ngữ cảnh qua tham số, không giữ state request trong field.
     *
     * <p>Hợp đồng {@code formatSummary(String principalSub, int itemCount, BigDecimal unitPrice)}:
     * <ul>
     *   <li>Nếu {@code principalSub == null || principalSub.isBlank()}, ném {@code IllegalArgumentException}.</li>
     *   <li>Nếu {@code itemCount < 1}, ném {@code IllegalArgumentException}.</li>
     *   <li>Nếu {@code unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0},
     *       ném {@code IllegalArgumentException}.</li>
     *   <li>Tính {@code total = unitPrice.multiply(BigDecimal.valueOf(itemCount)).setScale(2, RoundingMode.HALF_UP)}.</li>
     *   <li>Trả về {@code principalSub.trim() + ":items=" + itemCount + ",total=" + total.toPlainString()}.</li>
     * </ul>
     */
    public static final class OrderPricingGreetingService {
        public String formatSummary(String principalSub, int itemCount, BigDecimal unitPrice) {
            // SOLUTION-BEGIN throw B02
            if (principalSub == null || principalSub.isBlank()) {
                throw new IllegalArgumentException("principalSub must not be blank");
            }
            if (itemCount < 1) {
                throw new IllegalArgumentException("itemCount must be >= 1");
            }
            if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("unitPrice must be >= 0");
            }
            BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(itemCount))
                    .setScale(2, RoundingMode.HALF_UP);
            return principalSub.trim() + ":items=" + itemCount + ",total=" + total.toPlainString();
            // SOLUTION-END
        }
    }

    /**
     * B02: tạo {@link GreetingService} stateless.
     *
     * <p>Hợp đồng: {@code greet(user)} ném {@code IllegalArgumentException} nếu {@code user == null || user.isBlank()};
     * hợp lệ thì trả về {@code "hello:" + user.trim()}.
     */
    public static GreetingService statelessService() {
        // SOLUTION-BEGIN throw B02
        return user -> {
            if (user == null || user.isBlank()) {
                throw new IllegalArgumentException("user must not be blank");
            }
            return "hello:" + user.trim();
        };
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Singleton là một instance mỗi bean definition trong một ApplicationContext; không bảo đảm thread-safety hay duy nhất toàn JVM.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Nhiều request đồng thời chia sẻ cùng singleton instance; field mutable gây race condition và rò dữ liệu giữa các user.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không; Spring tạo và inject prototype bean nhưng không theo dõi để gọi @PreDestroy/destroy() khi đóng context.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Chọn @Bean khi cần wiring class từ thư viện ngoài hoặc cấu hình có điều kiện tường minh; dùng @Component cho class ứng dụng.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không; request scope không thay thế thiết kế domain/service stateless và làm tăng phụ thuộc vào web context/scoped proxy.
 * SOLUTION-END
 */
