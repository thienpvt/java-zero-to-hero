package phase09.d14_capacity_estimation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d14_capacity_estimation.Ex01_CapacityEstimation.CapacityEstimate;
import phase09.d14_capacity_estimation.Ex01_CapacityEstimation.WorkloadAssumptions;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_CapacityEstimationTest {

    private static final String HINT_Q1 =
            "11_000_000 / 86_400 làm tròn scale 6 HALF_UP = 127.314815; nhân peak factor 10.";
    private static final String HINT_Q2 =
            "1_000_000 * 2_048 * 365 = 747_520_000_000 logical bytes; nhân overhead 2 rồi replica 3.";

    @Test
    @DisplayName("Q1 dự đoán: peak total RPS cho 1M orders/day với 11 req/order và peak factor 10")
    void q01_peakTotalRps_prediction() {
        WorkloadAssumptions spec = new WorkloadAssumptions(1_000_000, 10, 1, 10, 2_048, 365, 2, 3);
        CapacityEstimate actual = Ex01_CapacityEstimation.estimateOrderSystem(spec);
        assertPrediction("Q1_PEAK_TOTAL_RPS_1M_ORDERS", actual.peakTotalRps(),
                Ex01_CapacityEstimation.Q1_PEAK_TOTAL_RPS_1M_ORDERS, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: physical bytes 365 ngày sau overhead ×2 và replica ×3")
    void q02_annualPhysicalBytes_prediction() {
        WorkloadAssumptions spec = new WorkloadAssumptions(1_000_000, 10, 1, 10, 2_048, 365, 2, 3);
        CapacityEstimate actual = Ex01_CapacityEstimation.estimateOrderSystem(spec);
        assertPrediction("Q2_ANNUAL_PHYSICAL_BYTES_1M_ORDERS", actual.annualPhysicalBytes(),
                Ex01_CapacityEstimation.Q2_ANNUAL_PHYSICAL_BYTES_1M_ORDERS, HINT_Q2);
    }

    @Test
    @DisplayName("B1 quy đổi requests mỗi ngày thành RPS với scale sáu")
    void b01_convertsDailyRequestsToRps() {
        assertEquals(new BigDecimal("11.574074"), Ex01_CapacityEstimation.averageRps(1_000_000));
    }

    @Test
    @DisplayName("B1 tính storage logical có kiểm tra overflow")
    void b01_calculatesLogicalStorageAndChecksOverflow() {
        assertEquals(new BigDecimal("747520000000"),
                Ex01_CapacityEstimation.storageBytes(1_000_000, 2_048, 365));
        assertThrows(ArithmeticException.class,
                () -> Ex01_CapacityEstimation.storageBytes(Long.MAX_VALUE, 2, 1));
    }

    @Test
    @DisplayName("B1 áp dụng overhead và replica mà không overflow hệ số int")
    void b01_calculatesPhysicalStorage() {
        assertEquals(new BigDecimal("4485120000000"),
                Ex01_CapacityEstimation.physicalBytes(new BigDecimal("747520000000"), 2, 3));
        assertEquals(new BigDecimal("21474836470"),
                Ex01_CapacityEstimation.physicalBytes(BigDecimal.TEN, Integer.MAX_VALUE, 1));
    }

    @Test
    @DisplayName("B1 estimateOrderSystem tách đúng write/read/total/peak RPS và storage")
    void b01_estimateOrderSystem_calculatesFullCurriculumModel() {
        WorkloadAssumptions spec = new WorkloadAssumptions(1_000_000, 10, 1, 10, 2_048, 365, 2, 3);
        CapacityEstimate est = Ex01_CapacityEstimation.estimateOrderSystem(spec);
        assertEquals(new BigDecimal("11.574074"), est.writeAvgRps());
        assertEquals(new BigDecimal("115.740741"), est.readAvgRps());
        assertEquals(new BigDecimal("127.314815"), est.totalAvgRps());
        assertEquals(new BigDecimal("1273.148150"), est.peakTotalRps());
        assertEquals(747_520_000_000L, est.annualLogicalBytes());
        assertEquals(new BigDecimal("4485120000000"), est.annualPhysicalBytes());
    }

    @Test
    @DisplayName("B1 từ chối đầu vào không dương hoặc null")
    void b01_rejectsNonPositiveInputs() {
        assertEquals(new BigDecimal("1.000000"), Ex01_CapacityEstimation.averageRps(86_400));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_CapacityEstimation.averageRps(0));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_CapacityEstimation.storageBytes(1, 0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_CapacityEstimation.physicalBytes(BigDecimal.ZERO, 2, 3));
        assertThrows(NullPointerException.class,
                () -> Ex01_CapacityEstimation.estimateOrderSystem(null));
        assertThrows(IllegalArgumentException.class,
                () -> new WorkloadAssumptions(100, 0, 0, 1, 1024, 1, 1, 1));
    }
}
