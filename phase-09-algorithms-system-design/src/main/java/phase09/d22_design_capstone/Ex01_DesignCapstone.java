package phase09.d22_design_capstone;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

/**
 * System Design — Capstone.
 * <p>
 * Source prompt verbatim (09-algorithms-system-design.md):
 * <pre>
 * Phát triển thiết kế cho service đã xây ở các giai đoạn trước; không cần triển khai lại distributed system chỉ để chứng minh sơ đồ. Capstone bao gồm một thí nghiệm local bounded như bài thực hành mục 18: dataset và concurrency cố định, một thay đổi có lý do, đo before/after throughput, p95, error rate và pool wait; mọi dữ liệu/database dùng phải disposable. Tách rõ giả định thiết kế khỏi số đo thí nghiệm.
 *
 * Nộp sơ đồ request/data flow và ghi chú ngắn gồm:
 *
 * - Requirement, SLO và giả định tải có đơn vị; phân biệt ước lượng với số đo.
 * - API, data ownership, transaction boundary và invariant order/inventory.
 * - Lý do chọn modular monolith hay thành phần bổ sung; nêu rõ non-goals.
 * - Cách giữ đúng tồn kho khi có nhiều request/instance; không coi Java lock trong process là distributed lock.
 * - Ít nhất ba failure scenario, timeout/retry/idempotency behavior và tín hiệu quan sát.
 * - Security boundary, dữ liệu nhạy cảm, retention và access control.
 * - Trade-off được chọn, lựa chọn bị loại và bằng chứng cần thu thập trước khi đổi kiến trúc.
 * - Kết quả thí nghiệm local: setup, dataset, concurrency, thay đổi duy nhất, throughput/p95/error rate/pool wait trước và sau; ghi rõ đây là phép đo cục bộ, không phải SLO production.
 * </pre>
 * <p>
 * Lưu ý: {@link ArchitectureAudit} kiểm tra bất biến thiết kế tất định trên {@link SystemDesignSpec};
 * số đo cục bộ mục 18 xem {@code phase09.d18_database_scaling.Ex01_DatabaseScaling} và
 * {@code evidence/2026-10-05-pool-comparison/measurement.txt}.
 * <p>
 * B1 [DỰ ĐOÁN] Trong kiến trúc chạy nhiều app instance, {@code synchronized} trong JVM có bảo vệ được
 *   tồn kho (inventory) khỏi oversell không? Điền {@code B1_JAVA_SYNCHRONIZED_SAFE_MULTI_INSTANCE} (thay {@code null}).
 * <p>
 * B2 [CODE] Cài {@link SystemDesignSpec} validate các tham số thiết kế:
 *   {@code instances > 0}, {@code poolPerInstance > 0}, {@code dbMaxConnections > 0},
 *   {@code clientTimeoutMs > 0}, danh sách {@code sequentialDownstreamTimeoutsMs} không null
 *   và mọi phần tử {@code > 0}, {@code inventoryProtection != null}.
 * <p>
 * B3 [CODE] Cài {@link ArchitectureAudit#audit(SystemDesignSpec)} trả về danh sách {@link DesignViolation}
 *   theo thứ tự khai báo enum:
 *   <ul>
 *     <li>{@link DesignViolation#DB_POOL_OVERSUBSCRIBED}: khi {@code (long) instances * poolPerInstance > dbMaxConnections}.</li>
 *     <li>{@link DesignViolation#TIMEOUT_BUDGET_EXCEEDED}: khi tổng {@code sequentialDownstreamTimeoutsMs > clientTimeoutMs} (dùng {@code Math.addExact}).</li>
 *     <li>{@link DesignViolation#UNSAFE_MULTI_INSTANCE_INVENTORY_LOCK}: khi {@code instances > 1} và {@code inventoryProtection == IN_MEMORY_LOCK}.</li>
 *     <li>{@link DesignViolation#STALE_INVENTORY_CACHE}: khi {@code cachesLiveStockWithoutInvalidation == true}.</li>
 *     <li>{@link DesignViolation#HIGH_CARDINALITY_METRICS}: khi {@code usesUserIdInMetricLabels == true}.</li>
 *   </ul>
 * <p>
 * B4 [THÍ NGHIỆM &amp; GHI CHÚ]: đối chiếu phần {@code MODEL B1..B4} ở cuối file với checklist 8 mục của
 *   capstone (tách rõ giả định thiết kế với phép đo cục bộ trong {@code d18_database_scaling}).
 */
final class Ex01_DesignCapstone {

    private Ex01_DesignCapstone() {
    }

    static final Boolean B1_JAVA_SYNCHRONIZED_SAFE_MULTI_INSTANCE = null;

    enum InventoryProtection {
        IN_MEMORY_LOCK,
        DB_CONDITIONAL_UPDATE,
        DB_PESSIMISTIC_ROW_LOCK
    }

    enum DesignViolation {
        DB_POOL_OVERSUBSCRIBED,
        TIMEOUT_BUDGET_EXCEEDED,
        UNSAFE_MULTI_INSTANCE_INVENTORY_LOCK,
        STALE_INVENTORY_CACHE,
        HIGH_CARDINALITY_METRICS
    }

    record SystemDesignSpec(
            int instances,
            int poolPerInstance,
            int dbMaxConnections,
            long clientTimeoutMs,
            List<Long> sequentialDownstreamTimeoutsMs,
            InventoryProtection inventoryProtection,
            boolean cachesLiveStockWithoutInvalidation,
            boolean usesUserIdInMetricLabels) {
        SystemDesignSpec {
            throw new UnsupportedOperationException("TODO B2");
        }
    }

    static final class ArchitectureAudit {

        private ArchitectureAudit() {
        }

        static List<DesignViolation> audit(SystemDesignSpec spec) {
            throw new UnsupportedOperationException("TODO B3");
        }
    }
}

/* ANSWER B1..B4:
 *
 */
