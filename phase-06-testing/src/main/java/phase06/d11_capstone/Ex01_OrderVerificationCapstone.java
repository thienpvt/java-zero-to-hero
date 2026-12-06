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
            // SOLUTION-BEGIN throw B1
            if (unitPriceCents < 0 || quantity < 1 || quantity > 100 || clock == null) {
                throw new IllegalArgumentException("Invalid pricing input");
            }
            long subtotal = Math.multiplyExact(unitPriceCents, (long) quantity);
            if (coupon == null) {
                return subtotal;
            }
            if (clock.instant().isAfter(coupon.expiresAt())) {
                throw new ExpiredCouponException(coupon.code());
            }
            if (subtotal < coupon.minOrderCents()) {
                throw new CouponMinimumNotMetException(coupon.code());
            }
            long discount = (subtotal * coupon.percentOff()) / 100;
            return subtotal - discount;
            // SOLUTION-END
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
            // SOLUTION-BEGIN throw B2
            if (cmd == null || cmd.idempotencyKey() == null || cmd.idempotencyKey().isBlank() || cmd.productId() <= 0) {
                throw new IllegalArgumentException("Invalid ReserveCommand");
            }
            Optional<ReservationRecord> existing = store.findByIdempotencyKey(cmd.idempotencyKey());
            if (existing.isPresent()) {
                ReservationRecord rec = existing.get();
                return new ReservationRecord(
                        rec.reservationId(), rec.idempotencyKey(), rec.productId(), rec.quantity(),
                        rec.totalCents(), rec.createdAt(), true, false);
            }
            long unitPriceCents = store.findProductPriceCents(cmd.productId())
                    .orElseThrow(() -> new ProductNotFoundException(cmd.productId()));
            long totalCents = PricingPolicy.calculateDiscountedTotal(
                    unitPriceCents, cmd.quantity(), cmd.coupon(), clock);
            ReservationRecord saved = store.reserveAtomically(
                    cmd.idempotencyKey(), cmd.productId(), cmd.quantity(), totalCents, clock.instant());

            boolean notified;
            try {
                notifier.notifyReserved(saved.reservationId(), saved.productId(), saved.quantity(), saved.totalCents());
                notified = true;
            } catch (RuntimeException ignored) {
                notified = false;
            }
            return new ReservationRecord(
                    saved.reservationId(), saved.idempotencyKey(), saved.productId(), saved.quantity(),
                    saved.totalCents(), saved.createdAt(), false, notified);
            // SOLUTION-END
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
        // SOLUTION-BEGIN throw B3
        if (ds == null) {
            throw new IllegalArgumentException("ds must not be null");
        }
        return Flyway.configure()
                .dataSource(ds)
                .locations(new String[0])
                .javaMigrations(new V1__CapstoneSchema())
                .load()
                .migrate();
        // SOLUTION-END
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
            // SOLUTION-BEGIN throw B3
            if (productId <= 0 || idempotencyKey == null || idempotencyKey.isBlank()) {
                throw new IllegalArgumentException("productId must be > 0 and idempotencyKey non-blank");
            }
            try (Connection c = ds.getConnection()) {
                c.setAutoCommit(false);
                try {
                    Optional<ReservationRecord> existing = findExisting(c, idempotencyKey);
                    if (existing.isPresent()) {
                        c.commit();
                        return existing.get();
                    }
                    long priceCents;
                    try (PreparedStatement lockPs = c.prepareStatement(
                            "SELECT price_cents FROM products WHERE id = ? FOR UPDATE")) {
                        lockPs.setLong(1, productId);
                        try (ResultSet rs = lockPs.executeQuery()) {
                            if (!rs.next()) {
                                throw new ProductNotFoundException(productId);
                            }
                            priceCents = rs.getLong("price_cents");
                        }
                    }
                    long totalCents = PricingPolicy.calculateDiscountedTotal(priceCents, quantity, coupon, clock);
                    try (PreparedStatement stockPs = c.prepareStatement(
                            "UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
                        stockPs.setInt(1, quantity);
                        stockPs.setLong(2, productId);
                        stockPs.setInt(3, quantity);
                        if (stockPs.executeUpdate() != 1) {
                            throw new InsufficientStockException(productId, quantity);
                        }
                    }
                    Instant now = clock.instant();
                    try (PreparedStatement insertPs = c.prepareStatement("""
                            INSERT INTO reservations(idempotency_key, product_id, quantity, total_cents, created_at)
                            VALUES (?, ?, ?, ?, ?)
                            ON CONFLICT (idempotency_key) DO NOTHING
                            RETURNING id, created_at
                            """)) {
                        insertPs.setString(1, idempotencyKey);
                        insertPs.setLong(2, productId);
                        insertPs.setInt(3, quantity);
                        insertPs.setLong(4, totalCents);
                        insertPs.setObject(5, OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
                        try (ResultSet rs = insertPs.executeQuery()) {
                            if (rs.next()) {
                                long id = rs.getLong("id");
                                Instant createdAt = rs.getObject("created_at", OffsetDateTime.class).toInstant();
                                c.commit();
                                return new ReservationRecord(
                                        id, idempotencyKey, productId, quantity, totalCents, createdAt, false, false);
                            }
                        }
                    }
                    c.rollback();
                    return findExisting(c, idempotencyKey).orElseThrow();
                } catch (SQLException | RuntimeException | Error ex) {
                    try {
                        c.rollback();
                    } catch (SQLException rollbackEx) {
                        ex.addSuppressed(rollbackEx);
                    }
                    throw ex;
                }
            }
            // SOLUTION-END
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
        // SOLUTION-BEGIN throw B4
        if (successes < 0 || failures < 0) {
            throw new IllegalArgumentException("Counts must be >= 0");
        }
        return new ConcurrencyOutcome(successes, failures);
        // SOLUTION-END
    }

    public static void resetCapstoneData(DataSource ds) throws SQLException {
        // SOLUTION-BEGIN throw B5
        if (ds == null) {
            throw new IllegalArgumentException("ds must not be null");
        }
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            st.execute("TRUNCATE TABLE reservations, products RESTART IDENTITY CASCADE");
        }
        // SOLUTION-END
    }

    public static long seedProduct(DataSource ds, String sku, long priceCents, int stock) throws SQLException {
        // SOLUTION-BEGIN throw B5
        if (ds == null || sku == null || sku.isBlank() || priceCents < 0 || stock < 0) {
            throw new IllegalArgumentException("Invalid product seed");
        }
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO products(sku, price_cents, stock) VALUES (?, ?, ?) RETURNING id")) {
            ps.setString(1, sku);
            ps.setLong(2, priceCents);
            ps.setInt(3, stock);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
        // SOLUTION-END
    }
}

/* ANSWER B1:
 * SOLUTION-BEGIN
 * Đặt logic tính giá và kiểm tra hạn coupon trong Functional Core thuần Java nhận Clock cố định giúp unit test phủ toàn bộ điểm biên số lượng (1..100), mốc hết hạn và ngưỡng tối thiểu trong vài mili-giây mà không cần DB hay Mockito.
 * SOLUTION-END
 */

/* ANSWER B2:
 * SOLUTION-BEGIN
 * Khi nhận idempotencyKey trùng, service trả về bản ghi đã lưu với alreadyProcessed=true và dùng verify(..., never()) bảo đảm không gửi lại thông báo. Khi notifier lỗi sau khi đã trừ kho/lưu đơn, kết quả giữ hàng vẫn được bảo toàn với notificationDelivered=false.
 * SOLUTION-END
 */

/* ANSWER B3:
 * SOLUTION-BEGIN
 * Flyway quản lý schema có CHECK(stock >= 0) và UNIQUE(idempotency_key) trên PostgreSQL 18 thật; repository dùng conditional UPDATE stock >= ? trong transaction tường minh để tránh oversell và đọc kiểm chứng trên connection độc lập sau commit.
 * SOLUTION-END
 */

/* ANSWER B4:
 * SOLUTION-BEGIN
 * Đặt CyclicBarrier trước khi cả hai connection tranh lock hàng sản phẩm giúp hai request đụng độ đồng thời thật sự mà không cần Thread.sleep. Chỉ một bên thắng trừ kho, bên còn lại nhận InsufficientStockException và tổng tồn kho luôn bảo toàn.
 * SOLUTION-END
 */

/* ANSWER B5:
 * SOLUTION-BEGIN
 * Dùng TRUNCATE TABLE reservations, products RESTART IDENTITY CASCADE để đưa bảng về trạng thái sạch và ID về 1 chỉ trong vài mili-giây giữa các test, bảo đảm toàn bộ suite chạy độc lập theo mọi thứ tự.
 * SOLUTION-END
 */
