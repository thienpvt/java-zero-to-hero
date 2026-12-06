package phase03.d20_testability;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Testability — Bài 1: dependency tường minh và static utility thuần
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 20 (Testability as a Design Signal), câu 1–3.
 * Cần làm trước: d19_clean_code.
 * Cách làm: làm lần lượt từng câu; chạy test trong Ex01_ExplicitDependenciesTest
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + CODE] Vì sao constructor injection tăng testability?
 *   Bắt đầu   : điền hằng số {@code Q1_CTOR_INJECTION_TESTABILITY} bằng một giá trị của
 *               {@code Reason} (thay {@code null}). Sau đó cài đặt
 *               {@code CouponService.applyCoupon(String, long, Coupon)} sử dụng {@code Clock}
 *               và {@code BlacklistPort} được truyền qua constructor.
 *   Kiểm chứng: chạy các test {@code q01_*}.
 *   Code      : {@code CouponService.applyCoupon(customerId, amountCents, coupon)}:
 *               <ul>
 *                 <li>Ném {@code IllegalArgumentException} nếu {@code customerId == null || customerId.isBlank()},
 *                     {@code amountCents < 0}, {@code coupon == null}, {@code coupon.code() == null || coupon.code().isBlank()},
 *                     hoặc {@code coupon.expiresOn() == null}.</li>
 *                 <li>Nếu {@code blacklist.isBlocked(customerId)} trả về {@code true}, ném
 *                     {@code IllegalStateException}.</li>
 *                 <li>Lấy ngày hiện tại bằng {@code LocalDate.now(clock)}; nếu ngày hiện tại
 *                     {@code isAfter(coupon.expiresOn())}, ném {@code IllegalStateException}
 *                     (ngày đúng bằng {@code expiresOn} vẫn hợp lệ).</li>
 *                 <li>Ngược lại trả về {@code PriceMath.applyPercentDiscount(amountCents, coupon.discountPercent())}.</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q01_*} xanh và viết xong khối {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Static utility có luôn xấu không?
 *   Bắt đầu   : điền hằng số {@code Q2_STATIC_ALWAYS_BAD} (thay {@code null}). Sau đó cài đặt
 *               hàm static thuần {@code PriceMath.applyPercentDiscount(long cents, int pct)}.
 *   Kiểm chứng: chạy các test {@code q02_*}.
 *   Code      : {@code PriceMath.applyPercentDiscount(cents, pct)} ném {@code IllegalArgumentException}
 *               nếu {@code cents < 0} hoặc {@code pct < 0 || pct > 100}; ngược lại trả về
 *               {@code cents - (cents * pct / 100)} (chia nguyên).
 *   Hoàn thành khi: mọi test {@code q02_*} xanh và viết xong khối {@code ANSWER Q2}.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao gọi trực tiếp hệ ngoài / đồng hồ hệ thống bên trong business
 *   method làm unit test khó?
 *   Bắt đầu   : đọc {@code HardToTestCouponValidator} (gọi trực tiếp {@code LocalDate.now()} và
 *               {@code RemoteBlacklist.isBlocked(...)}); điền hằng số {@code Q3_DIRECT_EXTERNAL_CALL}
 *               bằng một giá trị của {@code Why} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_prediction}.
 *   Hoàn thành khi: test {@code q03_prediction} xanh và viết xong khối {@code ANSWER Q3}.
 */
public class Ex01_ExplicitDependencies {

    /** Lý do constructor injection tăng testability. */
    public enum Reason {
        FEWER_LINES,
        DEPENDENCIES_REPLACEABLE_AT_CREATION,
        FASTER_COMPILATION
    }

    /** Vì sao gọi trực tiếp đồng hồ hệ thống và external API làm unit test khó. */
    public enum Why {
        SLOWER_COMPILATION,
        HIDDEN_CLOCK_AND_EXTERNAL_NETWORK,
        MORE_FILES
    }

    /** Mã giảm giá gồm phần trăm giảm và ngày hết hạn (inclusive). */
    public record Coupon(String code, int discountPercent, LocalDate expiresOn) {
    }

    /** Cổng kiểm tra khách hàng bị chặn, thay được bằng fake tất định trong test. */
    @FunctionalInterface
    public interface BlacklistPort {

        boolean isBlocked(String customerId);
    }

    /**
     * Cho sẵn (phản ví dụ cho Q3): gọi trực tiếp {@code LocalDate.now()} (đồng hồ hệ thống ẩn)
     * và static {@code RemoteBlacklist.isBlocked(...)} nên test bị phụ thuộc ngày chạy và mạng.
     */
    public static final class HardToTestCouponValidator {

        public long applyCoupon(String customerId, long amountCents, Coupon coupon) {
            if (RemoteBlacklist.isBlocked(customerId)) {
                throw new IllegalStateException("Customer is blocked.");
            }
            if (LocalDate.now().isAfter(coupon.expiresOn())) {
                throw new IllegalStateException("Coupon expired.");
            }
            return amountCents - (amountCents * coupon.discountPercent() / 100);
        }
    }

    /** Giả lập static external client gắn cứng trong {@code HardToTestCouponValidator}. */
    static final class RemoteBlacklist {

        private RemoteBlacklist() {
        }

        static boolean isBlocked(String customerId) {
            throw new IllegalStateException("Không thể gọi RemoteBlacklist thật trong unit test offline: " + customerId);
        }
    }

    /** Static utility thuần, không trạng thái ẩn, không I/O — test trực tiếp không cần mock. */
    public static final class PriceMath {

        private PriceMath() {
        }

        /**
         * Tính tiền sau khi giảm {@code pct}% theo phép chia nguyên:
         * {@code cents - (cents * pct / 100)}.
         *
         * @throws IllegalArgumentException nếu {@code cents < 0} hoặc {@code pct < 0 || pct > 100}
         */
        public static long applyPercentDiscount(long cents, int pct) {
            // SOLUTION-BEGIN throw Q2
            if (cents < 0) {
                throw new IllegalArgumentException("Số tiền không được âm.");
            }
            if (pct < 0 || pct > 100) {
                throw new IllegalArgumentException("Phần trăm giảm giá phải nằm trong [0, 100].");
            }
            return cents - (cents * pct / 100);
            // SOLUTION-END
        }
    }

    /** Service đã tách dependency tường minh qua constructor để test tất định bằng Clock và Fake. */
    public static final class CouponService {

        private final Clock clock;
        private final BlacklistPort blacklist;

        public CouponService(Clock clock, BlacklistPort blacklist) {
            if (clock == null || blacklist == null) {
                throw new IllegalArgumentException("Clock và BlacklistPort phải khác null.");
            }
            this.clock = clock;
            this.blacklist = blacklist;
        }

        public long applyCoupon(String customerId, long amountCents, Coupon coupon) {
            // SOLUTION-BEGIN throw Q1
            if (customerId == null || customerId.isBlank()) {
                throw new IllegalArgumentException("CustomerId không được rỗng.");
            }
            if (amountCents < 0) {
                throw new IllegalArgumentException("Số tiền không được âm.");
            }
            if (coupon == null || coupon.code() == null || coupon.code().isBlank()
                    || coupon.expiresOn() == null) {
                throw new IllegalArgumentException("Thông tin coupon không hợp lệ.");
            }
            if (blacklist.isBlocked(customerId)) {
                throw new IllegalStateException("Khách hàng bị chặn: " + customerId);
            }
            if (LocalDate.now(clock).isAfter(coupon.expiresOn())) {
                throw new IllegalStateException("Coupon đã hết hạn: " + coupon.code());
            }
            return PriceMath.applyPercentDiscount(amountCents, coupon.discountPercent());
            // SOLUTION-END
        }
    }

    // Q1 — vì sao constructor injection tăng testability.
    static final Reason Q1_CTOR_INJECTION_TESTABILITY = Reason.DEPENDENCIES_REPLACEABLE_AT_CREATION; // SOLUTION-VALUE

    // Q2 — static utility thuần có luôn xấu không.
    static final Boolean Q2_STATIC_ALWAYS_BAD = false; // SOLUTION-VALUE

    // Q3 — gọi trực tiếp LocalDate.now() và RemoteBlacklist trong business method làm test khó vì sao.
    static final Why Q3_DIRECT_EXTERNAL_CALL = Why.HIDDEN_CLOCK_AND_EXTERNAL_NETWORK; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Constructor injection công khai mọi collaborator (như Clock và BlacklistPort) ở chữ ký khởi
 * tạo. Trong unit test, ta truyền Clock.fixed(...) và fake BlacklistPort để kiểm chứng cả ngày
 * biên hết hạn lẫn nhánh khách hàng bị chặn một cách tất định, không cần mạng hay chỉnh giờ máy.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Không. Static utility thuần (pure function như PriceMath.applyPercentDiscount) không giữ trạng
 * thái ẩn và không gọi I/O nên test trực tiếp bằng input/output cực kỳ đơn giản và không cần mock.
 * Static chỉ gây hại cho testability khi nó che giấu mutable global state hoặc gọi hệ ngoài.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Gọi trực tiếp LocalDate.now() hay static RemoteBlacklist.isBlocked(...) tạo ra dependency ẩn
 * không có đường thay thế từ bên ngoài. Test sẽ fail khi chạy offline (như RemoteBlacklist ném
 * lỗi) hoặc biến thành flaky test phụ thuộc ngày/giờ hệ thống lúc chạy.
 * SOLUTION-END
 */
