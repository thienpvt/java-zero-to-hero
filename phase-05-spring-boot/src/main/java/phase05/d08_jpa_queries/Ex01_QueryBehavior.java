package phase05.d08_jpa_queries;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.SessionFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * <h2>Chủ đề 8 — Spring Data JPA và hành vi query</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §8, Q1–Q5, B08. Tiên quyết: JPA, SQL, PostgreSQL.</p>
 * <p>B08: mở {@code OrderQueries} và {@code OrderController}, hoàn thiện vùng B08; điền hai hằng số dự đoán
 * {@code VISIBLE_BEFORE_COMMIT} và {@code Q3_COLLECTION_FETCH_JOIN_SAFE_FOR_SQL_LIMIT}; chạy {@code Ex01_QueryBehaviorTest}.
 * Fixture/mapping có sẵn, không có OSIV; từng lần đọc đóng session trước khi trả DTO.
 * Debugger xem SQL trong {@code StatementInspector}, không đếm repository call.</p>
 * <p>Contract cần đạt cho B08:</p>
 * <ul>
 *   <li>{@code naiveOrderPage(subject)}: minh họa lỗi {@code 1 + N} ({@code 4} lệnh {@code SELECT} trên fixture 3 đơn hàng):
 *   1 query lấy {@code orders} join {@code customers} theo {@code c.subject = :subject} sắp theo {@code o.created_at, o.id},
 *   rồi truy cập lazy {@code o.items} cho từng đơn trước khi đóng session.</li>
 *   <li>{@code orderPage(subject, page, size)}: kiểm tra {@code subject} không null/blank, {@code page >= 0},
 *   {@code size} trong {@code 1..100} (vi phạm ném {@code IllegalArgumentException}); dùng offset chống tràn {@code (long) page * size};
 *   thực thi tối đa {@code 3} lệnh {@code SELECT} (1 query trang {@code orders} với {@code LIMIT/OFFSET} sắp theo {@code o.created_at, o.id},
 *   1 query {@code count(*)} theo owner, và 1 query {@code order_items WHERE order_id IN (:ids) ORDER BY order_id, id} khi trang không rỗng);
 *   tính {@code totalPages = (int) ((total + size - 1) / size)} và đóng {@code Session} trước khi trả {@code PageResponse<OrderResponse>}.</li>
 *   <li>{@code OrderController.page(page, size)} ({@code GET /api/orders}): kiểm tra {@code SecurityContextHolder.getContext().getAuthentication()}
 *   đã xác thực và có authority {@code "SCOPE_orders.read"} (thiếu thì ném {@code AccessDeniedException}),
 *   rồi gọi {@code queries.orderPage(authentication.getName(), page, size)}.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] {@code save} khác commit như thế nào?
 * <p>Điền {@code VISIBLE_BEFORE_COMMIT}, mở test Q1 trong IntelliJ, dự đoán số row connection khác thấy sau persist/flush;
 * đọc {@code EntityManager.flush} Javadoc. Hoàn thành: dự đoán và bằng chứng trước/sau commit khớp.</p>
 * <p>
 * Q2 [CODE] Vì sao test chỉ đếm repository call chưa đủ để phát hiện N+1?
 * <p>Mở {@code naiveOrderPage}, đọc Hibernate fetching guide; breakpoint khi truy cập items.
 * Hoàn thành: inspector đo N+1 thật, còn projection B08 có tối đa 3 SELECT hữu hạn.</p>
 * <p>
 * Q3 [TỰ TRẢ LỜI] Collection fetch join ảnh hưởng pagination ra sao?
 * <p>Điền {@code Q3_COLLECTION_FETCH_JOIN_SAFE_FOR_SQL_LIMIT}, mở ANSWER Q3, đọc Hibernate pagination/fetch join warning; xem LIMIT tại DB.
 * Hoàn thành: giải thích row nhân lên và paging trong memory, phân biệt với B08 tách query parent/items.</p>
 * <p>
 * Q4 [THÍ NGHIỆM] Vì sao map entity sang DTO sau khi persistence context đóng cần query/fetch plan rõ?
 * <p>Chạy smoke Q4, debugger duyệt DTO sau {@code session.close}; đọc {@code LazyInitializationException}.
 * Hoàn thành: ghi quan sát vào ANSWER Q4; không dùng thời gian làm assertion.</p>
 * <p>
 * Q5 [CODE] Khi nào projection hiệu quả hơn load entity graph đầy đủ?
 * <p>Mở {@code orderPage}, đọc Hibernate native projection; chỉ tải cột DTO cần.
 * Hoàn thành: owner predicate trước LIMIT, thứ tự created_at/id, size 1–100, DTO tách session.</p>
 */
public final class Ex01_QueryBehavior {
    private Ex01_QueryBehavior() {}
    public static final Integer VISIBLE_BEFORE_COMMIT = 0; // SOLUTION-VALUE
    public static final Boolean Q3_COLLECTION_FETCH_JOIN_SAFE_FOR_SQL_LIMIT = false; // SOLUTION-VALUE

    // Provided topic-local mapping and DTO shape; no entity/component scans across sibling labs.
    @Entity(name = "QueryOrder") @Table(name = "orders")
    public static class OrderEntity {
        @Id public Long id;
        @Column(name = "customer_id", nullable = false) public long customerId;
        @Column(nullable = false, length = 20) public String status = "NEW";
        @Column(nullable = false, length = 3) public String currency = "USD";
        @Column(nullable = false, precision = 19, scale = 2) public BigDecimal total = BigDecimal.ONE;
        @Column(name = "created_at", nullable = false) public Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        @OneToMany(mappedBy = "order", fetch = FetchType.LAZY) public List<ItemEntity> items = new ArrayList<>();
        public OrderEntity() {}
        public OrderEntity(long id, long customerId) { this.id = id; this.customerId = customerId; }
    }
    @Entity(name = "QueryItem") @Table(name = "order_items")
    public static class ItemEntity {
        @Id public Long id;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "order_id", nullable = false) public OrderEntity order;
        @Column(name = "product_id", nullable = false) public long productId;
        @Column(nullable = false) public int quantity;
        @Column(name = "unit_price", nullable = false, precision = 19, scale = 2) public BigDecimal unitPrice;
        public ItemEntity() {}
    }
    public record OrderItemResponse(long productId, int quantity, BigDecimal unitPrice) {}
    public record OrderResponse(long id, String status, String currency, BigDecimal total,
            List<OrderItemResponse> items, Instant createdAt) {}
    public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {}

    public static class OrderQueries {
        private final SessionFactory sessions;
        public OrderQueries(SessionFactory sessions) { this.sessions = sessions; }
        public List<OrderResponse> naiveOrderPage(String subject) {
            // SOLUTION-BEGIN throw B08
            try (var session = sessions.openSession()) {
                // ponytail: deliberate N+1 comparison only; production list uses orderPage projection.
                return session.createNativeQuery("select o.* from orders o join customers c on c.id=o.customer_id "
                        + "where c.subject=:subject order by o.created_at,o.id", OrderEntity.class)
                        .setParameter("subject", subject).getResultList().stream()
                        .map(o -> new OrderResponse(o.id, o.status, o.currency, o.total,
                                o.items.stream().map(i -> new OrderItemResponse(i.productId, i.quantity, i.unitPrice)).toList(),
                                o.createdAt)).toList();
            }
            // SOLUTION-END
        }
        public PageResponse<OrderResponse> orderPage(String subject, int page, int size) {
            // SOLUTION-BEGIN throw B08
            if (subject == null || subject.isBlank() || page < 0 || size < 1 || size > 100)
                throw new IllegalArgumentException("subject/page/size");
            try (var session = sessions.openSession()) {
                var rows = session.createNativeQuery("""
                        select o.id,o.status,o.currency,o.total,o.created_at from orders o
                        join customers c on c.id=o.customer_id where c.subject=:subject
                        order by o.created_at,o.id limit :size offset :offset
                        """, Object[].class).setParameter("subject", subject).setParameter("size", size)
                        .setParameter("offset", (long) page * size).getResultList();
                long total = session.createNativeQuery("select count(*) from orders o join customers c "
                        + "on c.id=o.customer_id where c.subject=:subject", Long.class)
                        .setParameter("subject", subject).getSingleResult();
                var items = new java.util.HashMap<Long, List<OrderItemResponse>>();
                if (!rows.isEmpty()) {
                    var ids = rows.stream().map(row -> ((Number) row[0]).longValue()).toList();
                    var lines = session.createNativeQuery("select order_id,product_id,quantity,unit_price "
                            + "from order_items where order_id in (:ids) order by order_id,id", Object[].class)
                            .setParameterList("ids", ids).getResultList();
                    for (var line : lines) items.computeIfAbsent(((Number) line[0]).longValue(), id -> new ArrayList<>())
                            .add(new OrderItemResponse(((Number) line[1]).longValue(), ((Number) line[2]).intValue(), (BigDecimal) line[3]));
                }
                var result = rows.stream().map(row -> {
                    long id = ((Number) row[0]).longValue();
                    Instant created = row[4] instanceof Instant instant ? instant : ((java.time.OffsetDateTime) row[4]).toInstant();
                    return new OrderResponse(id, (String) row[1], (String) row[2], (BigDecimal) row[3],
                            List.copyOf(items.getOrDefault(id, List.of())), created);
                }).toList();
                return new PageResponse<>(result, page, size, total, (int) ((total + size - 1) / size));
            }
            // SOLUTION-END
        }
    }

    @RestController
    public static class OrderController {
        private final OrderQueries queries;
        public OrderController(OrderQueries queries) { this.queries = queries; }
        @GetMapping("/api/orders")
        public PageResponse<OrderResponse> page(@RequestParam(defaultValue = "0") int page,
                @RequestParam(defaultValue = "20") int size) {
            // SOLUTION-BEGIN throw B08
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()
                    || authentication.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("SCOPE_orders.read")))
                throw new AccessDeniedException("orders.read required");
            return queries.orderPage(authentication.getName(), page, size);
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * save/persist đưa entity vào persistence context; flush gửi SQL nhưng chưa commit.
 * Connection độc lập không thấy row chưa commit ở READ COMMITTED; commit mới công bố dữ liệu.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Một repository call có thể tải danh sách rồi phát thêm SELECT khi duyệt mỗi lazy collection.
 * StatementInspector đo SQL thực thi: fixture ba order gây bốn SELECT ở nhánh naive,
 * projection dùng ba SELECT cho page, item và total, không tăng theo số order trên trang.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Collection join nhân số row của parent. LIMIT trên row join có thể cắt thiếu collection;
 * Hibernate có thể paging trong memory. B08 page parent tại DB rồi tải items bằng ID trang.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Lazy relation chưa tải không truy cập được sau session.close; OSIV che mất query boundary.
 * DTO B08 được dựng đủ bên trong session và không còn giữ entity/proxy khi trả về caller.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Read-only list chỉ cần vài cột và item snapshot nên projection tránh dirty checking/graph thừa.
 * Graph phù hợp khi use case cần hành vi entity; projection không thay thế mọi query.
 * SOLUTION-END
 */
