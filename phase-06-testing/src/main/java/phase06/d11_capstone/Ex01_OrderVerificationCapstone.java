package phase06.d11_capstone;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.flywaydb.core.api.output.MigrateResult;

/**
 * Capstone — Kiểm thử toàn diện Coupon và Order Reservation theo Testing Pyramid
 *
 * <p>Nguồn: 06-testing.md, mục 11 (Capstone), bước B1–B5.
 * Cần làm trước: d01–d10.
 * Cách làm: hoàn thiện lần lượt B1–B5 và các khối ANSWER B1–B5; chạy {@code Ex01_OrderVerificationCapstoneTest}
 * (yêu cầu Docker + PostgreSQL 18).
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code B1 — PricingPolicy.calculateDiscountedTotal(long unitPriceCents, int quantity, Coupon coupon, Clock clock)}:
 *       <ul>
 *         <li>Validate {@code unitPriceCents >= 0}, {@code 1 <= quantity <= 100}, {@code clock != null}
 *             (sai ném {@link IllegalArgumentException}).</li>
 *         <li>{@code subtotal = Math.multiplyExact(unitPriceCents, (long) quantity)}.</li>
 *         <li>Nếu {@code coupon == null}, trả về {@code subtotal}.</li>
 *         <li>Nếu {@code coupon != null}: validate {@code 1 <= coupon.percentOff() <= 90}, {@code coupon.minOrderCents() >= 0};
 *             nếu {@code clock.instant().isAfter(coupon.expiresAt())} ném {@link ExpiredCouponException};
 *             nếu {@code subtotal < coupon.minOrderCents()} ném {@link CouponMinimumNotMetException};
 *             tính {@code discount = (subtotal * coupon.percentOff()) / 100} và trả {@code subtotal - discount}.</li>
 *       </ul>
 *   </li>
 *   <li>{@code B2 — ReservationApplicationService(ReservationStore store, NotificationPort notifier, Clock clock)}:
 *       <ul>
 *         <li>{@code reserve(ReserveCommand cmd)}: validate {@code cmd != null}, {@code cmd.idempotencyKey()} non-blank,
 *             {@code cmd.productId() > 0}.</li>
 *         <li>Nếu {@code store.findByIdempotencyKey(cmd.idempotencyKey())} đã tồn tại -> trả lại kết quả với
 *             {@code alreadyProcessed = true} và KHÔNG gọi {@code notifier.notifyReserved(...)}.</li>
 *         <li>Ngược lại: đọc {@code unitPriceCents} qua {@code store.findProductPriceCents(cmd.productId())}
 *             (không thấy ném {@link ProductNotFoundException}), tính {@code totalCents} bằng {@link PricingPolicy},
 *             lưu qua {@code store.reserveAtomically(...)}, gọi {@code notifier.notifyReserved(...)}:
 *             nếu {@code notifier} ném {@link RuntimeException}, vẫn giữ reservation đã lưu và trả về
 *             {@code notificationDelivered = false} thay vì đánh mất kết quả đặt giữ hàng.</li>
 *       </ul>
 *   </li>
 *   <li>{@code B3 — migrateCapstoneSchema(DataSource ds)} và {@code PostgresReservationRepository(DataSource ds, Clock clock)}:
 *       <ul>
 *         <li>Flyway V1 tạo hai bảng {@code products} ({@code stock >= 0}) và {@code reservations}
 *             ({@code idempotency_key UNIQUE}, {@code quantity BETWEEN 1 AND 100}, {@code total_cents >= 0}, {@code created_at TIMESTAMPTZ}).</li>
 *         <li>{@code PostgresReservationRepository.reserve(long productId, int quantity, String idempotencyKey, Coupon coupon)}:
 *             chạy trong một transaction ({@code setAutoCommit(false)}): nếu {@code idempotencyKey} đã có trong DB thì
 *             trả về bản ghi cũ với {@code alreadyProcessed = true}; ngược lại khóa hàng product ({@code FOR UPDATE}),
 *             tính {@code totalCents} qua {@link PricingPolicy}, trừ kho có điều kiện {@code stock >= ?}
 *             (0 dòng ảnh hưởng -> rollback và ném {@link InsufficientStockException}), insert {@code reservations} và commit.</li>
 *       </ul>
 *   </li>
 *   <li>{@code B4 — Concurrency verification}: hai connection độc lập đồng thời gọi {@code PostgresReservationRepository.reserve}
 *       trên cùng một sản phẩm sao cho tổng nhu cầu vượt tồn kho; chứng minh chỉ số lượng hợp lệ thành công, bên thua ném
 *       {@link InsufficientStockException} và bảo toàn {@code initialStock == finalStock + reservedSum}.</li>
 *   <li>{@code B5 — resetCapstoneData(DataSource ds)} và {@code seedProduct(DataSource ds, String sku, long priceCents, int stock)}:
 *       <ul>
 *         <li>{@code resetCapstoneData}: chạy {@code TRUNCATE TABLE reservations, products RESTART IDENTITY CASCADE}.</li>
 *         <li>{@code seedProduct}: validate {@code sku} non-blank, {@code priceCents >= 0}, {@code stock >= 0};
 *             insert vào {@code products} và trả về {@code id} sinh tự động (bắt đầu từ {@code 1L} sau reset).</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * B1 [CODE + TỰ TRẢ LỜI] Cài đặt Functional Core {@code PricingPolicy.calculateDiscountedTotal} với {@code Clock} cố định và kiểm tra điểm biên.
 *   Kiểm chứng: chạy {@code b01_pricingPolicyUnitAndBoundaries} và viết {@code ANSWER B1}.
 * <p>
 * B2 [CODE + TỰ TRẢ LỜI] Cài đặt {@code ReservationApplicationService} bảo đảm idempotency và cô lập lỗi {@code NotificationPort}.
 *   Kiểm chứng: chạy {@code b02_applicationServiceIdempotencyAndNotificationIsolation} và viết {@code ANSWER B2}.
 * <p>
 * B3 [CODE + TỰ TRẢ LỜI] Cài đặt Flyway migration {@code migrateCapstoneSchema} và {@code PostgresReservationRepository.reserve} trên PostgreSQL 18 thật.
 *   Kiểm chứng: chạy {@code b03_postgresRepositoryPersistsAndIsIdempotent} và viết {@code ANSWER B3}.
 * <p>
 * B4 [CODE + TỰ TRẢ LỜI] Kiểm chứng 2 connection cạnh tranh tồn kho qua {@code CyclicBarrier} không bao giờ oversell.
 *   Kiểm chứng: chạy {@code b04_concurrentConnectionsNeverOversellStock} và viết {@code ANSWER B4}.
 * <p>
 * B5 [CODE + TỰ TRẢ LỜI] Cài đặt {@code resetCapstoneData} và {@code seedProduct} để mọi test chạy lặp lại theo thứ tự bất kỳ.
 *   Kiểm chứng: chạy {@code b05_resetCapstoneDataAllowsOrderIndependentRerun} và viết {@code ANSWER B5}.
 */
public final class Ex01_OrderVerificationCapstone {

    private Ex01_OrderVerificationCapstone() {
    }

    public record Coupon(String code, int percentOff, long minOrderCents, Instant expiresAt) {
        public Coupon {
            if (code == null || code.isBlank() || percentOff < 1 || percentOff > 90
                    || minOrderCents < 0 || expiresAt == null) {
                throw new IllegalArgumentException("Invalid coupon definition");
            }
        }
    }

    public record ReserveCommand(String idempotencyKey, long productId, int quantity, Coupon coupon) {
    }

    public record ReservationRecord(
            long reservationId,
            String idempotencyKey,
            long productId,
            int quantity,
            long totalCents,
            Instant createdAt,
            boolean alreadyProcessed,
            boolean notificationDelivered) {
    }

    public static final class ExpiredCouponException extends RuntimeException {
        public ExpiredCouponException(String code) {
            super("Coupon expired: " + code);
        }
    }

    public static final class CouponMinimumNotMetException extends RuntimeException {
        public CouponMinimumNotMetException(String code) {
            super("Order subtotal below minimum for coupon: " + code);
        }
    }

    public static final class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(long productId) {
            super("Product not found: " + productId);
        }
    }

    public static final class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(long productId, int requested) {
            super("Insufficient stock for product " + productId + ", requested=" + requested);
        }
    }

    public static final class PricingPolicy {
        private PricingPolicy() {
        }

        public static long calculateDiscountedTotal(
                long unitPriceCents, int quantity, Coupon coupon, Clock clock) {
            throw new UnsupportedOperationException("TODO B1");
        }
    }

    public interface ReservationStore {
        Optional<ReservationRecord> findByIdempotencyKey(String idempotencyKey);

        Optional<Long> findProductPriceCents(long productId);

        ReservationRecord reserveAtomically(
                String idempotencyKey, long productId, int quantity, long totalCents, Instant createdAt);
    }

    public interface NotificationPort {
        void notifyReserved(long reservationId, long productId, int quantity, long totalCents);
    }

    public static final class InMemoryReservationStore implements ReservationStore {
        private final Map<Long, Long> productPrices = new HashMap<>();
        private final Map<Long, Integer> productStocks = new HashMap<>();
        private final Map<String, ReservationRecord> byKey = new HashMap<>();
        private long nextId = 0;

        public void seedProduct(long id, long priceCents, int stock) {
            productPrices.put(id, priceCents);
            productStocks.put(id, stock);
        }

        @Override
        public Optional<ReservationRecord> findByIdempotencyKey(String idempotencyKey) {
            return Optional.ofNullable(byKey.get(idempotencyKey));
        }

        @Override
        public Optional<Long> findProductPriceCents(long productId) {
            return Optional.ofNullable(productPrices.get(productId));
        }

        @Override
        public ReservationRecord reserveAtomically(
                String idempotencyKey, long productId, int quantity, long totalCents, Instant createdAt) {
            ReservationRecord existing = byKey.get(idempotencyKey);
            if (existing != null) {
                return new ReservationRecord(
                        existing.reservationId(), existing.idempotencyKey(), existing.productId(),
                        existing.quantity(), existing.totalCents(), existing.createdAt(), true, false);
            }
            int currentStock = productStocks.getOrDefault(productId, 0);
            if (currentStock < quantity) {
                throw new InsufficientStockException(productId, quantity);
            }
            productStocks.put(productId, currentStock - quantity);
            long id = ++nextId;
            ReservationRecord created = new ReservationRecord(
                    id, idempotencyKey, productId, quantity, totalCents, createdAt, false, false);
            byKey.put(idempotencyKey, created);
            return created;
        }

        public int stockOf(long productId) {
            return productStocks.getOrDefault(productId, 0);
        }
    }

    public static final class ReservationApplicationService {
        private final ReservationStore store;
        private final NotificationPort notifier;
        private final Clock clock;

        public ReservationApplicationService(ReservationStore store, NotificationPort notifier, Clock clock) {
            this.store = Objects.requireNonNull(store, "store");
            this.notifier = Objects.requireNonNull(notifier, "notifier");
            this.clock = Objects.requireNonNull(clock, "clock");
        }

        public ReservationRecord reserve(ReserveCommand cmd) {
            throw new UnsupportedOperationException("TODO B2");
        }
    }

    public static final class V1__CapstoneSchema extends BaseJavaMigration {
        @Override
        public void migrate(Context context) throws Exception {
            try (Statement st = context.getConnection().createStatement()) {
                st.execute("""
                        CREATE TABLE products (
                            id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                            sku TEXT NOT NULL UNIQUE,
                            price_cents BIGINT NOT NULL CHECK (price_cents >= 0),
                            stock INTEGER NOT NULL CHECK (stock >= 0)
                        );
                        CREATE TABLE reservations (
                            id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                            idempotency_key TEXT NOT NULL UNIQUE,
                            product_id BIGINT NOT NULL REFERENCES products(id),
                            quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 100),
                            total_cents BIGINT NOT NULL CHECK (total_cents >= 0),
                            created_at TIMESTAMP WITH TIME ZONE NOT NULL
                        );
                        """);
            }
        }
    }

    public static MigrateResult migrateCapstoneSchema(DataSource ds) {
        throw new UnsupportedOperationException("TODO B3");
    }

    public static final class PostgresReservationRepository {
        private final DataSource ds;
        private final Clock clock;

        public PostgresReservationRepository(DataSource ds, Clock clock) {
            this.ds = Objects.requireNonNull(ds, "ds");
            this.clock = Objects.requireNonNull(clock, "clock");
        }

        public ReservationRecord reserve(long productId, int quantity, String idempotencyKey, Coupon coupon)
                throws SQLException {
            throw new UnsupportedOperationException("TODO B3");
        }

        private static Optional<ReservationRecord> findExisting(Connection c, String idempotencyKey)
                throws SQLException {
            try (PreparedStatement ps = c.prepareStatement("""
                    SELECT id, idempotency_key, product_id, quantity, total_cents, created_at
                    FROM reservations
                    WHERE idempotency_key = ?
                    """)) {
                ps.setString(1, idempotencyKey);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(new ReservationRecord(
                            rs.getLong("id"),
                            rs.getString("idempotency_key"),
                            rs.getLong("product_id"),
                            rs.getInt("quantity"),
                            rs.getLong("total_cents"),
                            rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                            true,
                            false));
                }
            }
        }
    }

    /** Cho sẵn hoặc dùng trong B4 để tổng hợp kết quả race hai connection. */
    public record ConcurrencyOutcome(int successCount, int insufficientStockCount) {
    }

    public static ConcurrencyOutcome summarizeRaceResults(int successes, int failures) {
        throw new UnsupportedOperationException("TODO B4");
    }

    public static void resetCapstoneData(DataSource ds) throws SQLException {
        throw new UnsupportedOperationException("TODO B5");
    }

    public static long seedProduct(DataSource ds, String sku, long priceCents, int stock) throws SQLException {
        throw new UnsupportedOperationException("TODO B5");
    }
}

/* ANSWER B1:
 *
 */

/* ANSWER B2:
 *
 */

/* ANSWER B3:
 *
 */

/* ANSWER B4:
 *
 */

/* ANSWER B5:
 *
 */
