package phase09.d14_capacity_estimation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Ước lượng tải và dung lượng.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 14 (Ước lượng tải và dung lượng), câu 1–5.
 * Cần làm trước: đổi đơn vị ngày/giây và bytes/record nhất quán.
 * Cách làm: trả lời Q1–Q5, điền dự đoán {@code Q1_PEAK_TOTAL_RPS_1M_ORDERS} và
 * {@code Q2_ANNUAL_PHYSICAL_BYTES_1M_ORDERS}, đối chiếu công thức B1 với test.
 * <p>
 * Lưu ý: đây là mô hình ước lượng bài tập (deterministic calculator), không phải benchmark
 * hay số đo production.
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao peak RPS quan trọng hơn trung bình trong sizing?
 *   Bắt đầu: tính peak total RPS cho bài toán 1,000,000 orders/day (10 reads + 1 write = 11 requests/order,
 *            peak factor 10 trên tổng average RPS đã làm tròn 6 chữ số) và điền
 *            {@code Q1_PEAK_TOTAL_RPS_1M_ORDERS} (thay {@code null}).
 *   Tra cứu: năng lực tức thời của app, DB và downstream.
 *   Hoàn thành khi: test Q1 xanh và ANSWER Q1 giải thích trung bình có thể che burst và hậu quả lên dependency.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Cần đưa yếu tố nào vào ước lượng storage theo thời gian?
 *   Bắt đầu: tính physical storage 365 ngày cho 1,000,000 orders/day × 2,048 bytes × overhead 2 × replica 3,
 *            rồi điền {@code Q2_ANNUAL_PHYSICAL_BYTES_1M_ORDERS} (thay {@code null}).
 *   Tra cứu: retention, overhead, replica và đơn vị.
 *   Hoàn thành khi: test Q2 xanh và ANSWER Q2 nêu các hệ số và phân biệt logical với physical bytes.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Làm sao phân biệt giả định với số đo?
 *   Bắt đầu: ghi nguồn và phương pháp của mỗi con số.
 *   Tra cứu: workload model so với telemetry có thời gian/môi trường.
 *   Hoàn thành khi: ANSWER Q3 gắn nhãn estimated/measured và chỉ ra sai số.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Read/write ratio ảnh hưởng lựa chọn nào?
 *   Bắt đầu: tách số read và write request.
 *   Tra cứu: query/index, cache và write amplification.
 *   Hoàn thành khi: ANSWER Q4 liên hệ tỷ lệ với bottleneck giả định, không chọn công nghệ chỉ từ tỷ lệ.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Ước lượng nào nên xác minh bằng load test hoặc production metrics?
 *   Bắt đầu: liệt kê giả định quyết định capacity.
 *   Tra cứu: peak, fan-out, payload và contention.
 *   Hoàn thành khi: ANSWER Q5 chọn giả định rủi ro cao và bằng chứng phù hợp để kiểm tra.
 * <p>
 * B1 [CODE]: cài các helper {@link #averageRps(long)}, {@link #storageBytes(long, long, int)},
 *   {@link #physicalBytes(BigDecimal, int, int)} và {@link #estimateOrderSystem(WorkloadAssumptions)}:
 *   <ul>
 *     <li>{@code averageRps}: {@code requestsPerDay / 86_400}, scale 6 {@code RoundingMode.HALF_UP}; từ chối {@code <= 0}.</li>
 *     <li>{@code storageBytes}: {@code orders * bytesPerOrder * days} dùng {@code Math.multiplyExact}; từ chối {@code <= 0}.</li>
 *     <li>{@code physicalBytes}: {@code logical * overhead * replicas} dùng {@code BigDecimal}; từ chối {@code null} hoặc {@code <= 0}.</li>
 *     <li>{@code estimateOrderSystem}: tách {@code writeAvgRps}, {@code readAvgRps} (0 nếu 0 request loại đó, hoặc scale 6),
 *         {@code totalAvgRps = averageRps(dailyTotal)}, {@code peakTotalRps = totalAvgRps * peakFactor},
 *         {@code annualLogicalBytes}, {@code annualPhysicalBytes}.</li>
 *   </ul>
 */
class Ex01_CapacityEstimation {
    private static final BigDecimal SECONDS_PER_DAY = BigDecimal.valueOf(86_400);

    static final BigDecimal Q1_PEAK_TOTAL_RPS_1M_ORDERS = null;
    static final BigDecimal Q2_ANNUAL_PHYSICAL_BYTES_1M_ORDERS = null;

    record WorkloadAssumptions(
            long ordersPerDay,
            int readsPerOrder,
            int writesPerOrder,
            int peakFactor,
            long logicalBytesPerOrder,
            int retentionDays,
            int overheadMultiplier,
            int replicaCount) {
        WorkloadAssumptions {
            throw new UnsupportedOperationException("TODO B1");
        }
    }

    record CapacityEstimate(
            BigDecimal writeAvgRps,
            BigDecimal readAvgRps,
            BigDecimal totalAvgRps,
            BigDecimal peakTotalRps,
            long annualLogicalBytes,
            BigDecimal annualPhysicalBytes) {
    }

    static BigDecimal averageRps(long requestsPerDay) {
        throw new UnsupportedOperationException("TODO B1");
    }

    static BigDecimal storageBytes(long orders, long bytesPerOrder, int days) {
        throw new UnsupportedOperationException("TODO B1");
    }

    static BigDecimal physicalBytes(BigDecimal logical, int overhead, int replicas) {
        throw new UnsupportedOperationException("TODO B1");
    }

    static CapacityEstimate estimateOrderSystem(WorkloadAssumptions spec) {
        throw new UnsupportedOperationException("TODO B1");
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

/* ANSWER Q4:
 *
 */

/* ANSWER Q5:
 *
 */
