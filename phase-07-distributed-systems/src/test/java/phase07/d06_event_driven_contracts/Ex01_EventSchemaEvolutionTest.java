package phase07.d06_event_driven_contracts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase07.support.Predictions.assertPrediction;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase07.d06_event_driven_contracts.Ex01_EventSchemaEvolution.CompatibilityReport;
import phase07.d06_event_driven_contracts.Ex01_EventSchemaEvolution.EventEnvelope;
import phase07.d06_event_driven_contracts.Ex01_EventSchemaEvolution.EventStyleTradeoff;
import phase07.d06_event_driven_contracts.Ex01_EventSchemaEvolution.FieldSpec;
import phase07.d06_event_driven_contracts.Ex01_EventSchemaEvolution.OutOfOrderEventGuard;
import phase07.d06_event_driven_contracts.Ex01_EventSchemaEvolution.OutOfOrderFailure;
import phase07.d06_event_driven_contracts.Ex01_EventSchemaEvolution.SchemaCompatibilityChecker;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_EventSchemaEvolutionTest {

    private static EventEnvelope envelope(String eventId, String aggId, long version, String status) {
        return new EventEnvelope(
                eventId,
                "OrderStateChanged",
                1,
                Instant.parse("2026-10-01T10:00:00Z"),
                aggId,
                "corr-1",
                version,
                Map.of("status", status));
    }

    @Test
    @DisplayName("Q1 dự đoán: đánh đổi Notification Event vs Event-Carried State Transfer")
    void q01_prediction() {
        assertPrediction(
                "Q1_ECST_TRADEOFF",
                EventStyleTradeoff.NOTIFICATION_REQUIRES_CALLBACK_ECST_CARRIES_SNAPSHOT,
                Ex01_EventSchemaEvolution.Q1_ECST_TRADEOFF,
                "Notification buộc gọi lại producer, còn ECST mang theo snapshot trạng thái.");
    }

    @Test
    @DisplayName("Q2: EventEnvelope validate metadata bắt buộc và bất biến payload")
    void q02_envelopeValidatesRequiredMetadata() {
        EventEnvelope valid = envelope("ev-1", "ord-1", 1L, "CREATED");
        assertEquals("ord-1", valid.aggregateId());
        assertEquals(1L, valid.aggregateVersion());
        assertEquals("CREATED", valid.payload().get("status"));

        assertThrows(IllegalArgumentException.class, () -> new EventEnvelope(
                " ", "OrderCreated", 1, Instant.now(), "ord-1", "corr", 1, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new EventEnvelope(
                "ev-2", "OrderCreated", 0, Instant.now(), "ord-1", "corr", 1, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new EventEnvelope(
                "ev-3", "OrderCreated", 1, Instant.now(), "ord-1", "corr", 0, Map.of()));
    }

    @Test
    @DisplayName("Q3 dự đoán + code: SchemaCompatibilityChecker phân biệt nâng cấp an toàn với breaking change")
    void q03_predictionAndSchemaCompatibilityChecker() {
        Map<String, FieldSpec> v1 = Map.of(
                "orderId", new FieldSpec("string", true, false),
                "totalCents", new FieldSpec("long", true, false));
        Map<String, FieldSpec> v2Compatible = Map.of(
                "orderId", new FieldSpec("string", true, false),
                "totalCents", new FieldSpec("long", true, false),
                "couponCode", new FieldSpec("string", false, false));

        CompatibilityReport okReport = SchemaCompatibilityChecker.checkBackwardCompatible(v1, v2Compatible);
        assertPrediction(
                "Q3_ADDING_OPTIONAL_FIELD_IS_COMPATIBLE",
                okReport.compatible(),
                Ex01_EventSchemaEvolution.Q3_ADDING_OPTIONAL_FIELD_IS_COMPATIBLE,
                "Thêm field optional không làm gãy dữ liệu hoặc consumer tương thích.");
        assertTrue(okReport.breakingReasons().isEmpty());

        Map<String, FieldSpec> v2Breaking = Map.of(
                "orderId", new FieldSpec("string", true, false),
                "totalCents", new FieldSpec("string", true, false),
                "currency", new FieldSpec("string", true, false));
        CompatibilityReport badReport = SchemaCompatibilityChecker.checkBackwardCompatible(v1, v2Breaking);
        assertFalse(badReport.compatible());
        assertEquals(2, badReport.breakingReasons().size());
    }

    @Test
    @DisplayName("Q4: OutOfOrderEventGuard chặn event cũ hoặc trùng version ghi đè trạng thái mới")
    void q04_outOfOrderGuardDropsStaleAndDuplicateEvents() {
        OutOfOrderEventGuard guard = new OutOfOrderEventGuard();
        List<String> appliedStates = new ArrayList<>();

        assertTrue(guard.applyIfNewer(envelope("ev-2", "ord-7", 2L, "PAID"),
                () -> appliedStates.add("v2:PAID")));
        assertFalse(guard.applyIfNewer(envelope("ev-1", "ord-7", 1L, "CREATED"),
                () -> appliedStates.add("v1:CREATED")), "Event v1 đến muộn phải bị bỏ qua.");
        assertFalse(guard.applyIfNewer(envelope("ev-2-dup", "ord-7", 2L, "PAID"),
                () -> appliedStates.add("v2:DUP")), "Bản sao v2 phải bị bỏ qua.");
        assertTrue(guard.applyIfNewer(envelope("ev-3", "ord-7", 3L, "SHIPPED"),
                () -> appliedStates.add("v3:SHIPPED")));

        assertEquals(List.of("v2:PAID", "v3:SHIPPED"), appliedStates);
        assertEquals(3L, guard.lastVersion("ord-7"));

        assertThrows(IllegalArgumentException.class, () -> guard.applyIfNewer(null, () -> {}));
    }

    @Test
    @DisplayName("Q5 dự đoán: hậu quả khi bỏ qua kiểm tra aggregateVersion lúc nhận event sai thứ tự")
    void q05_prediction() {
        assertPrediction(
                "Q5_OUT_OF_ORDER_FAILURE",
                OutOfOrderFailure.STALE_EVENT_OVERWRITES_NEWER_STATE,
                Ex01_EventSchemaEvolution.Q5_OUT_OF_ORDER_FAILURE,
                "Event phiên bản cũ đến sau sẽ ghi đè trạng thái mới hơn trên read model.");
    }
}
