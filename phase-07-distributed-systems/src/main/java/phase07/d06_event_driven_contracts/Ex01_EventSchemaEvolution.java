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
    static final EventStyleTradeoff Q1_ECST_TRADEOFF = EventStyleTradeoff.NOTIFICATION_REQUIRES_CALLBACK_ECST_CARRIES_SNAPSHOT; // SOLUTION-VALUE

    // Q3 — Thêm một field optional vào event schema có giữ tương thích không?
    static final Boolean Q3_ADDING_OPTIONAL_FIELD_IS_COMPATIBLE = true; // SOLUTION-VALUE

    // Q5 — Lỗi xảy ra khi không kiểm tra aggregateVersion lúc event đến đảo thứ tự.
    static final OutOfOrderFailure Q5_OUT_OF_ORDER_FAILURE = OutOfOrderFailure.STALE_EVENT_OVERWRITES_NEWER_STATE; // SOLUTION-VALUE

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
            // SOLUTION-BEGIN throw Q2
            if (eventId == null || eventId.isBlank()
                    || eventType == null || eventType.isBlank()
                    || aggregateId == null || aggregateId.isBlank()
                    || correlationId == null || correlationId.isBlank()) {
                throw new IllegalArgumentException("eventId, eventType, aggregateId, correlationId must not be blank");
            }
            if (occurredAt == null) {
                throw new IllegalArgumentException("occurredAt must not be null");
            }
            if (schemaVersion < 1 || aggregateVersion < 1) {
                throw new IllegalArgumentException("schemaVersion and aggregateVersion must be >= 1");
            }
            if (payload == null) {
                throw new IllegalArgumentException("payload must not be null");
            }
            payload = Map.copyOf(payload);
            // SOLUTION-END
        }
    }

    public static final class SchemaCompatibilityChecker {

        private SchemaCompatibilityChecker() {
        }

        public static CompatibilityReport checkBackwardCompatible(
                Map<String, FieldSpec> oldSchema,
                Map<String, FieldSpec> newSchema) {
            // SOLUTION-BEGIN throw Q3
            if (oldSchema == null || newSchema == null) {
                throw new IllegalArgumentException("oldSchema and newSchema must not be null");
            }
            List<String> breaks = new ArrayList<>();
            for (Map.Entry<String, FieldSpec> entry : oldSchema.entrySet()) {
                String field = entry.getKey();
                FieldSpec oldSpec = entry.getValue();
                FieldSpec newSpec = newSchema.get(field);
                if (newSpec == null) {
                    breaks.add("Removed field: " + field);
                } else if (!oldSpec.type().equals(newSpec.type())) {
                    breaks.add("Changed type for " + field + ": " + oldSpec.type() + " -> " + newSpec.type());
                }
            }
            for (Map.Entry<String, FieldSpec> entry : newSchema.entrySet()) {
                String field = entry.getKey();
                FieldSpec newSpec = entry.getValue();
                if (!oldSchema.containsKey(field) && newSpec.required() && !newSpec.hasDefault()) {
                    breaks.add("Added required field without default: " + field);
                }
            }
            return new CompatibilityReport(breaks.isEmpty(), breaks);
            // SOLUTION-END
        }
    }

    public static final class OutOfOrderEventGuard {

        private final ConcurrentHashMap<String, Long> versions = new ConcurrentHashMap<>();

        public boolean applyIfNewer(EventEnvelope envelope, Runnable projector) {
            // SOLUTION-BEGIN throw Q4
            if (envelope == null || projector == null) {
                throw new IllegalArgumentException("envelope and projector must not be null");
            }
            boolean[] applied = {false};
            versions.compute(envelope.aggregateId(), (id, current) -> {
                long last = current == null ? 0L : current;
                if (envelope.aggregateVersion() <= last) {
                    return last;
                }
                projector.run();
                applied[0] = true;
                return envelope.aggregateVersion();
            });
            return applied[0];
            // SOLUTION-END
        }

        public long lastVersion(String aggregateId) {
            return versions.getOrDefault(aggregateId, 0L);
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Notification Event chỉ chứa ID nên payload nhỏ và luôn buộc consumer gọi API ngược về producer để lấy
 * dữ liệu mới nhất (tạo temporal coupling). Ngược lại Event-Carried State Transfer nhúng sẵn snapshot dữ
 * liệu vào event giúp consumer tự chủ xử lý cục bộ dù producer tạm thời chậm hoặc ngừng hoạt động.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Một event envelope chuẩn cần có eventId (deduplication), eventType + schemaVersion (routing và giải mã),
 * occurredAt (thời điểm nghiệp vụ), aggregateId + aggregateVersion (phân vùng và thứ tự nhân quả), và
 * correlationId (truy vết xuyên service).
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Thêm field tùy chọn hoặc field có giá trị mặc định vẫn giữ được tương thích để consumer mới đọc event cũ
 * hoặc bỏ qua field chưa biết. Ngược lại, xóa/đổi tên field, đổi kiểu dữ liệu, hoặc thêm field bắt buộc
 * không có default là breaking change cần tăng major version hoặc áp dụng expand-and-contract.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Dù partition key giữ thứ tự theo partition, sự kiện vẫn có thể đến lệch thứ tự khi đi qua DLQ replay,
 * retry topic bất đồng bộ, nhiều producer, hoặc khi tăng số partition giữa chừng. Kiểm tra
 * aggregateVersion bảo vệ state ở consumer luôn tiến đơn điệu.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Nếu áp dụng sự kiện v1 sau khi đã áp dụng v2, read model sẽ bị ghi đè ngược về trạng thái cũ (ví dụ đơn
 * hàng đã PAID hoặc CANCELLED quay lại PENDING). Consumer phải từ chối event cũ và đồng thời ghi log cảnh
 * báo để phát hiện lỗi pipeline hoặc nguồn phát.
 * SOLUTION-END
 */
