package phase09.d22_design_capstone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d22_design_capstone.Ex01_DesignCapstone.ArchitectureAudit;
import phase09.d22_design_capstone.Ex01_DesignCapstone.DesignViolation;
import phase09.d22_design_capstone.Ex01_DesignCapstone.InventoryProtection;
import phase09.d22_design_capstone.Ex01_DesignCapstone.SystemDesignSpec;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_DesignCapstoneTest {

    private static final String HINT_B1 =
            "synchronized chỉ khóa trong một JVM; hai app instance có hai lock riêng nên vẫn có thể oversell.";

    @Test
    @DisplayName("B1 dự đoán: Java synchronized trong JVM không bảo vệ inventory qua nhiều instance")
    void b01_javaSynchronizedMultiInstance_prediction() {
        SystemDesignSpec multiInstanceWithInMemoryLock = new SystemDesignSpec(
                2, 10, 50, 1_000L, List.of(200L, 300L),
                InventoryProtection.IN_MEMORY_LOCK, false, false);
        List<DesignViolation> violations = ArchitectureAudit.audit(multiInstanceWithInMemoryLock);
        boolean safe = !violations.contains(DesignViolation.UNSAFE_MULTI_INSTANCE_INVENTORY_LOCK);
        assertPrediction("B1_JAVA_SYNCHRONIZED_SAFE_MULTI_INSTANCE", safe,
                Ex01_DesignCapstone.B1_JAVA_SYNCHRONIZED_SAFE_MULTI_INSTANCE, HINT_B1);
    }

    @Test
    @DisplayName("B3 code: ArchitectureAudit trả danh sách rỗng cho thiết kế hợp lệ")
    void b03_audit_cleanDesignPassesWithZeroViolations() {
        SystemDesignSpec clean = new SystemDesignSpec(
                4, 20, 100, 1_000L, List.of(300L, 400L),
                InventoryProtection.DB_CONDITIONAL_UPDATE, false, false);
        assertEquals(List.of(), ArchitectureAudit.audit(clean));

        // 1 instance với in-memory lock không kích hoạt lỗi multi-instance.
        SystemDesignSpec singleInstance = new SystemDesignSpec(
                1, 10, 20, 500L, List.of(500L),
                InventoryProtection.IN_MEMORY_LOCK, false, false);
        assertEquals(List.of(), ArchitectureAudit.audit(singleInstance));
    }

    @Test
    @DisplayName("B3 code: ArchitectureAudit phát hiện đủ 5 vi phạm theo đúng thứ tự enum")
    void b03_audit_detectsAllViolationsInEnumOrder() {
        SystemDesignSpec broken = new SystemDesignSpec(
                4, 30, 100, 1_000L, List.of(600L, 600L),
                InventoryProtection.IN_MEMORY_LOCK, true, true);
        assertEquals(List.of(
                DesignViolation.DB_POOL_OVERSUBSCRIBED,
                DesignViolation.TIMEOUT_BUDGET_EXCEEDED,
                DesignViolation.UNSAFE_MULTI_INSTANCE_INVENTORY_LOCK,
                DesignViolation.STALE_INVENTORY_CACHE,
                DesignViolation.HIGH_CARDINALITY_METRICS
        ), ArchitectureAudit.audit(broken));
    }

    @Test
    @DisplayName("B2 code: SystemDesignSpec và ArchitectureAudit từ chối input null hoặc không dương")
    void b02_specValidation_rejectsInvalidInputs() {
        assertEquals(List.of(), ArchitectureAudit.audit(new SystemDesignSpec(
                1, 1, 1, 100L, List.of(50L), InventoryProtection.DB_PESSIMISTIC_ROW_LOCK, false, false)));
        assertThrows(IllegalArgumentException.class, () -> new SystemDesignSpec(
                0, 10, 50, 1_000L, List.of(100L), InventoryProtection.DB_PESSIMISTIC_ROW_LOCK, false, false));
        assertThrows(IllegalArgumentException.class, () -> new SystemDesignSpec(
                1, 10, 50, 0L, List.of(100L), InventoryProtection.DB_PESSIMISTIC_ROW_LOCK, false, false));
        assertThrows(NullPointerException.class, () -> new SystemDesignSpec(
                1, 10, 50, 1_000L, null, InventoryProtection.DB_PESSIMISTIC_ROW_LOCK, false, false));
        assertThrows(NullPointerException.class, () -> new SystemDesignSpec(
                1, 10, 50, 1_000L, List.of(100L), null, false, false));
        assertThrows(IllegalArgumentException.class, () -> new SystemDesignSpec(
                1, 10, 50, 1_000L, Collections.singletonList(null), InventoryProtection.DB_PESSIMISTIC_ROW_LOCK, false, false));
        assertThrows(IllegalArgumentException.class, () -> new SystemDesignSpec(
                1, 10, 50, 1_000L, List.of(0L), InventoryProtection.DB_PESSIMISTIC_ROW_LOCK, false, false));
        assertThrows(NullPointerException.class, () -> ArchitectureAudit.audit(null));
    }
}
