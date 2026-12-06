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
    static final Integer Q1_SIGTERM_EXIT_CODE = 143; // SOLUTION-VALUE
    static final Integer Q1_SIGKILL_EXIT_CODE = 137; // SOLUTION-VALUE

    // Q2 — Đặt -Xmx512m trong container giới hạn 512 MiB có an toàn khỏi OOMKilled (137) không?
    static final Boolean Q2_EQUAL_XMX_AND_CGROUP_SAFE = false; // SOLUTION-VALUE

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
            // SOLUTION-BEGIN throw Q4
            if (containerLimitMiB < 256
                    || expectedThreads <= 0
                    || metaspaceMiB <= 0
                    || directMemoryMiB < 0
                    || osAndJvmOverheadMiB <= 0) {
                throw new IllegalArgumentException("Tham số kích thước container/JVM không hợp lệ.");
            }
            long threadStackMiB = expectedThreads;
            long nonHeapReserveMiB = threadStackMiB + metaspaceMiB + directMemoryMiB + osAndJvmOverheadMiB;
            if (nonHeapReserveMiB >= containerLimitMiB) {
                throw new IllegalArgumentException("Non-heap reserve vượt quá giới hạn container.");
            }
            long recommendedHeapMiB = containerLimitMiB - nonHeapReserveMiB;
            double maxRamPercentage = Math.floor((recommendedHeapMiB * 100.0 / containerLimitMiB) * 10.0) / 10.0;
            return new JvmSizingPlan(recommendedHeapMiB, nonHeapReserveMiB, maxRamPercentage);
            // SOLUTION-END
        }
    }

    /** Hàm hỗ trợ cho test Q3: kiểm tra rủi ro cạn file descriptor. */
    static boolean risksTooManyOpenFiles(int ulimitNofile, int peakOpenSocketsAndFiles) {
        // SOLUTION-BEGIN throw Q3
        return peakOpenSocketsAndFiles >= ulimitNofile;
        // SOLUTION-END
    }

    /** Hàm hỗ trợ cho test Q5: SIGTERM cho phép shutdown hook, SIGKILL thì không. */
    static boolean allowsGracefulShutdownHook(int signalNumber) {
        // SOLUTION-BEGIN throw Q5
        return signalNumber == 15;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Linux trả mã thoát 128 + signal khi tiến trình chết bởi signal chưa được xử lý:
 * SIGTERM (15) -> 128 + 15 = 143; SIGKILL (9, bao gồm kernel OOMKiller) -> 128 + 9 = 137.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Không an toàn. Ngoài Heap (-Xmx), JVM còn dùng Metaspace, Thread Stacks (số thread * -Xss),
 * Code Cache, Direct Buffers và native memory của GC/JNI. Khi tổng RSS vượt 512 MiB,
 * cgroup OOMKiller sẽ giết JVM bằng SIGKILL (exit 137).
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Mỗi socket TCP, file mở, JAR và pipe đều chiếm một file descriptor (FD). Khi đạt ngưỡng ulimit -n
 * hoặc rò rỉ socket CLOSE_WAIT do không đóng HTTP/DB stream, kernel từ chối mở kết nối mới với lỗi
 * "Too many open files" (EMFILE) dù CPU và RAM vẫn còn dư.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * SIGTERM (15) cho phép JVM chạy shutdown hook, ngừng nhận traffic mới, đợi request đang chạy
 * và đóng connection pool / flush file buffer sạch sẽ. SIGKILL (9) chấm dứt tiến trình ngay lập tức
 * ở mức kernel, bỏ qua mọi cleanup và có thể làm đứt kết nối giữa chừng hoặc hỏng file ghi dở.
 * SOLUTION-END
 */
