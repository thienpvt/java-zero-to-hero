package phase05.d01_di;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <h2>Chủ đề 1 — Dependency Injection</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §1 Spring Core, IoC và Dependency Injection, Q1–Q5 và B01.</p>
 * <p>Tiên quyết: class, interface và constructor Java.</p>
 * <p>Cách làm: làm lần lượt từng câu; chạy test tương ứng trong {@code Ex01_ConstructorInjectionTest}
 * bằng nút ▶ cạnh tên test. Câu trước xanh mới sang câu sau.</p>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] IoC khác DI ở điểm nào?
 *   Bắt đầu   : đọc {@code ProvidedContainerConfig} và {@code OrderService}; điền hằng số
 *               {@code Q1_IOC_PRINCIPLE_DI_IS_IMPLEMENTATION} và
 *               {@code Q1_CONTAINER_SAME_BEAN_IDENTITY} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test {@code q01_prediction} xanh và viết xong khối {@code ANSWER Q1}.
 * <p>
 * Q2 [CODE] Vì sao constructor injection thường rõ hơn field injection?
 *   Bắt đầu   : đọc {@code OrderService}; hoàn thiện constructor và {@code place} trong B01.
 *   Kiểm chứng: chạy {@code b01_serviceUsesHandWrittenFakeWithoutSpring} và
 *               {@code b01_serviceRequiresRepositoryAndValidatesInput}.
 *   Hoàn thành khi: test B01 xanh không cần Spring và viết xong khối {@code ANSWER Q2}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Một class thuần Java có cần annotation Spring để test không?
 *   Hoàn thành khi: test B01 chạy bằng fake viết tay không khởi tạo Spring context và viết xong {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Khi nào wiring thủ công dễ hiểu hơn component scan?
 *   Bắt đầu   : mở {@code OrderWiringConfig} (không dùng {@code @ComponentScan}); hoàn thiện bean
 *               {@code orderService(OrderRepository)} để đăng ký {@code OrderService} qua {@code @Bean}.
 *   Kiểm chứng: chạy {@code q04_manualWiringWithoutComponentScan}.
 *   Hoàn thành khi: {@code AnnotationConfigApplicationContext(OrderWiringConfig.class)} tạo được
 *               {@code OrderService} mà không cần {@code @ComponentScan} và viết xong {@code ANSWER Q4}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] DI có tự làm thiết kế tốt nếu dependency graph vẫn rối không?
 *   Hoàn thành khi: viết xong khối {@code ANSWER Q5}.
 */
public final class Ex01_ConstructorInjection {
    private Ex01_ConstructorInjection() {}

    /** Q1 dự đoán: IoC là nguyên lý đảo quyền điều khiển; DI là một cách hiện thực IoC. */
    public static final Boolean Q1_IOC_PRINCIPLE_DI_IS_IMPLEMENTATION = true; // SOLUTION-VALUE

    /** Q1 dự đoán: hai lần {@code getBean} trên singleton bean mặc định trong Spring trả về cùng một instance. */
    public static final Boolean Q1_CONTAINER_SAME_BEAN_IDENTITY = true; // SOLUTION-VALUE

    /** Cấu hình tối giản có sẵn để quan sát bean identity trong {@code AnnotationConfigApplicationContext} ở Q1. */
    @Configuration(proxyBeanMethods = false)
    public static class ProvidedContainerConfig {
        @Bean
        public OrderRepository demoRepository() {
            return (orderId, quantity) -> {};
        }
    }

    /** Cổng lưu đơn hàng (adapter boundary). */
    @FunctionalInterface
    public interface OrderRepository {
        void save(String orderId, int quantity);
    }

    /**
     * B01: application service thuần Java nhận {@link OrderRepository} qua constructor injection.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Constructor {@code OrderService(OrderRepository)}: kiểm tra {@code Objects.requireNonNull(repository)}
     *       (ném {@code NullPointerException} nếu {@code repository == null}).</li>
     *   <li>{@code place(String orderId, int quantity)}:
     *       <ul>
     *         <li>Nếu {@code orderId == null || orderId.isBlank()}, ném {@code IllegalArgumentException}.</li>
     *         <li>Nếu {@code quantity < 1 || quantity > 1000}, ném {@code IllegalArgumentException}.</li>
     *         <li>Chuẩn hóa {@code orderId.trim()} và gọi {@code repository.save(orderId.trim(), quantity)}.</li>
     *       </ul>
     *   </li>
     * </ul>
     */
    public static final class OrderService {
        private final OrderRepository repository;

        public OrderService(OrderRepository repository) {
            // SOLUTION-BEGIN throw B01
            this.repository = Objects.requireNonNull(repository, "repository must not be null");
            // SOLUTION-END
        }

        public void place(String orderId, int quantity) {
            // SOLUTION-BEGIN throw B01
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("orderId must not be blank");
            }
            if (quantity < 1 || quantity > 1000) {
                throw new IllegalArgumentException("quantity must be between 1 and 1000");
            }
            repository.save(orderId.trim(), quantity);
            // SOLUTION-END
        }
    }

    /**
     * Q4: cấu hình wiring thủ công bằng {@code @Configuration} và {@code @Bean}, không dùng {@code @ComponentScan}.
     *
     * <p>Hợp đồng: {@code orderService(OrderRepository)} trả về {@code new OrderService(repository)}.
     */
    @Configuration(proxyBeanMethods = false)
    public static class OrderWiringConfig {
        @Bean
        public List<String> savedOrders() {
            return new ArrayList<>();
        }

        @Bean
        public OrderRepository orderRepository(List<String> savedOrders) {
            return (orderId, quantity) -> savedOrders.add(orderId + ":" + quantity);
        }

        @Bean
        public OrderService orderService(OrderRepository repository) {
            // SOLUTION-BEGIN throw Q4
            return new OrderService(repository);
            // SOLUTION-END
        }
    }

    /** Factory B01 tạo {@link OrderService} bằng pure-Java constructor injection. */
    public static OrderService service(OrderRepository repository) {
        return new OrderService(repository);
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * IoC đảo quyền tạo và quản lý vòng đời dependency sang container; DI là kỹ thuật truyền dependency từ ngoài vào.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Constructor làm dependency bắt buộc hiện rõ ở signature, fail-fast khi thiếu và giữ field final bất biến.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không; unit test pure-Java truyền fake trực tiếp qua constructor, không cần Spring container hay annotation.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Wiring thủ công với @Configuration/@Bean rõ ràng khi graph nhỏ, cần thấy toàn bộ kết nối hoặc tách library ngoài.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không; DI không tự sửa class ôm quá nhiều trách nhiệm hay dependency graph chằng chịt.
 * SOLUTION-END
 */
