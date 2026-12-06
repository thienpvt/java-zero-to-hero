package phase07.d06_event_driven_contracts;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Event-Driven Contracts — Bài 6: Event Envelope, Schema Evolution và Out-of-Order Guard.
 *
 * <p>Nguồn: 07-distributed-systems.md, mục 6, câu 1–5. Thuần JVM deterministic (&lt; 10ms).
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@link EventEnvelope}: record gồm {@code eventId}, {@code eventType}, {@code schemaVersion},
 *       {@code occurredAt}, {@code aggregateId}, {@code correlationId}, {@code aggregateVersion}, {@code payload}.
 *       Validate trong {@code validateEnvelope(EventEnvelope)} hoặc compact constructor:
 *       mọi chuỗi non-blank, {@code occurredAt != null}, {@code schemaVersion >= 1}, {@code aggregateVersion >= 1},
 *       {@code payload != null} (bản sao bất biến {@code Map.copyOf}).</li>
 *   <li>{@link SchemaCompatibilityChecker#checkBackwardCompatible(Map, Map)}:
 *     <ul>
 *       <li>Mỗi schema là {@code Map<String, FieldSpec>} với {@code FieldSpec(String type, boolean required, boolean hasDefault)}.</li>
 *       <li>Backward compatible (consumer đọc bằng {@code newSchema} hoặc producer nâng cấp lên {@code newSchema} mà consumer cũ/mới vẫn an toàn):
 *         <ul>
 *           <li>Mọi field đã có trong {@code oldSchema} vẫn còn trong {@code newSchema} với CÙNG {@code type} (nếu xóa field hoặc đổi {@code type} -> BREAKING).</li>
 *           <li>Field mới thêm vào {@code newSchema} chỉ tương thích khi {@code !required || hasDefault} (thêm field bắt buộc không default -> BREAKING).</li>
 *         </ul>
 *       </li>
 *       <li>Trả về {@link CompatibilityReport(boolean compatible, List<String> breakingReasons)} bất biến.</li>
 *     </ul>
 *   </li>
 *   <li>{@link OutOfOrderEventGuard#applyIfNewer(EventEnvelope, Runnable)}:
 *     <ul>
 *       <li>Validate {@code envelope != null} và {@code projector != null}.</li>
 *       <li>Theo dõi {@code lastAppliedVersion} cho mỗi {@code aggregateId} bằng đồng bộ hóa an toàn theo aggregate
 *           (chỉ áp dụng khi {@code envelope.aggregateVersion() > lastVersion}).</li>
 *       <li>Nếu cũ hơn hoặc bằng ({@code <= lastVersion}): bỏ qua không chạy {@code projector} và trả {@code false}.
 *           Nếu mới hơn: chạy {@code projector.run()}, cập nhật version mới và trả {@code true}.</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Notification Event và Event-Carried State Transfer khác nhau ở điểm đánh đổi nào?
 *   Bắt đầu   : điền {@code Q1_ECST_TRADEOFF} bằng {@link EventStyleTradeoff}.
 *   Kiểm chứng: chạy {@code q01_prediction} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi: test xanh và nêu rõ temporal coupling vs payload snapshot.
 * <p>
 * Q2 [CODE] Những trường metadata tối thiểu nào cần có trong một event envelope dùng cho production?
 *   Bắt đầu   : cài {@link EventEnvelope} compact constructor validate đủ các trường bắt buộc.
 *   Kiểm chứng: chạy {@code q02_envelopeValidatesRequiredMetadata} và viết {@code ANSWER Q2}.
 *   Hoàn thành khi: envelope hợp lệ khởi tạo thành công, thiếu/sai trường metadata ném {@link IllegalArgumentException}.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Thay đổi schema nào giữ được backward compatibility và thay đổi nào là breaking change?
 *   Bắt đầu   : giả sử {@code OrderConfirmed v1} có {@code orderId:string(required)} và {@code totalCents:long(required)};
 *               {@code v2} thêm {@code couponCode:string(optional, hasDefault=false)} và giữ nguyên các field cũ.
 *               Điền {@code Q3_ADDING_OPTIONAL_FIELD_IS_COMPATIBLE} và cài {@link SchemaCompatibilityChecker#checkBackwardCompatible(Map, Map)}.
 *   Kiểm chứng: chạy {@code q03_predictionAndSchemaCompatibilityChecker} và viết {@code ANSWER Q3}.
 *   Hoàn thành khi: thêm optional/default tương thích; xóa field, đổi kiểu, hoặc thêm required không default bị đánh dấu breaking.
 * <p>
 * Q4 [CODE] Vì sao consumer cần kiểm tra {@code aggregateVersion} ngay cả khi Kafka đã có partition key?
 *   Bắt đầu   : cài {@link OutOfOrderEventGuard#applyIfNewer(EventEnvelope, Runnable)}.
 *   Kiểm chứng: chạy {@code q04_outOfOrderGuardDropsStaleAndDuplicateEvents} và viết {@code ANSWER Q4}.
 *   Hoàn thành khi: event {@code v2} xử lý trước làm {@code v1} đến muộn bị bỏ qua, bản sao {@code v2} bị bỏ qua, {@code v3} được chấp nhận.
 * <p>
 * Q5 [DỰ ĐOÁN] Nếu bỏ qua kiểm tra {@code aggregateVersion} khi event đến sai thứ tự, lỗi dữ liệu gì sẽ xảy ra ở read model?
 *   Bắt đầu   : điền {@code Q5_OUT_OF_ORDER_FAILURE} bằng {@link OutOfOrderFailure}.
 *   Kiểm chứng: chạy {@code q05_prediction} và viết {@code ANSWER Q5}.
 *   Hoàn thành khi: test xanh và nêu rõ chiến lược khôi phục read model khi sự cố thứ tự xảy ra.
 */
public final class Ex01_EventSchemaEvolution {

    public enum EventStyleTradeoff {
        NOTIFICATION_REQUIRES_CALLBACK_ECST_CARRIES_SNAPSHOT,
        ECST_FORCES_SYNC_HTTP_CALL_BACK,
        BOTH_REQUIRE_SHARED_DATABASE
    }

    public enum OutOfOrderFailure {
        BROKER_REWRITES_OLD_VERSION_TO_NEW,
        STALE_EVENT_OVERWRITES_NEWER_STATE,
        NO_EFFECT_BECAUSE_JSON_IS_IMMUTABLE
    }

    public record FieldSpec(String type, boolean required, boolean hasDefault) {
        public FieldSpec {
            if (type == null || type.isBlank()) {
                throw new IllegalArgumentException("type must not be blank");
            }
        }
    }

    public record CompatibilityReport(boolean compatible, List<String> breakingReasons) {
        public CompatibilityReport {
            breakingReasons = breakingReasons == null ? List.of() : List.copyOf(breakingReasons);
        }
    }

    // Q1 — Đánh đổi giữa Notification Event và Event-Carried State Transfer.
    static final EventStyleTradeoff Q1_ECST_TRADEOFF = null;

    // Q3 — Thêm một field optional vào event schema có giữ tương thích không?
    static final Boolean Q3_ADDING_OPTIONAL_FIELD_IS_COMPATIBLE = null;

    // Q5 — Lỗi xảy ra khi không kiểm tra aggregateVersion lúc event đến đảo thứ tự.
    static final OutOfOrderFailure Q5_OUT_OF_ORDER_FAILURE = null;

    private Ex01_EventSchemaEvolution() {
    }

    public record EventEnvelope(
            String eventId,
            String eventType,
            int schemaVersion,
            Instant occurredAt,
            String aggregateId,
            String correlationId,
            long aggregateVersion,
            Map<String, Object> payload) {

        public EventEnvelope {
            throw new UnsupportedOperationException("TODO Q2");
        }
    }

    public static final class SchemaCompatibilityChecker {

        private SchemaCompatibilityChecker() {
        }

        public static CompatibilityReport checkBackwardCompatible(
                Map<String, FieldSpec> oldSchema,
                Map<String, FieldSpec> newSchema) {
            throw new UnsupportedOperationException("TODO Q3");
        }
    }

    public static final class OutOfOrderEventGuard {

        private final ConcurrentHashMap<String, Long> versions = new ConcurrentHashMap<>();

        public boolean applyIfNewer(EventEnvelope envelope, Runnable projector) {
            throw new UnsupportedOperationException("TODO Q4");
        }

        public long lastVersion(String aggregateId) {
            return versions.getOrDefault(aggregateId, 0L);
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
