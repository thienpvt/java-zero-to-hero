package phase04.d11_entity_lifecycle;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;

/**
 * Vòng đời JPA — B11: tạo order, flush, commit, detach, merge và equality với generated ID.
 * <p>Nguồn: 04-database-persistence.md, mục 11. Cần trước: transaction JDBC, persistence context.
 * Bắt đầu: hoàn thành {@link #cancel}, {@link #mergeDetached}, {@link #observe} và
 * {@code equals}/{@code hashCode} trên {@link LifecycleOrder}; chạy {@code Ex01_EntityLifecycleTest}.
 * Tra cứu: Jakarta Persistence 3.1 EntityManager; Hibernate ORM 6.6 User Guide, flushing.
 * <p>Hợp đồng chi tiết của từng method:
 * <ul>
 *   <li>{@code cancel(em, id)}: validate {@code em != null} và {@code id > 0} (ném
 *       {@link IllegalArgumentException}); tìm {@link LifecycleOrder} bằng {@code em.find}, nếu
 *       {@code null} ném {@link IllegalArgumentException}; đổi {@code order.status = "CANCELLED"}
 *       trên entity managed để dirty checking tự sinh {@code UPDATE} khi flush/commit (không gọi
 *       {@code merge}).</li>
 *   <li>{@code mergeDetached(em, detached, newStatus)}: validate {@code em != null},
 *       {@code detached != null}, {@code detached.id != null}, {@code newStatus != null && !newStatus.isBlank()}
 *       (ném {@link IllegalArgumentException}); gọi {@code var managed = em.merge(detached)}, đặt
 *       {@code managed.status = newStatus} trên instance managed trả về và return {@code managed}
 *       (đối tượng {@code detached} truyền vào vẫn detached).</li>
 *   <li>{@code observe(emf, existingId)}: validate {@code emf != null} và {@code existingId > 0}
 *       (ném {@link IllegalArgumentException}); mở {@link EntityManager} và transaction:
 *       (1) tìm {@code original = em.find(LifecycleOrder.class, existingId)}, nếu {@code null} ném
 *       {@link IllegalArgumentException};
 *       (2) gọi {@code cancel(em, existingId)};
 *       (3) tạo {@code inserted = new LifecycleOrder(original.customerId, Instant.now())}, xác nhận
 *       {@code !em.contains(inserted)}, gọi {@code em.persist(inserted)}, ghi nhận
 *       {@code managedBeforeFlush = em.contains(inserted)}, rồi {@code em.flush()};
 *       (4) mở {@link EntityManager} độc lập thứ hai kiểm tra
 *       {@code rowVisibleBeforeCommit = independent.find(LifecycleOrder.class, inserted.id) != null}
 *       (phải là {@code false} dưới PostgreSQL {@code READ COMMITTED});
 *       (5) {@code tx.commit()} rồi mở {@link EntityManager} độc lập xác nhận {@code inserted} đã
 *       thấy được và {@code existingId} có status {@code "CANCELLED"};
 *       (6) gọi {@code em.detach(original)}, sửa {@code original.status = "NEW"} ngoài transaction,
 *       xác nhận qua {@link EntityManager} độc lập rằng DB vẫn là {@code "CANCELLED"};
 *       (7) mở transaction mới, gọi {@code returned = mergeDetached(em, original, "NEW")}, ghi nhận
 *       {@code mergeReturnedManaged = em.contains(returned) && returned != original && !em.contains(original)}
 *       và {@code tx.commit()};
 *       (8) mở transaction mới, gọi {@code em.remove(inserted)}, xác nhận {@code !em.contains(inserted)},
 *       {@code em.flush()}, {@code tx.commit()}, kiểm tra qua {@link EntityManager} độc lập rằng
 *       {@code inserted} đã bị xóa;
 *       (9) luôn rollback trong {@code finally} nếu {@code tx.isActive()}; trả về
 *       {@link LifecycleObservation}.</li>
 * </ul>
 * <p>
 * Q1 [DỰ ĐOÁN] {@code flush} khác commit thế nào?
 * Dự đoán {@link #Q1_FLUSHED_ROW_VISIBLE_BEFORE_COMMIT}: sau {@code em.persist(newOrder)} và
 * {@code em.flush()} trong transaction chưa commit, {@link EntityManager} độc lập khác dưới
 * PostgreSQL {@code READ COMMITTED} có thấy hàng mới không?
 * <p>
 * Q2 [CODE] Dirty checking xảy ra khi nào?
 * Bắt đầu: cài {@link #cancel}; debug {@code q02}; xong khi entity managed đổi status được ghi khi
 * flush/commit mà không gọi {@code merge}.
 * <p>
 * Q3 [CODE] Vì sao giá trị trả về từ {@code merge} cần được dùng đúng?
 * Bắt đầu: cài {@link #mergeDetached} và {@link #observe}; debug {@code q03}; xong khi kiểm tra
 * instance trả về là managed còn tham số truyền vào vẫn detached.
 * <p>
 * Q4 [DỰ ĐOÁN] Entity detached thay đổi có tự persist không?
 * Dự đoán {@link #Q4_DETACHED_MUTATION_PERSISTS_ON_COMMIT}: nếu gọi {@code em.detach(order)}, đổi
 * {@code order.status = "CANCELLED"} rồi {@code tx.commit()} mà KHÔNG gọi {@code merge}, dữ liệu
 * trong DB có thay đổi thành {@code "CANCELLED"} không?
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Generated ID làm equals/hashCode khó ở điểm nào?
 * Dự đoán {@link #Q5_BROKEN_SET_CONTAINS_AFTER_PERSIST}: với {@link BrokenIdEqualsOrder} dùng
 * {@code Objects.hashCode(id)} (khởi đầu {@code null} trước {@code persist()}, có giá trị sau
 * {@code GenerationType.IDENTITY}), {@code set.contains(broken)} ngay SAU {@code em.persist(broken)}
 * trả về gì? Và cài {@code equals}/{@code hashCode} an toàn JPA trên {@link LifecycleOrder}
 * ({@code this == o || (id != null && o instanceof LifecycleOrder other && id.equals(other.id))}
 * cùng {@code hashCode()} hằng theo class) để {@code set.contains(safe)} luôn {@code true} cả trước
 * và sau {@code persist()}.
 */
public class Ex01_EntityLifecycle {
    static final Boolean Q1_FLUSHED_ROW_VISIBLE_BEFORE_COMMIT = null;
    static final Boolean Q4_DETACHED_MUTATION_PERSISTS_ON_COMMIT = null;
    static final Boolean Q5_BROKEN_SET_CONTAINS_AFTER_PERSIST = null;

    public record LifecycleObservation(boolean managedBeforeFlush, boolean rowVisibleBeforeCommit,
                                       boolean mergeReturnedManaged) {}

    static LifecycleObservation observe(EntityManagerFactory emf, long existingId) {
        throw new UnsupportedOperationException("TODO B11");
    }

    static void cancel(EntityManager em, long id) {
        throw new UnsupportedOperationException("TODO Q2");
    }

    static LifecycleOrder mergeDetached(EntityManager em, LifecycleOrder detached, String newStatus) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    @Entity(name = "LifecycleOrder") @Table(name = "orders") @Access(AccessType.FIELD)
    public static class LifecycleOrder {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @Column(name = "customer_id", nullable = false) long customerId;
        @Column(name = "status", nullable = false, columnDefinition = "text") String status = "NEW";
        @Column(name = "created_at", nullable = false) Instant createdAt;
        protected LifecycleOrder() {}
        LifecycleOrder(long customerId, Instant createdAt) { this.customerId = customerId; this.createdAt = createdAt; }

        @Override
        public boolean equals(Object o) {
            throw new UnsupportedOperationException("TODO Q5");
        }

        @Override
        public int hashCode() {
            throw new UnsupportedOperationException("TODO Q5");
        }
    }

    // Provided deliberately broken entity to demonstrate HashSet corruption with IDENTITY IDs.
    @Entity(name = "BrokenIdEqualsOrder") @Table(name = "orders") @Access(AccessType.FIELD)
    public static class BrokenIdEqualsOrder {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id") Long id;
        @Column(name = "customer_id", nullable = false) long customerId;
        @Column(name = "status", nullable = false, columnDefinition = "text") String status = "NEW";
        @Column(name = "created_at", nullable = false) Instant createdAt;
        protected BrokenIdEqualsOrder() {}
        BrokenIdEqualsOrder(long customerId, Instant createdAt) { this.customerId = customerId; this.createdAt = createdAt; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BrokenIdEqualsOrder other)) return false;
            return Objects.equals(id, other.id);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(id);
        }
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
