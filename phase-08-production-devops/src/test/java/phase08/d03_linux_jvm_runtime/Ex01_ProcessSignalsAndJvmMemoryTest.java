package phase08.d03_linux_jvm_runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase08.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase08.d03_linux_jvm_runtime.Ex01_ProcessSignalsAndJvmMemory.ContainerJvmSizingCalculator;
import phase08.d03_linux_jvm_runtime.Ex01_ProcessSignalsAndJvmMemory.JvmSizingPlan;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ProcessSignalsAndJvmMemoryTest {

    @Test
    @DisplayName("Q1 dự đoán: exit code SIGTERM = 143 và SIGKILL = 137")
    void q01_linuxSignalExitCodesPrediction() {
        assertPrediction(
                "Q1_SIGTERM_EXIT_CODE",
                143,
                Ex01_ProcessSignalsAndJvmMemory.Q1_SIGTERM_EXIT_CODE,
                "128 + 15 = 143.");
        assertPrediction(
                "Q1_SIGKILL_EXIT_CODE",
                137,
                Ex01_ProcessSignalsAndJvmMemory.Q1_SIGKILL_EXIT_CODE,
                "128 + 9 = 137.");
    }

    @Test
    @DisplayName("Q2 dự đoán: -Xmx bằng cgroup limit không an toàn khỏi OOMKilled")
    void q02_equalXmxAndCgroupPrediction() {
        assertPrediction(
                "Q2_EQUAL_XMX_AND_CGROUP_SAFE",
                false,
                Ex01_ProcessSignalsAndJvmMemory.Q2_EQUAL_XMX_AND_CGROUP_SAFE,
                "JVM còn tiêu tốn Metaspace, thread stacks, code cache và direct buffers ngoài Heap.");
    }

    @Test
    @DisplayName("Q3: phát hiện nguy cơ chạm ngưỡng ulimit -n")
    void q03_fileDescriptorExhaustionCheck() {
        assertTrue(Ex01_ProcessSignalsAndJvmMemory.risksTooManyOpenFiles(1024, 1024));
        assertFalse(Ex01_ProcessSignalsAndJvmMemory.risksTooManyOpenFiles(65536, 1200));
    }

    @Test
    @DisplayName("Q4: ContainerJvmSizingCalculator tính đúng Heap, non-heap reserve và MaxRAMPercentage")
    void q04_calculatorComputesSafeHeapAndPercentage() {
        JvmSizingPlan plan = ContainerJvmSizingCalculator.recommend(1024L, 100, 128, 64, 96);
        // nonHeap = 100 + 128 + 64 + 96 = 388; heap = 1024 - 388 = 636; 63600/1024 = 62.109375 -> 62.1
        assertEquals(388L, plan.nonHeapReserveMiB());
        assertEquals(636L, plan.recommendedHeapMiB());
        assertEquals(62.1d, plan.maxRamPercentage(), 0.0001d);
    }

    @Test
    @DisplayName("Q4: ContainerJvmSizingCalculator từ chối tham số sai hoặc container quá nhỏ")
    void q04_calculatorRejectsInvalidInputs() {
        JvmSizingPlan valid = ContainerJvmSizingCalculator.recommend(512L, 40, 96, 0, 64);
        assertEquals(312L, valid.recommendedHeapMiB());

        assertThrows(IllegalArgumentException.class,
                () -> ContainerJvmSizingCalculator.recommend(128L, 40, 64, 0, 32));
        assertThrows(IllegalArgumentException.class,
                () -> ContainerJvmSizingCalculator.recommend(256L, 200, 128, 32, 64));
    }

    @Test
    @DisplayName("Q5: chỉ SIGTERM (15) cho phép chạy shutdown hook, SIGKILL (9) thì không")
    void q05_signalHandlingComparisonCheck() {
        assertTrue(Ex01_ProcessSignalsAndJvmMemory.allowsGracefulShutdownHook(15));
        assertFalse(Ex01_ProcessSignalsAndJvmMemory.allowsGracefulShutdownHook(9));
    }
}
