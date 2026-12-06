package phase04.d12_relationships;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.Hibernate;

/**
 * Quan hệ JPA — B12: API thêm/xóa child, owning side và kiểm chứng FK/cascade trên PostgreSQL.
 * <p>Nguồn: 04-database-persistence.md, mục 12. Cần trước: FK, lifecycle B11, owning/inverse side.
 * Bắt đầu: cài {@link Order#addItem(OrderItem)}, {@link Order#removeItem(OrderItem)} và
 * {@link #deleteOrderAndCountRemainingProducts(EntityManagerFactory, long)}; chạy
 * {@code Ex01_OrderMappingTest}.
 * Tra cứu: Jakarta Persistence 3.1 OneToMany/ManyToOne, orphanRemoval; Hibernate ORM 6.6 associations.
 * <p>Hợp đồng chi tiết cho domain helpers và cascade helper:
 * <ol>
 *   <li>{@link Order#addItem(OrderItem)}: validate {@code item != null}, {@code item.getProduct() != null},
 *       {@code item.getProduct().getId() != null && item.getProduct().getId() > 0}, và
 *       {@code quantity} trong {@code 1..1000}; vi phạm ném {@link IllegalArgumentException}.</li>
 *   <li>Idempotent nếu {@code item} đã thuộc {@code this}
 *       ({@code item.getOrder() != null && Hibernate.unproxy(item.getOrder()) == this} và đã có
 *       trong {@code items}) -> no-op.</li>
 *   <li>Từ chối reparent nếu {@code item.getOrder() != null && Hibernate.unproxy(item.getOrder()) != this}
 *       bằng {@link IllegalArgumentException}.</li>
 *   <li>Từ chối trùng {@code item.getProduct().getId()} trong cùng {@code Order} bằng
 *       {@link IllegalArgumentException} (luôn dùng getter {@code getProduct().getId()}, không đọc
 *       trực tiếp field để proxy lazy của Hibernate được khởi tạo đúng).</li>
 *   <li>Ghi nhận giá snapshot {@code item.unitPrice = item.getProduct().getPrice()} qua getter
 *       {@code getPrice()} và cập nhật owning side {@code item.order = this}, rồi thêm vào {@code items}.</li>
 *   <li>{@link Order#removeItem(OrderItem)}: validate {@code item != null},
 *       {@code item.getOrder() != null && Hibernate.unproxy(item.getOrder()) == this}, xóa khỏi
 *       {@code items} và đặt {@code item.order = null} để kích hoạt {@code orphanRemoval = true};
 *       nếu không thuộc order này thì ném {@link IllegalArgumentException}.</li>
 *   <li>{@link #deleteOrderAndCountRemainingProducts(EntityManagerFactory, long)}: validate
 *       {@code emf != null} và {@code orderId > 0} ({@link IllegalArgumentException}); trong
 *       transaction tìm {@code Order} theo {@code orderId} (không thấy ném
 *       {@link IllegalArgumentException}), gọi {@code em.remove(order)} và {@code commit()}; sau đó
 *       đếm số {@code OrderItem} còn lại của {@code orderId} và tổng số {@code Product} còn lại
 *       qua một {@link EntityManager} mới, trả về {@link DeletionCount}.</li>
 * </ol>
 * <p>
 * Q1 [DỰ ĐOÁN] Owning side quyết định điều gì khi lưu quan hệ?
 * Dự đoán {@link #Q1_INVERSE_ONLY_SETS_FK}: khi {@code Order.items} là {@code @OneToMany(mappedBy = "order")}
 * (inverse side) và code chỉ gọi {@code order.rawItemsForExperiment().add(item)} mà KHÔNG gán
 * {@code item.order = order}, tham chiếu owning FK {@code item.getOrder()} có tự được điền không?
 * <p>
 * Q2 [DỰ ĐOÁN] Vì sao chỉ đổi inverse side có thể không ghi FK như mong đợi?
 * Dự đoán {@link #Q2_INVERSE_ONLY_SQLSTATE}: khi chỉ thêm vào {@code order.rawItemsForExperiment()}
 * mà {@code item.order} vẫn {@code null}, gọi {@code em.persist(order); em.flush()} với
 * {@code hibernate.check_nullability = false} sẽ gửi {@code order_id = NULL} xuống PostgreSQL và
 * nhận {@code SQLSTATE} nào?
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] {@code CascadeType.REMOVE} và {@code orphanRemoval} có thể gây mất dữ liệu nào?
 * Dự đoán {@link #Q3_PRODUCTS_DELETED_ON_ORDER_REMOVE}: cài
 * {@link #deleteOrderAndCountRemainingProducts(EntityManagerFactory, long)} để chứng minh
 * {@code em.remove(order)} cascade xóa toàn bộ {@code OrderItem} con ({@code 0} dòng còn lại cho
 * order đó), trong khi bảng {@code products} dùng chung mất bao nhiêu hàng vì {@code OrderItem -> Product}
 * KHÔNG được đặt {@code CascadeType.REMOVE}?
 * <p>
 * Q4 [CODE] Khi nào child entity có lifecycle phụ thuộc parent?
 * Bắt đầu: cài {@link Order#removeItem(OrderItem)}; debug {@code q04}; xong khi child bị orphan
 * DELETE, product còn nguyên và FK đã ghi đúng.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao mapping hai chiều làm tăng độ phức tạp?
 * Bắt đầu: viết ANSWER Q5; xong khi nêu đồng bộ hai phía, mutation và vòng tham chiếu.
 */
public class Ex01_OrderMapping {
    static final Boolean Q1_INVERSE_ONLY_SETS_FK = null;
    static final String Q2_INVERSE_ONLY_SQLSTATE = null;
    static final Long Q3_PRODUCTS_DELETED_ON_ORDER_REMOVE = null;

    public record DeletionCount(long remainingOrderItemsForOrder, long remainingProducts) {}

    static DeletionCount deleteOrderAndCountRemainingProducts(EntityManagerFactory emf, long orderId) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    @Entity(name = "MappingCustomer") @Table(name = "customers") @Access(AccessType.FIELD)
    public static class Customer {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @Column(name = "name", nullable = false, unique = true, columnDefinition = "text") String name;
        protected Customer() {}
    }

    @Entity(name = "MappingProduct") @Table(name = "products") @Access(AccessType.FIELD)
    public static class Product {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @Column(name = "name", nullable = false, unique = true, columnDefinition = "text") String name;
        @Column(name = "price", nullable = false, precision = 19, scale = 2) BigDecimal price;
        @Column(name = "stock", nullable = false) int stock;
        protected Product() {}
        public Long getId() { return id; }
        public BigDecimal getPrice() { return price; }
    }

    @Entity(name = "MappingOrder") @Table(name = "orders") @Access(AccessType.FIELD)
    public static class Order {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id", nullable = false) Customer customer;
        @Column(name = "status", nullable = false, columnDefinition = "text") String status = "NEW";
        @Column(name = "created_at", nullable = false) Instant createdAt;
        @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST, orphanRemoval = true)
        List<OrderItem> items = new ArrayList<>();
        protected Order() {}
        Order(Customer customer, Instant createdAt) { this.customer = customer; this.createdAt = createdAt; }
        public List<OrderItem> items() { return List.copyOf(items); }
        List<OrderItem> rawItemsForExperiment() { return items; }

        public void addItem(OrderItem item) {
            throw new UnsupportedOperationException("TODO B12");
        }

        public void removeItem(OrderItem item) {
            throw new UnsupportedOperationException("TODO Q4");
        }
    }

    @Entity(name = "MappingOrderItem")
    @Table(name = "order_items", uniqueConstraints = @UniqueConstraint(columnNames = {"order_id", "product_id"}))
    @Access(AccessType.FIELD)
    public static class OrderItem {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id", nullable = false) Order order;
        // Product is shared: deliberately no cascade REMOVE or orphanRemoval here.
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false) Product product;
        @Column(name = "quantity", nullable = false) int quantity;
        @Column(name = "unit_price", nullable = false, precision = 19, scale = 2) BigDecimal unitPrice;
        protected OrderItem() {}
        OrderItem(Product product, int quantity) {
            this.product = product;
            this.quantity = quantity;
        }
        public Long getId() { return id; }
        public Order getOrder() { return order; }
        public Product getProduct() { return product; }
        public int getQuantity() { return quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
