package phase03.d09_layers;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Layered Architecture — Bài 2: hướng phụ thuộc và chi phí phân tầng
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 9 (Layered Architecture), câu 4–6.
 * Cần làm trước: Ex01_DtoAndEntity.
 * Cách làm: chạy test trong Ex02_DependencyDirectionTest bằng nút ▶ cạnh tên test (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Business logic nên nằm ở controller hay service/domain?
 *   Bắt đầu   : điền hằng số {@code Q4_BUSINESS_IN_CONTROLLER} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test {@code q04_prediction} xanh và viết xong khối {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Có phải mọi project đều cần đủ 5 layer không?
 *   Bắt đầu   : điền hằng số {@code Q5_ALWAYS_FIVE_LAYERS} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q05_prediction}.
 *   Hoàn thành khi: test {@code q05_prediction} xanh và viết xong khối {@code ANSWER Q5}.
 * <p>
 * Q6 [DỰ ĐOÁN + CODE] Layered architecture có nhược điểm gì và kiểm tra hướng phụ thuộc ra sao?
 *   Bắt đầu   : điền hằng số {@code Q6_LAYER_DOWNFALL} bằng một giá trị của {@code LayerDownfall}
 *               (thay {@code null}). Sau đó dùng Java Reflection cài đặt
 *               {@code ArchitectureCheck.violatingDependencies(Class<?>, Set<String>)} để phát hiện
 *               lớp domain nào đang tham chiếu ra lớp web/SQL bị cấm (so sánh {@code BadDomainOrder}
 *               với {@code CleanDomainOrder}).
 *   Kiểm chứng: chạy các test {@code q06_*}.
 *   Code      : {@code ArchitectureCheck.violatingDependencies(domainClass, forbiddenPackagePrefixes)}:
 *               <ul>
 *                 <li>Ném {@code IllegalArgumentException} nếu {@code domainClass == null} hoặc
 *                     {@code forbiddenPackagePrefixes == null}.</li>
 *                 <li>Dùng Reflection duyệt mọi declared field ({@code getDeclaredFields()}, bỏ qua
 *                     synthetic), mọi declared method ({@code getDeclaredMethods()}, bỏ qua
 *                     synthetic/bridge: kiểm tra return type và tất cả parameter types), và mọi
 *                     declared constructor ({@code getDeclaredConstructors()}, bỏ qua synthetic:
 *                     kiểm tra tất cả parameter types).</li>
 *                 <li>Với mỗi tên kiểu {@code type.getName()}, nếu bắt đầu bằng bất kỳ tiền tố nào
 *                     trong {@code forbiddenPackagePrefixes}, thu thập vào tập kết quả.</li>
 *                 <li>Trả về {@code List<String>} bất biến đã loại trùng và sắp xếp tăng dần
 *                     theo thứ tự từ điển ({@code TreeSet} -&gt; {@code List.copyOf}).</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q06_*} xanh và viết xong khối {@code ANSWER Q6}.
 */
public class Ex02_DependencyDirection {

    /** Nhược điểm thường gặp của layered architecture. */
    public enum LayerDownfall {
        IMPOSSIBLE_TO_UNIT_TEST,
        INDIRECTION_AND_MAPPING_OVERHEAD,
        FORBIDS_INTERFACES
    }

    /** Cho sẵn: đại diện DTO thuộc tầng web/presentation mà domain không được phép phụ thuộc. */
    public record WebDto(String payload) {
    }

    /**
     * Cho sẵn (phản ví dụ): lớp domain vi phạm hướng phụ thuộc vì giữ trực tiếp {@code WebDto}
     * và nhận {@code java.sql.Connection} trong method.
     */
    public static final class BadDomainOrder {

        @SuppressWarnings("unused")
        private WebDto dto;

        public void persist(Connection connection) {
            if (connection == null) {
                throw new IllegalArgumentException("Connection không được null.");
            }
        }
    }

    /** Cho sẵn (mẫu chuẩn): lớp domain thuần chỉ dùng kiểu JDK cơ bản và logic nghiệp vụ. */
    public static final class CleanDomainOrder {

        private final String orderId;
        private final long subtotalCents;

        public CleanDomainOrder(String orderId, long subtotalCents) {
            this.orderId = orderId;
            this.subtotalCents = subtotalCents;
        }

        public String orderId() {
            return orderId;
        }

        public long applyDiscount(long discountCents) {
            return Math.max(0, subtotalCents - discountCents);
        }
    }

    /** Công cụ kiểm tra kiến trúc bằng Java Reflection. */
    public static final class ArchitectureCheck {

        private ArchitectureCheck() {
        }

        public static List<String> violatingDependencies(
                Class<?> domainClass, Set<String> forbiddenPackagePrefixes) {
            throw new UnsupportedOperationException("TODO Q6");
        }

        private static void recordIfForbidden(
                String typeName, Set<String> forbiddenPrefixes, Set<String> violations) {
            for (String prefix : forbiddenPrefixes) {
                if (prefix != null && typeName.startsWith(prefix)) {
                    violations.add(typeName);
                }
            }
        }
    }

    // Q4 — business logic nên đặt trong controller?
    static final Boolean Q4_BUSINESS_IN_CONTROLLER = null;

    // Q5 — mọi project đều cần đủ cả 5 layer?
    static final Boolean Q5_ALWAYS_FIVE_LAYERS = null;

    // Q6 — nhược điểm thường gặp của layered architecture.
    static final LayerDownfall Q6_LAYER_DOWNFALL = null;
}

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */

/* ANSWER Q6:
 *
 */
