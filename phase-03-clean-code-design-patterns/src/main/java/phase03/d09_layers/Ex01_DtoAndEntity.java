package phase03.d09_layers;

import java.util.List;
import java.util.Set;

/**
 * Layered Architecture — Bài 1: tách biệt Entity lưu trữ và DTO hợp đồng API
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 9 (Layered Architecture), câu 1–3.
 * Cần làm trước: d08_concerns.
 * Cách làm: làm lần lượt từng câu; chạy test trong Ex01_DtoAndEntityTest
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao không nên expose Entity trực tiếp từ REST API trong nhiều hệ thống?
 *   Bắt đầu   : đọc {@code OrderEntity} và {@code OrderResponse} bên dưới; điền hằng số
 *               {@code Q1_LEAKED_INTERNAL_FIELDS} (tập {@code Set<String>} tên các field nội bộ
 *               của {@code OrderEntity} sẽ bị lộ ra ngoài nếu serialize trực tiếp
 *               {@code OrderEntity} thay vì dùng {@code OrderResponse}, thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test {@code q01_prediction} xanh và {@code ANSWER Q1} nêu cả rủi ro
 *               lộ dữ liệu nội bộ lẫn việc đổi schema làm gãy API.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] DTO giải quyết vấn đề gì?
 *   Bắt đầu   : điền hằng số {@code Q2_DTO_PURPOSE} bằng một giá trị của {@code Purpose}
 *               (thay {@code null}). Sau đó cài {@code OrderDtoMapper.toResponse} và
 *               {@code OrderDtoMapper.toResponses}.
 *   Kiểm chứng: chạy các test {@code q02_*}.
 *   Code      :
 *               <ul>
 *                 <li>{@code toResponse(OrderEntity entity)} ném {@code IllegalArgumentException}
 *                     nếu {@code entity == null}; ngược lại trả về
 *                     {@code new OrderResponse(entity.id(), entity.customerId(), entity.subtotalCents())}.</li>
 *                 <li>{@code toResponses(List<OrderEntity> entities)} ném {@code IllegalArgumentException}
 *                     nếu {@code entities == null} hoặc có phần tử {@code null}; ngược lại trả về
 *                     danh sách bất biến các {@code OrderResponse} theo đúng thứ tự.</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q02_*} xanh và viết xong khối {@code ANSWER Q2}.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Mapping thủ công và mapper library có trade-off gì?
 *   Bắt đầu   : điền hằng số {@code Q3_MANUAL_MAPPING_STRENGTH} bằng một giá trị của
 *               {@code MappingStrength} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_prediction}.
 *   Hoàn thành khi: test {@code q03_prediction} xanh và viết xong khối {@code ANSWER Q3}.
 */
public class Ex01_DtoAndEntity {

    /** Việc DTO giải quyết. */
    public enum Purpose {
        SPEED_UP_QUERY,
        SEPARATE_API_CONTRACT_FROM_STORAGE_MODEL,
        REDUCE_CLASSES
    }

    /** Điểm mạnh chính của mapping thủ công so với reflection/generated mapper. */
    public enum MappingStrength {
        ZERO_BOILERPLATE,
        EXPLICIT_CONTROL_AND_DEBUGGABILITY,
        AUTOMATIC_SCHEMA_MIGRATION
    }

    /**
     * Entity lưu trữ trong DB: chứa cả dữ liệu nghiệp vụ công khai lẫn trường nội bộ
     * ({@code internalCostCents}, {@code auditToken}) không được phép lộ ra API bên ngoài.
     */
    public record OrderEntity(
            String id,
            String customerId,
            long subtotalCents,
            long internalCostCents,
            String auditToken) {
    }

    /** DTO hợp đồng API trả cho client: chỉ chứa các trường công khai đã cam kết. */
    public record OrderResponse(String id, String customerId, long subtotalCents) {
    }

    /** Chuyển đổi từ {@code OrderEntity} sang {@code OrderResponse}. */
    public static final class OrderDtoMapper {

        private OrderDtoMapper() {
        }

        public static OrderResponse toResponse(OrderEntity entity) {
            // SOLUTION-BEGIN throw Q2
            if (entity == null) {
                throw new IllegalArgumentException("OrderEntity không được null.");
            }
            return new OrderResponse(entity.id(), entity.customerId(), entity.subtotalCents());
            // SOLUTION-END
        }

        public static List<OrderResponse> toResponses(List<OrderEntity> entities) {
            // SOLUTION-BEGIN throw Q2
            if (entities == null) {
                throw new IllegalArgumentException("Danh sách OrderEntity không được null.");
            }
            return entities.stream().map(OrderDtoMapper::toResponse).toList();
            // SOLUTION-END
        }
    }

    // Q1 — tên các field nội bộ của OrderEntity sẽ bị lộ nếu serialize trực tiếp OrderEntity.
    static final Set<String> Q1_LEAKED_INTERNAL_FIELDS = Set.of("internalCostCents", "auditToken"); // SOLUTION-VALUE

    // Q2 — DTO giải quyết vấn đề gì.
    static final Purpose Q2_DTO_PURPOSE = Purpose.SEPARATE_API_CONTRACT_FROM_STORAGE_MODEL; // SOLUTION-VALUE

    // Q3 — thế mạnh chính của mapping thủ công.
    static final MappingStrength Q3_MANUAL_MAPPING_STRENGTH = MappingStrength.EXPLICIT_CONTROL_AND_DEBUGGABILITY; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Expose Entity trực tiếp buộc API phải phản ánh đúng cấu trúc bảng DB: đổi tên cột hay tách
 * bảng sẽ phá vỡ hợp đồng với client. Ngoài ra, các trường nội bộ nhạy cảm (như internalCostCents,
 * auditToken) rất dễ bị serialize nhầm ra ngoài hoặc vướng lỗi lazy loading của ORM.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * DTO tách biệt hợp đồng API với mô hình lưu trữ. Nhờ có lớp DTO và mapper tường minh,
 * dữ liệu trả ra client được kiểm soát chặt (chỉ gồm id, customerId, subtotalCents) và schema
 * database có thể tiến hóa độc lập mà không làm gãy client.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Mapping thủ công minh bạch, dễ đặt breakpoint debug, không có phép màu ẩn lúc runtime hay
 * lúc biên dịch và kiểm tra thiếu trường ngay qua compiler. Mapper library (như MapStruct) giảm
 * code lặp khi có hàng chục DTO lớn, nhưng đòi hỏi học quy ước và dễ che khuất chuyển đổi ngầm.
 * SOLUTION-END
 */
