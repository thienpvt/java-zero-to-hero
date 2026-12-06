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
    static final Integer Q1_NAIVE_SELECT_COUNT_FOR_FOUR_ORDERS = 9; // SOLUTION-VALUE
    static final Boolean Q3_COLLECTION_JOIN_FETCH_EMITS_SQL_LIMIT = false; // SOLUTION-VALUE

    public record OrderSummary(long orderId, Instant createdAt, String customerName, List<ItemSummary> items) {
        public OrderSummary { items = List.copyOf(items); }
    }

    public record ItemSummary(String productName, int quantity, BigDecimal unitPrice) {}

    static List<OrderSummary> loadPageNaiveNPlusOne(EntityManager em, long customerId, int limit) {
        // SOLUTION-BEGIN throw Q1
        if (em == null || customerId <= 0 || limit < 1 || limit > 100)
            throw new IllegalArgumentException("EntityManager/owner/limit không hợp lệ");
        var orders = em.createQuery("""
                select o from HistoryOrder o join fetch o.customer
                where o.customer.id = :customerId order by o.createdAt, o.id
                """, Order.class)
                .setParameter("customerId", customerId)
                .setMaxResults(limit)
                .getResultList();
        var result = new ArrayList<OrderSummary>();
        for (var order : orders) {
            var itemSummaries = new ArrayList<ItemSummary>();
            for (var item : order.getItems()) {
                itemSummaries.add(new ItemSummary(
                        item.getProduct().getName(), item.getQuantity(), item.getUnitPrice()));
            }
            result.add(new OrderSummary(
                    order.getId(), order.getCreatedAt(), order.getCustomer().getName(), itemSummaries));
        }
        return List.copyOf(result);
        // SOLUTION-END
    }

    static List<OrderSummary> page(EntityManager em, long customerId, int page, int size) {
        // SOLUTION-BEGIN throw Q5
        if (em == null || customerId <= 0 || page < 0 || size < 1 || size > 100)
            throw new IllegalArgumentException("EntityManager/owner/page/size không hợp lệ");
        long offset = (long) page * size;
        if (offset > Integer.MAX_VALUE) throw new IllegalArgumentException("Page offset quá lớn");
        var parents = em.createQuery("""
                select o.id as id, o.createdAt as createdAt, c.name as customerName
                from HistoryOrder o join o.customer c
                where c.id = :customerId order by o.createdAt, o.id
                """, Tuple.class).setParameter("customerId", customerId)
                .setFirstResult((int) offset).setMaxResults(size).getResultList();
        if (parents.isEmpty()) return List.of();
        var itemsByOrder = new LinkedHashMap<Long, List<ItemSummary>>();
        for (var parent : parents) itemsByOrder.put(parent.get("id", Long.class), new ArrayList<>());
        var items = em.createQuery("""
                select i.order.id as orderId, p.name as productName, i.quantity as quantity, i.unitPrice as unitPrice
                from HistoryOrderItem i join i.product p
                where i.order.id in :ids order by i.order.id, i.id
                """, Tuple.class).setParameter("ids", itemsByOrder.keySet()).getResultList();
        for (var item : items) {
            itemsByOrder.get(item.get("orderId", Long.class)).add(new ItemSummary(
                    item.get("productName", String.class),
                    item.get("quantity", Integer.class),
                    item.get("unitPrice", BigDecimal.class)));
        }
        var result = new ArrayList<OrderSummary>();
        for (var parent : parents) {
            long id = parent.get("id", Long.class);
            result.add(new OrderSummary(id, parent.get("createdAt", Instant.class),
                    parent.get("customerName", String.class), itemsByOrder.get(id)));
        }
        return List.copyOf(result);
        // SOLUTION-END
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
 * SOLUTION-BEGIN
 * Một SELECT lấy danh sách orders (kèm customer), rồi vòng lặp truy cập lazy order.items phát 4
 * SELECT theo order_id và item.product phát thêm 4 SELECT theo từng product chưa có trong L1 cache
 * -> 1 + 4 + 4 = 9 SELECT cho 4 orders (so với chỉ 2 SELECT ở page()).
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * EAGER buộc tải dữ liệu không cần, vẫn có thể phát secondary SELECT thay vì một JOIN duy nhất,
 * tốn bộ nhớ/băng thông và áp dụng cứng cho mọi use case. Hãy giữ LAZY mặc định và chọn projection
 * hoặc fetch plan riêng cho từng truy vấn.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Nhiều collection tạo tích số hàng (Cartesian product), nhân bản parent và có thể gây
 * MultipleBagFetchException. Kết hợp JOIN FETCH collection với setFirstResult/setMaxResults khiến
 * Hibernate không đặt được SQL LIMIT/OFFSET an toàn nên bỏ LIMIT (false, cảnh báo HHH90003004) và
 * tải toàn bộ hàng vào JVM memory để cắt trang. Giải pháp đúng là tách 2 bước: phân trang ID parent
 * ở DB trước, rồi query items theo IN :ids.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Màn hình read-only chỉ cần vài cột và không sửa entity: projection tránh tải toàn entity graph
 * lẫn snapshot dirty checking. DTO giữ giá snapshot order_items.unit_price, không lấy giá hiện tại.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Đếm SQL thực tế qua Hibernate StatementInspector sau khi seed với EntityManager mới: từ 3 lên 12
 * orders (page size=12), phương pháp hai bước giữ cố định 2 SELECT (1 lấy trang orders + 1 lấy items),
 * không tăng theo số lượng order. Không suy luận từ latency hay mock repository.
 * SOLUTION-END
 */
