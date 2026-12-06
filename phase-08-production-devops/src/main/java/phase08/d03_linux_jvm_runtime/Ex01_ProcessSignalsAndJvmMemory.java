package phase08.d03_linux_jvm_runtime;

/**
 * Linux process, tín hiệu dừng ({@code SIGTERM}/{@code SIGKILL}), FD và ngân sách bộ nhớ JVM trong container.
 * <p>
 * Nguồn: 08-production-devops.md, mục 3 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code ContainerJvmSizingCalculator.recommend(...)}
 * và viết câu trả lời vào các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Khi container nhận {@code SIGTERM} (15) hoặc bị {@code SIGKILL} (9 / OOMKiller) kết thúc, mã exit code tương ứng là bao nhiêu?
 *   Bắt đầu   : điền {@code Q1_SIGTERM_EXIT_CODE} và {@code Q1_SIGKILL_EXIT_CODE} theo quy ước Linux {@code 128 + signal}.
 *   Kiểm chứng: chạy {@code q01_linuxSignalExitCodesPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Đặt {@code -Xmx512m} cho container có {@code memory.max = 512 MiB} có an toàn khỏi OOMKilled ({@code 137}) không?
 *   Bắt đầu   : điền {@code Q2_EQUAL_XMX_AND_CGROUP_SAFE} ({@code Boolean}) và giải thích các vùng nhớ ngoài Heap trong {@code ANSWER Q2}.
 *   Kiểm chứng: chạy {@code q02_equalXmxAndCgroupPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Giới hạn {@code ulimit -n} thấp hoặc rò rỉ kết nối {@code CLOSE_WAIT} gây ra lỗi gì cho dịch vụ backend?
 *   Kiểm chứng: chạy {@code q03_fileDescriptorExhaustionCheck} và hoàn thiện {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Làm sao tính ngân sách Heap an toàn và {@code -XX:MaxRAMPercentage} dựa trên {@code containerLimitMiB}?
 *   Bắt đầu   : cài đặt {@code ContainerJvmSizingCalculator.recommend(long containerLimitMiB, int expectedThreads, int metaspaceMiB, int directMemoryMiB, int osAndJvmOverheadMiB)}.
 *   Hợp đồng API:
 *   <ul>
 *     <li>Validate đầu vào: {@code containerLimitMiB >= 256}, {@code expectedThreads > 0}, {@code metaspaceMiB > 0},
 *         {@code directMemoryMiB >= 0}, {@code osAndJvmOverheadMiB > 0}; vi phạm ném {@link IllegalArgumentException}.</li>
 *     <li>Mỗi thread ước tính 1 MiB stack ({@code threadStackMiB = expectedThreads * 1L}).</li>
 *     <li>{@code nonHeapReserveMiB = threadStackMiB + metaspaceMiB + directMemoryMiB + osAndJvmOverheadMiB}.</li>
 *     <li>Nếu {@code nonHeapReserveMiB >= containerLimitMiB}, ném {@link IllegalArgumentException}.</li>
 *     <li>{@code recommendedHeapMiB = containerLimitMiB - nonHeapReserveMiB}.</li>
 *     <li>{@code maxRamPercentage = Math.floor((recommendedHeapMiB * 100.0 / containerLimitMiB) * 10.0) / 10.0}
 *         (làm tròn xuống 1 chữ số thập phân để tổng ngân sách không vượt cgroup limit).</li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] {@code SIGTERM} khác {@code SIGKILL} thế nào đối với connection pool, in-flight request và file dữ liệu đang ghi?
 *   Kiểm chứng: chạy {@code q05_signalHandlingComparisonCheck} và viết {@code ANSWER Q5}.
 */
public final class Ex01_ProcessSignalsAndJvmMemory {

    private Ex01_ProcessSignalsAndJvmMemory() {
    }

    // Q1 — Exit code theo quy ước 128 + signal của SIGTERM (15) và SIGKILL (9)
    static final Integer Q1_SIGTERM_EXIT_CODE = null;
    static final Integer Q1_SIGKILL_EXIT_CODE = null;

    // Q2 — Đặt -Xmx512m trong container giới hạn 512 MiB có an toàn khỏi OOMKilled (137) không?
    static final Boolean Q2_EQUAL_XMX_AND_CGROUP_SAFE = null;

    /** Kế hoạch phân bổ bộ nhớ JVM trong container. */
    public record JvmSizingPlan(long recommendedHeapMiB, long nonHeapReserveMiB, double maxRamPercentage) {
    }

    /** Bộ tính ngân sách RAM an toàn cho JVM chạy trong container có giới hạn cgroup. */
    public static final class ContainerJvmSizingCalculator {

        private ContainerJvmSizingCalculator() {
        }

        public static JvmSizingPlan recommend(
                long containerLimitMiB,
                int expectedThreads,
                int metaspaceMiB,
                int directMemoryMiB,
                int osAndJvmOverheadMiB) {
            throw new UnsupportedOperationException("TODO Q4");
        }
    }

    /** Hàm hỗ trợ cho test Q3: kiểm tra rủi ro cạn file descriptor. */
    static boolean risksTooManyOpenFiles(int ulimitNofile, int peakOpenSocketsAndFiles) {
        throw new UnsupportedOperationException("TODO Q3");
    }

    /** Hàm hỗ trợ cho test Q5: SIGTERM cho phép shutdown hook, SIGKILL thì không. */
    static boolean allowsGracefulShutdownHook(int signalNumber) {
        throw new UnsupportedOperationException("TODO Q5");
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

/* ANSWER Q5:
 *
 */
