package phase09.d18_database_scaling;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * Replication routing và phân tích shard skew.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 18 (Database scaling và lựa chọn consistency).
 * Cần làm trước: hoàn thành {@link Ex01_DatabaseScaling}.
 * Cách làm: điền dự đoán B2 và cài code B2/B3; chạy {@code Ex02_ReplicationAndShardingTest}.
 * <p>
 * Lưu ý: đây là mô hình tất định (deterministic) minh họa LSN read-your-writes và hot-partition skew,
 * không đo replication lag hoặc IOPS trên cụm database thật.
 * <p>
 * B2 [DỰ ĐOÁN + CODE] Read-your-writes routing với replication lag:
 *   Bắt đầu: giả sử primary đang ở {@code LSN = 105}, replica mới apply tới {@code replicaLsn = 102}.
 *            - Đọc order vừa tạo của chính user (yêu cầu {@code requiredLsn = 105}) phải route tới đâu?
 *              Điền {@code B2_OWN_ORDER_READ_TARGET} (thay {@code null}).
 *            - Đọc causal cũ hơn (yêu cầu {@code requiredLsn = 100}) có thể route tới đâu?
 *              Điền {@code B2_CAUSAL_READ_TARGET} (thay {@code null}).
 *   Code: cài {@link #routeRead(long, long)} trả {@link ReadTarget#REPLICA} khi
 *         {@code replicaAppliedLsn >= requiredLsn}, ngược lại {@link ReadTarget#PRIMARY}.
 *         Từ chối LSN âm ({@code IllegalArgumentException}).
 * <p>
 * B3 [CODE] Phát hiện hot-partition skew theo shard key:
 *   Code: cài {@link #shardSkewRatio(List, int)}:
 *         băm mỗi key bằng 32-bit FNV-1a {@code Math.floorMod(hash, shardCount)}, đếm số record mỗi shard,
 *         tính {@code averagePerShard = (double) total / shardCount} và {@code skewRatio = maxShardCount / averagePerShard}.
 *         Validate: {@code partitionKeys} không null/rỗng, không chứa phần tử null/blank; {@code shardCount >= 1}.
 */
class Ex02_ReplicationAndSharding {

    enum ReadTarget {
        PRIMARY,
        REPLICA
    }

    static final ReadTarget B2_OWN_ORDER_READ_TARGET = ReadTarget.PRIMARY; // SOLUTION-VALUE
    static final ReadTarget B2_CAUSAL_READ_TARGET = ReadTarget.REPLICA; // SOLUTION-VALUE

    record SkewReport(int[] shardCounts, int maxShardCount, double averagePerShard, double skewRatio) {
    }

    static ReadTarget routeRead(long requiredLsn, long replicaAppliedLsn) {
        // SOLUTION-BEGIN throw B2
        if (requiredLsn < 0 || replicaAppliedLsn < 0) {
            throw new IllegalArgumentException("LSN values must be >= 0");
        }
        return replicaAppliedLsn >= requiredLsn ? ReadTarget.REPLICA : ReadTarget.PRIMARY;
        // SOLUTION-END
    }

    static SkewReport shardSkewRatio(List<String> partitionKeys, int shardCount) {
        // SOLUTION-BEGIN throw B3
        Objects.requireNonNull(partitionKeys, "partitionKeys");
        if (partitionKeys.isEmpty() || shardCount < 1) {
            throw new IllegalArgumentException("partitionKeys must be non-empty and shardCount >= 1");
        }
        int[] counts = new int[shardCount];
        for (String key : partitionKeys) {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("partitionKey must be non-blank");
            }
            int shard = Math.floorMod(fnv1a32(key), shardCount);
            counts[shard]++;
        }
        int maxCount = 0;
        for (int count : counts) {
            if (count > maxCount) {
                maxCount = count;
            }
        }
        double average = (double) partitionKeys.size() / shardCount;
        return new SkewReport(counts, maxCount, average, maxCount / average);
        // SOLUTION-END
    }

    private static int fnv1a32(String input) {
        int hash = 0x811c9dc5;
        for (byte b : input.getBytes(StandardCharsets.UTF_8)) {
            hash ^= (b & 0xff);
            hash *= 0x01000193;
        }
        return hash;
    }
}
