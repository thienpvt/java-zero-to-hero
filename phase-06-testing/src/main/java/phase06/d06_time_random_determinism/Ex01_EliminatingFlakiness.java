package phase06.d06_time_random_determinism;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Eliminating Flaky Tests — Bài 6: Loại bỏ phụ thuộc thời gian, ngẫu nhiên, sleep và static state
 *
 * <p>Nguồn: 06-testing.md, mục 6 (Eliminating Flaky Tests), câu 1–5.
 * Cần làm trước: d05_overmocking_refactoring.
 * Cách làm: điền dự đoán Q1, cài đặt các class deterministic cho Q2–Q5 và hoàn thành ANSWER Q1–Q5;
 * chạy {@code Ex01_EliminatingFlakinessTest}. Lưu ý repo Surefire chạy với {@code -Duser.timezone=Pacific/Chatham}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code DeterministicCouponValidator(Clock clock, ZoneId businessZone)}:
 *       <ul>
 *         <li>{@code isActive(Instant expiresAt)}: ném {@link IllegalArgumentException} nếu {@code expiresAt == null};
 *             trả {@code true} khi {@code !clock.instant().isAfter(expiresAt)}.</li>
 *         <li>{@code isExpiringOnLocalDate(Instant expiresAt, LocalDate targetDate)}: kiểm tra ngày theo {@code businessZone}
 *             ({@code expiresAt.atZone(businessZone).toLocalDate().equals(targetDate)}).</li>
 *       </ul>
 *   </li>
 *   <li>{@code DeterministicIdempotencyKeyGenerator(Supplier<UUID> uuidSupplier, LongSupplier sequenceSupplier)}:
 *       {@code nextKey()} trả về {@code "req-" + sequenceSupplier.getAsLong() + "-" + uuidSupplier.get()}.</li>
 *   <li>{@code AsyncJobCoordinator.submitAndAwait(ExecutorService pool, Runnable task, Duration timeout)}:
 *       validate non-null và {@code timeout > 0}; dùng {@link CountDownLatch} chờ task hoàn tất tối đa {@code timeout}
 *       (không dùng {@code Thread.sleep}), trả {@code true} nếu xong trong hạn, {@code false} nếu timeout.</li>
 *   <li>{@code OrderIndependentRateLimiter(Clock clock, int maxRequestsPerMinute)}:
 *       giữ state theo từng instance (không dùng {@code static Map}), cho phép tối đa {@code maxRequestsPerMinute} request
 *       cho cùng {@code clientId} trong cửa sổ hiện tại {@code clock.instant().getEpochSecond() / 60}.</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Cùng một {@code Instant} {@code 2026-06-01T17:30:00Z}, vì sao kiểm tra ngày theo
 * {@code Asia/Ho_Chi_Minh} khác với UTC và dễ gây flaky test quanh nửa đêm?
 *   Bắt đầu   : ở {@code UTC}, {@code 2026-06-01T17:30:00Z} là ngày {@code 2026-06-01}. Ở {@code Asia/Ho_Chi_Minh} (+07:00),
 *               mốc đó có nhảy sang ngày hôm sau ({@code 2026-06-02}) không? Điền {@code Q1_HCM_CROSSES_TO_NEXT_CALENDAR_DAY}.
 *   Kiểm chứng: chạy {@code q01_midnightTimezoneBoundaryPrediction} và viết {@code ANSWER Q1}.
 * <p>
 * Q2 [CODE + TỰ TRẢ LỜI] Cách dùng {@code Clock.fixed} và {@code ZoneId} tường minh để test hết hạn coupon ổn định ở mọi múi giờ là gì?
 *   Bắt đầu   : cài đặt {@code DeterministicCouponValidator}.
 *   Kiểm chứng: chạy {@code q02_deterministicCouponValidatorWithFixedClock} và viết {@code ANSWER Q2}.
 * <p>
 * Q3 [CODE + TỰ TRẢ LỜI] Làm sao kiểm thử deterministic cho bộ sinh idempotency key vốn dùng UUID và sequence?
 *   Bắt đầu   : cài đặt {@code DeterministicIdempotencyKeyGenerator.nextKey()}.
 *   Kiểm chứng: chạy {@code q03_deterministicIdempotencyKeyGenerator} và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE + TỰ TRẢ LỜI] Vì sao {@code Thread.sleep} trong test concurrency gây flaky và nên thay bằng cơ chế đồng bộ nào?
 *   Bắt đầu   : cài đặt {@code AsyncJobCoordinator.submitAndAwait(ExecutorService, Runnable, Duration)} bằng {@link CountDownLatch}.
 *   Kiểm chứng: chạy {@code q04_asyncJobCoordinatorUsesLatchNotSleep} và viết {@code ANSWER Q4}.
 * <p>
 * Q5 [CODE + TỰ TRẢ LỜI] Static mutable cache ảnh hưởng thế nào đến tính độc lập thứ tự chạy của {@code @Test}?
 *   Bắt đầu   : cài đặt {@code OrderIndependentRateLimiter} giữ state theo từng instance sạch (không static Map).
 *   Kiểm chứng: chạy {@code q05_orderIndependentRateLimiter_caseA} và {@code q05_orderIndependentRateLimiter_caseB}.
 */
public final class Ex01_EliminatingFlakiness {

    private Ex01_EliminatingFlakiness() {
    }

    // Q1 — 2026-06-01T17:30:00Z theo Asia/Ho_Chi_Minh (+07:00) có bước sang ngày 2026-06-02 không?
    static final Boolean Q1_HCM_CROSSES_TO_NEXT_CALENDAR_DAY = true; // SOLUTION-VALUE

    public static final class DeterministicCouponValidator {
        private final Clock clock;
        private final ZoneId businessZone;

        public DeterministicCouponValidator(Clock clock, ZoneId businessZone) {
            this.clock = Objects.requireNonNull(clock, "clock");
            this.businessZone = Objects.requireNonNull(businessZone, "businessZone");
        }

        public boolean isActive(Instant expiresAt) {
            // SOLUTION-BEGIN throw Q2
            if (expiresAt == null) {
                throw new IllegalArgumentException("expiresAt must not be null");
            }
            return !clock.instant().isAfter(expiresAt);
            // SOLUTION-END
        }

        public boolean isExpiringOnLocalDate(Instant expiresAt, LocalDate targetDate) {
            // SOLUTION-BEGIN throw Q2
            if (expiresAt == null || targetDate == null) {
                throw new IllegalArgumentException("expiresAt and targetDate must not be null");
            }
            return expiresAt.atZone(businessZone).toLocalDate().equals(targetDate);
            // SOLUTION-END
        }
    }

    public static final class DeterministicIdempotencyKeyGenerator {
        private final Supplier<UUID> uuidSupplier;
        private final LongSupplier sequenceSupplier;

        public DeterministicIdempotencyKeyGenerator(Supplier<UUID> uuidSupplier, LongSupplier sequenceSupplier) {
            this.uuidSupplier = Objects.requireNonNull(uuidSupplier, "uuidSupplier");
            this.sequenceSupplier = Objects.requireNonNull(sequenceSupplier, "sequenceSupplier");
        }

        public String nextKey() {
            // SOLUTION-BEGIN throw Q3
            return "req-" + sequenceSupplier.getAsLong() + "-" + uuidSupplier.get();
            // SOLUTION-END
        }
    }

    public static final class AsyncJobCoordinator {
        private AsyncJobCoordinator() {
        }

        public static boolean submitAndAwait(ExecutorService pool, Runnable task, Duration timeout) {
            // SOLUTION-BEGIN throw Q4
            if (pool == null || task == null || timeout == null || timeout.isNegative() || timeout.isZero()) {
                throw new IllegalArgumentException("pool, task and positive timeout are required");
            }
            CountDownLatch done = new CountDownLatch(1);
            pool.submit(() -> {
                try {
                    task.run();
                } finally {
                    done.countDown();
                }
            });
            try {
                return done.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return false;
            }
            // SOLUTION-END
        }
    }

    public static final class OrderIndependentRateLimiter {
        private final Clock clock;
        private final int maxRequestsPerMinute;
        private final Map<String, Integer> countsByClientAndMinute = new HashMap<>();

        public OrderIndependentRateLimiter(Clock clock, int maxRequestsPerMinute) {
            if (maxRequestsPerMinute <= 0) {
                throw new IllegalArgumentException("maxRequestsPerMinute must be > 0");
            }
            this.clock = Objects.requireNonNull(clock, "clock");
            this.maxRequestsPerMinute = maxRequestsPerMinute;
        }

        public boolean allowRequest(String clientId) {
            // SOLUTION-BEGIN throw Q5
            if (clientId == null || clientId.isBlank()) {
                throw new IllegalArgumentException("clientId must not be blank");
            }
            long minuteBucket = clock.instant().getEpochSecond() / 60;
            String key = clientId + ":" + minuteBucket;
            int current = countsByClientAndMinute.getOrDefault(key, 0);
            if (current >= maxRequestsPerMinute) {
                return false;
            }
            countsByClientAndMinute.put(key, current + 1);
            return true;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * 17:30 UTC cộng thêm 7 giờ thành 00:30 ngày 2026-06-02 tại Asia/Ho_Chi_Minh.
 * Nếu code gọi LocalDate.now() hoặc dùng ZoneId.systemDefault(), kết quả sẽ tự đổi theo giờ chạy máy local vs CI (như Pacific/Chatham), tạo ra flaky test qua đêm.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Inject java.time.Clock và ZoneId nghiệp vụ vào constructor, còn trong unit test dùng Clock.fixed(instant, zone).
 * Test nhờ vậy kiểm tra chính xác ranh giới == expiresAt và +1ms sau expiresAt mà không phụ thuộc đồng hồ thật.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Thay vì gọi UUID.randomUUID() cứng bên trong, inject Supplier<UUID> và LongSupplier. Trong test ta truyền chuỗi UUID/sequence cố định để assert chính xác từng ký tự đầu ra.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Thread.sleep phỏng đoán mù thời gian hoàn tất: quá ngắn thì fail ngẫu nhiên khi CI bận, quá dài thì làm cả test suite chậm.
 * CountDownLatch hoặc CompletableFuture.get(timeout) báo xong ngay lập tức khi task hoàn tất và chỉ fail khi vượt deadline hữu hạn.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Static mutable cache sống suốt JVM và bị các @Test chia sẻ ngầm, khiến test chạy sau nhìn thấy dữ liệu thừa từ test chạy trước (test-order dependency).
 * Giữ state trong instance tạo mới cho từng test bảo đảm mọi thứ tự chạy đều cho kết quả giống nhau.
 * SOLUTION-END
 */
