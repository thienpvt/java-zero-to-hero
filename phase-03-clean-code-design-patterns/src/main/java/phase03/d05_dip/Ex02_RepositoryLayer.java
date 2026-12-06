package phase03.d05_dip;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * DIP — Bài 2: Repository Layer và Unit Test bằng In-Memory Adapter
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 5 (Dependency Inversion Principle), câu 4–6.
 * Cần làm trước: Ex01_GatewayDirection.
 * Cách làm: hoàn thành Q4, Q5 rồi cài {@code InMemoryOrderRepository} và
 * {@code OrderCancellationService} cho Q6; chạy test trong {@code Ex02_RepositoryLayerTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Repository interface nên nằm ở layer nào trong Clean Architecture?
 *   Bắt đầu   : đọc {@code Order}, {@code OrderRepository}, và {@code Layer} bên dưới.
 *               {@code OrderRepository} chỉ dùng kiểu domain ({@code Order}, {@code Optional}),
 *               không nhắc JDBC/JPA. Nó thuộc layer nào?
 *               Điền {@code Q4_REPOSITORY_INTERFACE_LAYER} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_repositoryLayer_prediction}.
 *   Hoàn thành khi: test q04 xanh + viết xong khối ANSWER Q4 giải thích hướng phụ thuộc đi từ
 *               infrastructure (Postgres adapter) vào domain/application ({@code OrderRepository}).
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Nếu abstraction chỉ có một implementation thì interface có luôn cần thiết không?
 *   Bắt đầu   : so sánh {@code OrderRepository} (chỉ có 1 implementation thật là Postgres ở prod
 *               nhưng cần thay bằng in-memory fake khi unit test) với một helper tính thuế nội bộ
 *               chỉ có 1 implementation và không I/O. Có phải cứ 1 implementation là LUÔN cần tạo
 *               interface không? Điền {@code Q5_ONE_IMPL_ALWAYS_NEEDS_INTERFACE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q05_singleImplementation_prediction}.
 *   Hoàn thành khi: test q05 xanh + viết xong khối ANSWER Q5 phân biệt "không cần cho logic nội bộ"
 *               với "vẫn đáng tạo ở I/O boundary để tách khỏi DB/mạng khi test".
 * <p>
 * Q6 [CODE + TỰ TRẢ LỜI] DIP giúp testing thế nào?
 *   Bắt đầu   : cài {@code InMemoryOrderRepository} (làm fake cho {@code OrderRepository}) và
 *               {@code OrderCancellationService} (chứa business rule huỷ đơn).
 *   Code      :
 *               1) {@code InMemoryOrderRepository}:
 *                  - {@code save(Order order)}: ném {@code IllegalArgumentException} nếu {@code order == null}
 *                    hoặc {@code order.id() == null || order.id().isBlank()}; lưu vào map (ghi đè
 *                    nếu trùng {@code id}, giữ thứ tự chèn bằng {@code LinkedHashMap}).
 *                  - {@code findById(String id)}: ném {@code IllegalArgumentException} nếu {@code id}
 *                    null/blank; trả {@code Optional<Order>}.
 *                  - {@code findByCustomer(String customerId)}: ném {@code IllegalArgumentException}
 *                    nếu {@code customerId} null/blank; trả {@code List<Order>} các đơn của khách đó
 *                    theo thứ tự đã lưu.
 *               2) {@code OrderCancellationService}:
 *                  - Constructor nhận {@code OrderRepository repository} (null -> {@code IllegalArgumentException}).
 *                  - {@code cancelOrder(String orderId)}:
 *                    a) Ném {@code IllegalArgumentException} nếu {@code orderId} null/blank hoặc
 *                       không tìm thấy đơn trong repository.
 *                    b) Nếu {@code order.status() == OrderStatus.SHIPPED}, ném {@code IllegalStateException}.
 *                    c) Nếu {@code order.status() == OrderStatus.CANCELLED}, trả về chính {@code order}.
 *                    d) Ngược lại tạo đơn mới {@code order.withStatus(OrderStatus.CANCELLED)}, gọi
 *                       {@code repository.save(cancelled)}, và trả về {@code cancelled}.
 *   Kiểm chứng: chạy mọi test {@code q06_*}.
 *   Hoàn thành khi: mọi test q06 xanh + viết xong khối ANSWER Q6 nêu rõ cách kiểm thử cả business
 *               rule lẫn giả lập lỗi DB mà không cần PostgreSQL thật.
 */
public class Ex02_RepositoryLayer {

    /** Layer kiến trúc có thể đặt {@code OrderRepository}. */
    public enum Layer {
        CONTROLLER,
        DOMAIN_OR_APPLICATION,
        INFRASTRUCTURE
    }

    public enum OrderStatus {
        CREATED,
        PAID,
        SHIPPED,
        CANCELLED
    }

    /** Domain entity bất biến. */
    public record Order(String id, String customerId, long totalCents, OrderStatus status) {
        public Order withStatus(OrderStatus next) {
            return new Order(id, customerId, totalCents, next);
        }
    }

    /** Repository port: diễn đạt bằng ngôn ngữ domain, không lộ chi tiết SQL/ORM. */
    public interface OrderRepository {
        void save(Order order);

        Optional<Order> findById(String id);

        List<Order> findByCustomer(String customerId);
    }

    /** In-memory adapter thay cho database thật trong unit test. */
    public static final class InMemoryOrderRepository implements OrderRepository {

        private final Map<String, Order> rows = new LinkedHashMap<>();

        @Override
        public void save(Order order) {
            // SOLUTION-BEGIN throw Q6
            if (order == null || order.id() == null || order.id().isBlank()) {
                throw new IllegalArgumentException("Order và order.id() không được rỗng.");
            }
            rows.put(order.id(), order);
            // SOLUTION-END
        }

        @Override
        public Optional<Order> findById(String id) {
            // SOLUTION-BEGIN throw Q6
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("id không được rỗng.");
            }
            return Optional.ofNullable(rows.get(id));
            // SOLUTION-END
        }

        @Override
        public List<Order> findByCustomer(String customerId) {
            // SOLUTION-BEGIN throw Q6
            if (customerId == null || customerId.isBlank()) {
                throw new IllegalArgumentException("customerId không được rỗng.");
            }
            List<Order> matched = new ArrayList<>();
            for (Order order : rows.values()) {
                if (customerId.equals(order.customerId())) {
                    matched.add(order);
                }
            }
            return List.copyOf(matched);
            // SOLUTION-END
        }
    }

    /** High-level business policy: kiểm tra trạng thái trước khi huỷ đơn. */
    public static final class OrderCancellationService {

        private final OrderRepository repository;

        public OrderCancellationService(OrderRepository repository) {
            // SOLUTION-BEGIN throw Q6
            if (repository == null) {
                throw new IllegalArgumentException("OrderRepository không được null.");
            }
            this.repository = repository;
            // SOLUTION-END
        }

        public Order cancelOrder(String orderId) {
            // SOLUTION-BEGIN throw Q6
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("orderId không được rỗng.");
            }
            Order order = repository.findById(orderId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn: " + orderId));
            if (order.status() == OrderStatus.SHIPPED) {
                throw new IllegalStateException("Không thể huỷ đơn đã giao: " + orderId);
            }
            if (order.status() == OrderStatus.CANCELLED) {
                return order;
            }
            Order cancelled = order.withStatus(OrderStatus.CANCELLED);
            repository.save(cancelled);
            return cancelled;
            // SOLUTION-END
        }
    }

    // Q4 — OrderRepository nên đặt ở layer nào trong Clean Architecture?
    static final Layer Q4_REPOSITORY_INTERFACE_LAYER = Layer.DOMAIN_OR_APPLICATION; // SOLUTION-VALUE

    // Q5 — Khi chỉ có 1 implementation, interface có LUÔN cần thiết cho mọi class không?
    static final Boolean Q5_ONE_IMPL_ALWAYS_NEEDS_INTERFACE = false; // SOLUTION-VALUE
}

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * OrderRepository nằm ở layer DOMAIN_OR_APPLICATION vì nó mô tả nhu cầu lưu trữ của nghiệp vụ bằng
 * ngôn ngữ domain (Order, OrderStatus). Các implementation cụ thể như PostgresOrderRepository mới
 * nằm ở INFRASTRUCTURE và phụ thuộc ngược vào domain/application.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không luôn cần. Nếu class chỉ có một implementation nội bộ thuần logic (không I/O, không hệ ngoài),
 * tạo interface chỉ thêm indirection thừa. Tuy nhiên tại I/O boundary (như DB qua OrderRepository),
 * dù production chỉ có 1 bản Postgres, interface vẫn rất đáng giá để unit test cắm InMemoryOrderRepository.
 * SOLUTION-END
 */

/* ANSWER Q6:
 * SOLUTION-BEGIN
 * Nhờ DIP, OrderCancellationService nhận OrderRepository từ ngoài nên unit test chỉ cần truyền
 * InMemoryOrderRepository: chạy tức thì, không cần database, không cần rollback bảng. Khi cần kiểm
 * thử lỗi hạ tầng (như DB timeout lúc save), test chỉ cần truyền một stub ném RuntimeException.
 * SOLUTION-END
 */
