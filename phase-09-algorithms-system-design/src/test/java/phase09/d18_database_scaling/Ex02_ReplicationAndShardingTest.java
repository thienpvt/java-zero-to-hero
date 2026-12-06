package phase09.d18_database_scaling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d18_database_scaling.Ex02_ReplicationAndSharding.ReadTarget;
import phase09.d18_database_scaling.Ex02_ReplicationAndSharding.SkewReport;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_ReplicationAndShardingTest {

    private static final String HINT_B2_OWN =
            "Replica mới ở LSN 102, chưa apply tới LSN 105 nên read-your-writes phải đọc PRIMARY.";
    private static final String HINT_B2_CAUSAL =
            "Replica ở LSN 102 đã vượt qua mốc yêu cầu LSN 100 nên đọc từ REPLICA vẫn đủ mới.";

    @Test
    @DisplayName("B2 dự đoán: read-your-writes khi replica tụt LSN phải về PRIMARY, causal read về REPLICA")
    void b02_readYourWrites_prediction() {
        long replicaLsn = 102L;
        ReadTarget ownOrder = Ex02_ReplicationAndSharding.routeRead(105L, replicaLsn);
        ReadTarget causal = Ex02_ReplicationAndSharding.routeRead(100L, replicaLsn);
        assertPrediction("B2_OWN_ORDER_READ_TARGET", ownOrder,
                Ex02_ReplicationAndSharding.B2_OWN_ORDER_READ_TARGET, HINT_B2_OWN);
        assertPrediction("B2_CAUSAL_READ_TARGET", causal,
                Ex02_ReplicationAndSharding.B2_CAUSAL_READ_TARGET, HINT_B2_CAUSAL);
    }

    @Test
    @DisplayName("B2 code: routeRead xử lý mốc bằng LSN và từ chối LSN âm")
    void b02_routeRead_boundaryAndValidation() {
        assertEquals(ReadTarget.REPLICA, Ex02_ReplicationAndSharding.routeRead(102L, 102L));
        assertEquals(ReadTarget.PRIMARY, Ex02_ReplicationAndSharding.routeRead(103L, 102L));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ReplicationAndSharding.routeRead(-1L, 10L));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ReplicationAndSharding.routeRead(10L, -1L));
    }

    @Test
    @DisplayName("B3 code: shard theo country gây hot-partition skew nặng hơn hẳn customerId")
    void b03_shardSkewRatio_exposesHotPartition() {
        List<String> byCountry = new ArrayList<>();
        for (int i = 0; i < 95; i++) {
            byCountry.add("VN");
        }
        byCountry.addAll(List.of("SG", "JP", "TH", "US", "AU"));

        List<String> byCustomerId = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            byCustomerId.add("cust-" + i);
        }

        SkewReport skewed = Ex02_ReplicationAndSharding.shardSkewRatio(byCountry, 4);
        SkewReport balanced = Ex02_ReplicationAndSharding.shardSkewRatio(byCustomerId, 4);

        assertEquals(25.0, skewed.averagePerShard());
        assertTrue(skewed.skewRatio() >= 3.8, "Expected hot shard >= 95/25, got " + skewed.skewRatio());
        assertTrue(balanced.skewRatio() <= 1.6, "Expected balanced customerId skew <= 1.6, got " + balanced.skewRatio());
    }

    @Test
    @DisplayName("B3 code: shardSkewRatio từ chối input rỗng, null hoặc shardCount < 1")
    void b03_shardSkewRatio_validation() {
        assertEquals(1.0, Ex02_ReplicationAndSharding.shardSkewRatio(List.of("k1"), 1).skewRatio());
        assertThrows(NullPointerException.class,
                () -> Ex02_ReplicationAndSharding.shardSkewRatio(null, 4));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ReplicationAndSharding.shardSkewRatio(List.of(), 4));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ReplicationAndSharding.shardSkewRatio(Collections.singletonList(null), 4));
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ReplicationAndSharding.shardSkewRatio(List.of("k1"), 0));
    }
}
