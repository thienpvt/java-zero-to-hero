package phase09.d16_horizontal_scaling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d16_horizontal_scaling.Ex01_HorizontalScaling.ConsistentHashRing;
import phase09.d16_horizontal_scaling.Ex01_HorizontalScaling.PoolBudgetCheck;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_HorizontalScalingTest {

    private static final String HINT_Q3 =
            "10 instance × tối đa 20 connection/instance = tổng số connection có thể mở tới DB.";

    @Test
    @DisplayName("Q3 dự đoán: 10 instance × pool 20 cần 200 connection, vượt ngưỡng DB 150")
    void q03_dbPoolExplosion_prediction() {
        PoolBudgetCheck check = Ex01_HorizontalScaling.evaluateDbPoolBudget(10, 20, 150, 10);
        assertFalse(check.safe());
        assertEquals(140, check.availableForApps());
        assertEquals(14, check.maxSafePoolPerInstance());
        assertPrediction("Q3_TEN_INSTANCES_POOL_20_TOTAL_CONNS", check.requiredConnections(),
                Ex01_HorizontalScaling.Q3_TEN_INSTANCES_POOL_20_TOTAL_CONNS, HINT_Q3);
    }

    @Test
    @DisplayName("B1 code: evaluateDbPoolBudget kiểm tra ngưỡng an toàn và từ chối input sai")
    void b01_evaluateDbPoolBudget_safeAndValidation() {
        PoolBudgetCheck safeCheck = Ex01_HorizontalScaling.evaluateDbPoolBudget(5, 20, 150, 10);
        assertEquals(100, safeCheck.requiredConnections());
        assertEquals(140, safeCheck.availableForApps());
        assertTrue(safeCheck.safe());
        assertEquals(28, safeCheck.maxSafePoolPerInstance());

        assertThrows(IllegalArgumentException.class,
                () -> Ex01_HorizontalScaling.evaluateDbPoolBudget(0, 10, 100, 5));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_HorizontalScaling.evaluateDbPoolBudget(4, 10, 10, 10));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_HorizontalScaling.evaluateDbPoolBudget(4, 10, 100, -1));
    }

    @Test
    @DisplayName("B1 code: ConsistentHashRing dịch chuyển ít key hơn hẳn modulo khi mất 1 trong 4 node")
    void b01_consistentHashRing_minimizesKeyRemappingOnNodeRemoval() {
        List<String> initialNodes = List.of("app-1", "app-2", "app-3", "app-4");
        ConsistentHashRing ring = new ConsistentHashRing(initialNodes, 64);

        int totalKeys = 400;
        Map<String, String> beforeRing = new HashMap<>();
        int[] beforeModulo = new int[totalKeys];
        for (int i = 0; i < totalKeys; i++) {
            String key = "session-user-" + i;
            beforeRing.put(key, ring.routeNode(key));
            beforeModulo[i] = Math.floorMod(ConsistentHashRing.fnv1a32(key), 4);
        }

        ring.removeNode("app-3");

        int ringMoved = 0;
        int moduloMoved = 0;
        for (int i = 0; i < totalKeys; i++) {
            String key = "session-user-" + i;
            if (!beforeRing.get(key).equals(ring.routeNode(key))) {
                ringMoved++;
            }
            if (beforeModulo[i] != Math.floorMod(ConsistentHashRing.fnv1a32(key), 3)) {
                moduloMoved++;
            }
        }
        // Consistent hashing chỉ di chuyển khoảng ~1/4 keys (thực tế < 40%), ít hơn nhiều so với modulo (~75%).
        assertTrue(ringMoved > 0 && ringMoved < totalKeys * 0.40,
                "Expected bounded remapping (<40%), got " + ringMoved + "/" + totalKeys);
        assertTrue(ringMoved < moduloMoved,
                "Consistent ring moved (" + ringMoved + ") should be well below modulo moved (" + moduloMoved + ")");
    }

    @Test
    @DisplayName("B1 code: ConsistentHashRing kiểm tra ring rỗng và input không hợp lệ")
    void b01_consistentHashRing_validation() {
        ConsistentHashRing ring = new ConsistentHashRing(List.of("n1"), 8);
        assertEquals("n1", ring.routeNode("k1"));
        assertThrows(NullPointerException.class, () -> new ConsistentHashRing(null, 10));
        assertThrows(IllegalArgumentException.class, () -> new ConsistentHashRing(List.of(), 10));
        assertThrows(IllegalArgumentException.class, () -> new ConsistentHashRing(List.of("n1", "n1"), 10));
        assertThrows(IllegalArgumentException.class, () -> new ConsistentHashRing(List.of("n1"), 0));
        assertThrows(IllegalArgumentException.class, () -> ring.routeNode(" "));
        ring.removeNode("n1");
        assertThrows(IllegalStateException.class, () -> ring.routeNode("k1"));
    }
}
