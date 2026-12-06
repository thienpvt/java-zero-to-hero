package phase03.d11_factory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Factory — Bài 1: chọn implementation lúc runtime và mở rộng bằng Registry.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 11 (Factory Pattern), câu 1, 4, 5.
 * Cần làm trước: {@code d10_strategy}.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_ProviderSelectionTest}
 * bằng nút ▶ (Ctrl+Shift+F10).
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Factory giải quyết vấn đề gì?
 *   Bắt đầu   : đọc interface {@code PaymentProvider} và {@code SimpleProviderFactory};
 *               điền {@code Q1_FACTORY_PROBLEM} bằng một giá trị của {@code Problem}.
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q1} nêu rõ gom quyết định tạo lớp cụ thể vào
 *               một ranh giới để caller chỉ phụ thuộc interface.
 *
 * <p>
 * Q4 [DỰ ĐOÁN + CODE] Factory có thể chọn implementation dựa trên runtime data như thế nào?
 *   Bắt đầu   : điền {@code Q4_RUNTIME_DATA_SELECTION} (thay {@code null}).
 *   Code      : cài đặt {@code StripeProvider}, {@code MomoProvider} và
 *               {@code SimpleProviderFactory.create(String key)}:
 *               <ul>
 *                 <li>{@code StripeProvider.charge(long amountCents)}: nếu {@code amountCents <= 0}
 *                     ném {@code IllegalArgumentException}; ngược lại trả {@code "stripe:" + amountCents}.</li>
 *                 <li>{@code MomoProvider.charge(long amountCents)}: nếu {@code amountCents <= 0}
 *                     ném {@code IllegalArgumentException}; ngược lại trả {@code "momo:" + amountCents}.</li>
 *                 <li>{@code SimpleProviderFactory.create(String key)}: nếu {@code key == null}
 *                     ném {@code IllegalArgumentException}. Chuẩn hóa bằng
 *                     {@code key.trim().toLowerCase(Locale.ROOT)}: {@code "stripe"} trả về
 *                     {@code new StripeProvider()}, {@code "momo"} trả về {@code new MomoProvider()},
 *                     mọi giá trị khác ném {@code IllegalArgumentException}.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q04_*}.
 *   Hoàn thành khi: mọi test {@code q04_*} xanh và {@code ANSWER Q4} mô tả ánh xạ từ dữ liệu
 *               cấu hình/runtime sang implementation tương ứng.
 *
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Factory quá lớn với {@code switch} khổng lồ có còn extensible không?
 *   Bắt đầu   : điền {@code Q5_GIANT_SWITCH_EXTENSIBLE} (thay {@code null}).
 *   Code      : cài đặt {@code ExtensibleProviderRegistry} để cho phép đăng ký nhà cung cấp mới
 *               (ví dụ {@code "vnpay"}) lúc chạy mà KHÔNG phải sửa code của
 *               {@code ExtensibleProviderRegistry}:
 *               <ul>
 *                 <li>{@code register(String key, Supplier<PaymentProvider> supplier)}: nếu
 *                     {@code key == null || key.isBlank()} hoặc {@code supplier == null} → ném
 *                     {@code IllegalArgumentException}. Chuẩn hóa key bằng
 *                     {@code key.trim().toLowerCase(Locale.ROOT)}. Nếu key đã đăng ký trước đó →
 *                     ném {@code IllegalArgumentException}. Trả về {@code this}.</li>
 *                 <li>{@code create(String key)}: nếu {@code key == null || key.isBlank()} → ném
 *                     {@code IllegalArgumentException}. Tra theo key đã chuẩn hóa
 *                     {@code trim().toLowerCase(Locale.ROOT)}; không tìm thấy → ném
 *                     {@code IllegalArgumentException}. Gọi {@code supplier.get()}, nếu trả về
 *                     {@code null} → ném {@code IllegalStateException}; ngược lại trả provider.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q05_*}.
 *   Hoàn thành khi: mọi test {@code q05_*} xanh (bao gồm test đăng ký động {@code "vnpay"}) và
 *               {@code ANSWER Q5} phân tích vì sao {@code switch} khổng lồ vi phạm OCP.
 */
public class Ex01_ProviderSelection {

    /** Vấn đề cốt lõi Factory Pattern giải quyết. */
    public enum Problem {
        SPEED_UP_OBJECT_ALLOCATION,
        CENTRALIZE_WHICH_CONCRETE_CLASS_TO_CREATE,
        ELIMINATE_ALL_CONSTRUCTORS
    }

    /** Contract chung cho mọi nhà cung cấp thanh toán. */
    public interface PaymentProvider {

        /** Thu tiền theo cent; ném {@code IllegalArgumentException} nếu {@code amountCents <= 0}. */
        String charge(long amountCents);
    }

    public static final class StripeProvider implements PaymentProvider {

        @Override
        public String charge(long amountCents) {
            // SOLUTION-BEGIN throw Q4
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            return "stripe:" + amountCents;
            // SOLUTION-END
        }
    }

    public static final class MomoProvider implements PaymentProvider {

        @Override
        public String charge(long amountCents) {
            // SOLUTION-BEGIN throw Q4
            if (amountCents <= 0) {
                throw new IllegalArgumentException("amountCents phải > 0: " + amountCents);
            }
            return "momo:" + amountCents;
            // SOLUTION-END
        }
    }

    // Q1 — Factory giải quyết vấn đề gì.
    static final Problem Q1_FACTORY_PROBLEM = Problem.CENTRALIZE_WHICH_CONCRETE_CLASS_TO_CREATE; // SOLUTION-VALUE

    // Q4 — Factory có thể chọn implementation dựa trên dữ liệu runtime (như chuỗi cấu hình) không.
    static final Boolean Q4_RUNTIME_DATA_SELECTION = true; // SOLUTION-VALUE

    // Q5 — Simple factory với switch khổng lồ có còn extensible theo OCP không.
    static final Boolean Q5_GIANT_SWITCH_EXTENSIBLE = false; // SOLUTION-VALUE

    /** Simple Factory chọn provider theo chuỗi cấu hình lúc chạy. */
    public static final class SimpleProviderFactory {

        private SimpleProviderFactory() {
        }

        public static PaymentProvider create(String key) {
            // SOLUTION-BEGIN throw Q4
            if (key == null) {
                throw new IllegalArgumentException("key không được null.");
            }
            return switch (key.trim().toLowerCase(Locale.ROOT)) {
                case "stripe" -> new StripeProvider();
                case "momo" -> new MomoProvider();
                default -> throw new IllegalArgumentException("Nhà cung cấp không hỗ trợ: " + key);
            };
            // SOLUTION-END
        }
    }

    /**
     * Registry factory cho phép đăng ký thêm provider lúc chạy mà không sửa source của class này.
     */
    public static final class ExtensibleProviderRegistry {

        private final Map<String, Supplier<PaymentProvider>> suppliers = new HashMap<>();

        public ExtensibleProviderRegistry register(String key, Supplier<PaymentProvider> supplier) {
            // SOLUTION-BEGIN throw Q5
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("key không được trống.");
            }
            if (supplier == null) {
                throw new IllegalArgumentException("supplier không được null.");
            }
            String normalized = key.trim().toLowerCase(Locale.ROOT);
            if (suppliers.containsKey(normalized)) {
                throw new IllegalArgumentException("Provider đã được đăng ký: " + normalized);
            }
            suppliers.put(normalized, supplier);
            return this;
            // SOLUTION-END
        }

        public PaymentProvider create(String key) {
            // SOLUTION-BEGIN throw Q5
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("key không được trống.");
            }
            String normalized = key.trim().toLowerCase(Locale.ROOT);
            Supplier<PaymentProvider> supplier = suppliers.get(normalized);
            if (supplier == null) {
                throw new IllegalArgumentException("Nhà cung cấp chưa đăng ký: " + key);
            }
            PaymentProvider provider = supplier.get();
            if (provider == null) {
                throw new IllegalStateException("Supplier trả về null cho key: " + normalized);
            }
            return provider;
            // SOLUTION-END
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Factory gom logic quyết định "khởi tạo class cụ thể nào" vào một chỗ duy nhất.
 * Phần nghiệp vụ còn lại chỉ biết PaymentProvider interface, không rải new StripeProvider()
 * hay new MomoProvider() khắp nơi, giúp giảm coupling và dễ thay đổi quy tắc chọn.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Factory nhận dữ liệu chỉ có lúc chạy (tên provider từ config, request hoặc feature flag),
 * chuẩn hóa đầu vào rồi ánh xạ sang đúng implementation của cùng interface. Caller chỉ giữ
 * PaymentProvider nên không bị rò rỉ logic phân nhánh.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không. Simple factory dùng một switch khổng lồ chỉ gom phân nhánh về một file, mỗi lần thêm
 * provider mới vẫn phải mở lại và sửa chính hàm switch đó. Muốn extensible theo OCP, ta dùng
 * Registry (Map<String, Supplier<PaymentProvider>>) hoặc cơ chế plugin/DI để đăng ký provider
 * mới ở bên ngoài mà không chạm tới code của factory.
 * SOLUTION-END
 */
