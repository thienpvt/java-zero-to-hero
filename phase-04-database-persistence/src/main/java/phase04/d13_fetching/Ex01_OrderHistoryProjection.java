package phase04.d13_fetching;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Projection — B13: lịch sử order gồm customer, items, product name, phân trang tại DB.
 * <p>Nguồn: 04-database-persistence.md, mục 13. Cần trước: JOIN, pagination B6, lifecycle B11.
 * Bắt đầu: cài {@link #loadPageNaiveNPlusOne} và {@link #page}; chạy
 * {@code Ex01_OrderHistoryProjectionTest} để đối chiếu số {@code SELECT} qua {@code StatementInspector}.
 * Tra cứu: Hibernate ORM 6.6 HQL projections/pagination; Jakarta Persistence 3.1 Tuple.
 * <p>Hợp đồng chi tiết của từng method:
 * <ul>
 *   <li>{@code page(em, customerId, page, size)}: validate {@code em != null}, {@code customerId > 0},
 *       {@code page >= 0}, {@code size} trong {@code 1..100}, và {@code (long) page * size <= Integer.MAX_VALUE}
 *       (vi phạm ném {@link IllegalArgumentException}). Thực hiện truy vấn hai bước:
 *       (1) truy vấn {@link Tuple} lấy {@code o.id}, {@code o.createdAt}, {@code c.name} lọc theo
 *       {@code c.id = :customerId}, sắp xếp ổn định {@code o.createdAt ASC, o.id ASC}, phân trang DB
 *       bằng {@code setFirstResult((int) offset).setMaxResults(size)}; nếu rỗng trả ngay {@code List.of()};
 *       (2) truy vấn {@link Tuple} lấy {@code i.order.id}, {@code p.name}, {@code i.quantity},
 *       {@code i.unitPrice} từ {@code HistoryOrderItem i join i.product p} với
 *       {@code i.order.id in :ids}, sắp xếp ổn định {@code i.order.id ASC, i.id ASC} (tổng tối đa
 *       {@code 2} câu {@code SELECT} dù {@code size} bằng bao nhiêu). Giá phải lấy từ snapshot
 *       {@code OrderItem.unitPrice}. Trả về danh sách bất biến {@code List.copyOf} gồm các
 *       {@link OrderSummary} có {@code items} cũng là {@code List.copyOf}.</li>
 *   <li>{@code loadPageNaiveNPlusOne(em, customerId, limit)}: validate {@code em != null},
 *       {@code customerId > 0}, {@code limit} trong {@code 1..100} ({@link IllegalArgumentException});
 *       chạy 1 query {@code select o from HistoryOrder o join fetch o.customer where o.customer.id = :customerId order by o.createdAt, o.id}
 *       với {@code setMaxResults(limit)}, rồi duyệt vòng lặp truy cập lazy {@code order.getItems()} và
 *       {@code item.getProduct().getName()} (dùng getter để khởi tạo lazy proxy của Hibernate) sang
 *       {@link OrderSummary} bất biến.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN + CODE] N+1 thường hình thành qua chuỗi truy vấn nào?
 * Cài {@link #loadPageNaiveNPlusOne} và dự đoán {@link #Q1_NAIVE_SELECT_COUNT_FOR_FOUR_ORDERS}:
 * trong một {@link EntityManager} mới với {@code 4} order, mỗi order có {@code 1} item trỏ tới
 * {@code 1} product riêng chưa có trong L1 cache, {@code loadPageNaiveNPlusOne(em, customerId, 4)}
 * phát ra chính xác bao nhiêu câu {@code SELECT} (1 query order+customer + 4 query items + 4 query product)?
 * <p>
 * Q2 [TỰ TRẢ LỜI] Vì sao đổi mọi quan hệ sang EAGER không phải cách sửa tổng quát?
 * Bắt đầu: viết ANSWER Q2; xong khi nêu overfetch và secondary SELECT còn có thể xảy ra.
 * <p>
 * Q3 [DỰ ĐOÁN] Fetch join nhiều collection có thể gây vấn đề gì?
 * Dự đoán {@link #Q3_COLLECTION_JOIN_FETCH_EMITS_SQL_LIMIT}: khi kết hợp {@code JOIN FETCH o.items}
 * với {@code setFirstResult(0).setMaxResults(2)} trên Hibernate 6, SQL gửi xuống PostgreSQL có chứa
 * {@code LIMIT} / {@code FETCH FIRST} không (hay Hibernate phải bỏ {@code LIMIT} và kéo hết dòng về
 * bộ nhớ với cảnh báo {@code HHH90003004})?
 * <p>
 * Q4 [TỰ TRẢ LỜI] Khi nào projection hiệu quả hơn tải entity đầy đủ?
 * Bắt đầu: viết ANSWER Q4; xong khi nêu read-only shape và dữ liệu cần cho màn hình.
 * <p>
 * Q5 [CODE] Bằng chứng nào chứng minh N+1 đã được loại bỏ?
 * Bắt đầu: cài {@link #page}; chạy {@code q05} với {@code 3} rồi {@code 12} orders và {@code size=12},
 * xác minh kết quả đầy đủ giống nhau và số {@code SELECT} bị chặn tối đa {@code 2}.
 */
public class Ex01_OrderHistoryProjection {
    static final Integer Q1_NAIVE_SELECT_COUNT_FOR_FOUR_ORDERS = null;
    static final Boolean Q3_COLLECTION_JOIN_FETCH_EMITS_SQL_LIMIT = null;

    public record OrderSummary(long orderId, Instant createdAt, String customerName, List<ItemSummary> items) {
        public OrderSummary { items = List.copyOf(items); }
    }

    public record ItemSummary(String productName, int quantity, BigDecimal unitPrice) {}

    static List<OrderSummary> loadPageNaiveNPlusOne(EntityManager em, long customerId, int limit) {
        throw new UnsupportedOperationException("TODO Q1");
    }

    static List<OrderSummary> page(EntityManager em, long customerId, int page, int size) {
        throw new UnsupportedOperationException("TODO Q5");
    }

    @Entity(name = "HistoryCustomer") @Table(name = "customers") @Access(AccessType.FIELD)
    public static class Customer {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @Column(name = "name", nullable = false, unique = true, columnDefinition = "text") String name;
        protected Customer() {}
        public Long getId() { return id; }
        public String getName() { return name; }
    }

    @Entity(name = "HistoryProduct") @Table(name = "products") @Access(AccessType.FIELD)
    public static class Product {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @Column(name = "name", nullable = false, unique = true, columnDefinition = "text") String name;
        @Column(name = "price", nullable = false, precision = 19, scale = 2) BigDecimal price;
        @Column(name = "stock", nullable = false) int stock;
        protected Product() {}
        public Long getId() { return id; }
        public String getName() { return name; }
    }

    @Entity(name = "HistoryOrder") @Table(name = "orders") @Access(AccessType.FIELD)
    public static class Order {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id", nullable = false) Customer customer;
        @Column(name = "status", nullable = false, columnDefinition = "text") String status;
        @Column(name = "created_at", nullable = false) Instant createdAt;
        @OneToMany(mappedBy = "order", fetch = FetchType.LAZY) @OrderBy("id ASC")
        List<OrderItem> items = new ArrayList<>();
        protected Order() {}
        public Long getId() { return id; }
        public Customer getCustomer() { return customer; }
        public Instant getCreatedAt() { return createdAt; }
        public List<OrderItem> getItems() { return items; }
    }

    @Entity(name = "HistoryOrderItem")
    @Table(name = "order_items", uniqueConstraints = @UniqueConstraint(columnNames = {"order_id", "product_id"}))
    @Access(AccessType.FIELD)
    public static class OrderItem {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id", nullable = false) Order order;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false) Product product;
        @Column(name = "quantity", nullable = false) int quantity;
        @Column(name = "unit_price", nullable = false, precision = 19, scale = 2) BigDecimal unitPrice;
        protected OrderItem() {}
        public Long getId() { return id; }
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
