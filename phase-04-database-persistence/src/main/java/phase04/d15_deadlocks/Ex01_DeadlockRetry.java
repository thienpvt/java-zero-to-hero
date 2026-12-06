package phase04.d15_deadlocks;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.TreeMap;
import javax.sql.DataSource;

/**
 * Deadlock, lock wait timeout và retry transaction — B15: whole transaction, fresh connection,
 * thứ tự lock nhất quán và giới hạn tối đa 10 attempts trong lab.
 *
 * <p>Nguồn: 04-database-persistence.md, mục 15. Cần trước: JDBC rollback và PostgreSQL row lock.
 * Bắt đầu: hoàn thành dự đoán {@code Q1}, {@code Q3} và hai phương thức
 * {@code retryTransaction}, {@code reserveMultipleCanonicalOrder}; chạy {@code Ex01_DeadlockRetryTest}
 * trên PostgreSQL 18.
 * Debug: log attempt/SQLSTATE, lock product theo id tăng dần; future/query/gate luôn có deadline.
 * Tài liệu: https://www.postgresql.org/docs/18/mvcc-serialization-failure-handling.html
 * Hoàn thành: 40P01/40001 thật, bounded fresh retries, lỗi khác không retry, rollback nguyên tử.
 * {@code SqlWork} chỉ tác dụng DB; không gọi payment/email. Caller không tự commit trong {@code work}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>{@code retryTransaction(DataSource ds, int maxAttempts, SqlWork<T> work)}:
 *     <ul>
 *       <li>Validation: {@code ds == null || work == null || maxAttempts < 1 || maxAttempts > 10}
 *           ném {@link IllegalArgumentException} trước khi lấy connection.</li>
 *       <li>Interrupt: nếu {@code Thread.currentThread().isInterrupted()} trước một attempt, giữ nguyên
 *           cờ interrupt và ném {@link SQLException} với {@code SQLSTATE = "HY008"} mà không gọi {@code work}.</li>
 *       <li>Mỗi attempt mở một {@link Connection} mới từ {@code ds}, gọi {@code setAutoCommit(false)},
 *           chạy {@code work.run(c)} một lần và {@code c.commit()} một lần.</li>
 *       <li>Chỉ retry khi {@code work.run(c)} hoặc {@code c.commit()} ném {@link SQLException} có
 *           {@code SQLSTATE} (duyệt cả chuỗi {@code getNextException()} và {@code getCause()} nếu là
 *           {@code SQLException}) bằng {@code "40001"} (serialization failure) hoặc {@code "40P01"}
 *           (deadlock detected). Không bao giờ retry nếu {@code close()} ném lỗi sau khi {@code commit()}
 *           đã thành công.</li>
 *       <li>Khi attempt thất bại, gọi {@code c.rollback()} (nếu rollback lỗi thì gắn bằng
 *           {@code addSuppressed}); nếu không retry được hoặc đã hết {@code maxAttempts}, ném lại
 *           đúng object ngoại lệ gốc ({@code assertSame}). {@link RuntimeException} và {@link Error}
 *           rollback và ném lại ngay, không retry.</li>
 *     </ul>
 *   </li>
 *   <li>{@code reserveMultipleCanonicalOrder(Connection c, Map<Long, Integer> quantitiesByProductId)}:
 *     <ul>
 *       <li>Validation trước SQL: {@code c != null}, {@code !c.getAutoCommit()},
 *           {@code quantitiesByProductId != null && !quantitiesByProductId.isEmpty()}, mọi entry
 *           đều có {@code productId != null && productId >= 1} và {@code quantity != null && 1 <= quantity <= 1000};
 *           vi phạm ném {@link IllegalArgumentException}.</li>
 *       <li>Sắp xếp tất cả {@code productId} theo thứ tự tăng dần nghiêm ngặt (canonical order)
 *           để hai transaction mua cùng tập sản phẩm khác thứ tự đầu vào không bao giờ tạo vòng chờ lock.</li>
 *       <li>Pha 1: khóa từng sản phẩm theo thứ tự tăng dần bằng
 *           {@code SELECT stock FROM products WHERE id = ? FOR UPDATE}; nếu bất kỳ sản phẩm nào
 *           thiếu hoặc {@code stock < qty} thì trả {@code false} ngay mà không sửa đổi dòng nào.</li>
 *       <li>Pha 2: khi mọi sản phẩm đều đủ hàng, trừ kho theo cùng thứ tự bằng
 *           {@code UPDATE products SET stock = stock - ? WHERE id = ?} và trả {@code true}.</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + CODE] Deadlock khác lock wait timeout như thế nào?
 *   Bắt đầu: điền {@code Q1_DEADLOCK_SQLSTATE} (SQLSTATE PostgreSQL khi phát hiện vòng chờ deadlock)
 *   và {@code Q1_LOCK_WAIT_TIMEOUT_SQLSTATE} (SQLSTATE PostgreSQL khi hết lock wait / {@code NOWAIT}).
 *   Sau đó cài {@code reserveMultipleCanonicalOrder} và chạy {@code q01_deadlockVsLockWaitTimeoutAndCanonicalOrder}.
 *   Hoàn thành khi phân biệt đúng SQLSTATE và hai worker truyền thứ tự ngược nhau không bao giờ deadlock.
 * <p>
 * Q2 [CODE] Vì sao chỉ retry câu lệnh bị lỗi có thể sai?
 *   Bắt đầu: cài {@code retryTransaction}, chạy {@code q02_freshTransactionAndRollback} kiểm tra đọc lại state
 *   và rollback attempt cũ.
 *   Hoàn thành khi mỗi attempt mở connection mới, run work một lần, commit một lần.
 * <p>
 * Q3 [DỰ ĐOÁN] SQLSTATE `40001` báo loại lỗi nào trong PostgreSQL?
 *   Bắt đầu: điền {@code Q3_SERIALIZATION_FAILURE_SQLSTATE}, chạy {@code q03_serializationFailurePrediction}
 *   và thí nghiệm {@code b15_serializationThenRetry}.
 *   Hoàn thành khi phân biệt serialization failure với {@code 40P01} và lỗi mạng commit không rõ.
 * <p>
 * Q4 [CODE] Retry không giới hạn có thể gây vấn đề gì?
 *   Bắt đầu: giới hạn {@code maxAttempts} 1–10, chạy {@code q04_boundedClassifierAndFailures} cho cả
 *   retryable và non-retryable SQLSTATE.
 *   Hoàn thành khi hết budget ném lỗi cuối, Runtime/Error không retry, interrupt giữ flag.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao gọi payment API trong transaction khiến retry nguy hiểm?
 *   Bắt đầu: viết {@code ANSWER Q5} với tình huống payment thành công trước DB rollback.
 *   Hoàn thành khi chỉ rõ rollback DB không hoàn tác external side effect.
 */
public class Ex01_DeadlockRetry {
    @FunctionalInterface
    interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    // Q1a — PostgreSQL SQLSTATE khi phát hiện deadlock (deadlock_detected).
    static final String Q1_DEADLOCK_SQLSTATE = "40P01"; // SOLUTION-VALUE
    // Q1b — PostgreSQL SQLSTATE khi hết lock_timeout hoặc FOR UPDATE NOWAIT (lock_not_available).
    static final String Q1_LOCK_WAIT_TIMEOUT_SQLSTATE = "55P03"; // SOLUTION-VALUE
    // Q3 — PostgreSQL SQLSTATE cho serialization failure (SSI write skew / serialization_failure).
    static final String Q3_SERIALIZATION_FAILURE_SQLSTATE = "40001"; // SOLUTION-VALUE

    /**
     * Thực thi {@code work} trong transaction có giới hạn số lần thử lại khi gặp {@code 40001} hoặc {@code 40P01}.
     *
     * @param ds          nguồn kết nối DB (không null)
     * @param maxAttempts số lần thử tối đa trong khoảng {@code 1..10}
     * @param work        tác vụ DB thuần túy không tự commit và không có side effect ngoài DB (không null)
     * @param <T>         kiểu giá trị trả về
     * @return kết quả của attempt commit thành công
     * @throws IllegalArgumentException nếu tham số không hợp lệ
     * @throws SQLException             nếu interrupt ({@code HY008}), lỗi không retryable hoặc hết budget
     */
    static <T> T retryTransaction(DataSource ds, int maxAttempts, SqlWork<T> work) throws SQLException {
        // SOLUTION-BEGIN throw B15
        if (ds == null || work == null || maxAttempts < 1 || maxAttempts > 10) {
            throw new IllegalArgumentException("DataSource/work bắt buộc; maxAttempts 1–10");
        }
        // ponytail: lab ceiling 10; production contention needs measured backoff and request budget.
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new SQLException("Transaction retry interrupted", "HY008");
            }
            boolean retryable = false;
            try (var c = ds.getConnection()) {
                c.setAutoCommit(false);
                try {
                    T value = work.run(c);
                    c.commit();
                    return value;
                } catch (SQLException | RuntimeException | Error failure) {
                    if (failure instanceof SQLException sql) {
                        retryable = isRetryableSqlState(sql);
                    }
                    try {
                        c.rollback();
                    } catch (SQLException rollback) {
                        failure.addSuppressed(rollback);
                    }
                    throw failure;
                }
            } catch (SQLException failure) {
                String state = failure.getSQLState();
                System.out.println("retry attempt=" + attempt + " SQLSTATE=" + state);
                // Never replay after successful commit when close fails, or on acquisition/setup failure.
                if (Thread.currentThread().isInterrupted() || attempt == maxAttempts || !retryable) {
                    throw failure;
                }
            }
        }
        throw new AssertionError("Unreachable bounded retry");
        // SOLUTION-END
    }

    /**
     * Khóa và trừ tồn kho nhiều sản phẩm theo thứ tự {@code productId} tăng dần để ngăn deadlock.
     *
     * @param c                     connection đã mở transaction tường minh ({@code getAutoCommit() == false})
     * @param quantitiesByProductId map {@code productId -> quantity} không rỗng; {@code productId >= 1}, {@code quantity} 1..1000
     * @return {@code true} nếu mọi sản phẩm tồn tại và đủ stock để trừ toàn bộ; {@code false} nếu thiếu hàng/sản phẩm (không sửa DB)
     * @throws IllegalArgumentException nếu tham số sai hoặc auto-commit đang bật
     * @throws SQLException             nếu lỗi truy cập DB
     */
    static boolean reserveMultipleCanonicalOrder(Connection c, Map<Long, Integer> quantitiesByProductId)
            throws SQLException {
        // SOLUTION-BEGIN throw Q1
        if (c == null || c.getAutoCommit() || quantitiesByProductId == null || quantitiesByProductId.isEmpty()) {
            throw new IllegalArgumentException("Connection (autoCommit=false) và map không rỗng bắt buộc");
        }
        var canonical = new TreeMap<Long, Integer>();
        for (var entry : quantitiesByProductId.entrySet()) {
            Long productId = entry.getKey();
            Integer quantity = entry.getValue();
            if (productId == null || productId < 1 || quantity == null || quantity < 1 || quantity > 1000) {
                throw new IllegalArgumentException("productId >= 1 và quantity 1–1000 bắt buộc");
            }
            canonical.put(productId, quantity);
        }
        try (var lock = c.prepareStatement("SELECT stock FROM products WHERE id = ? FOR UPDATE")) {
            lock.setQueryTimeout(10);
            for (var entry : canonical.entrySet()) {
                lock.setLong(1, entry.getKey());
                try (var rows = lock.executeQuery()) {
                    if (!rows.next() || rows.getInt(1) < entry.getValue()) {
                        return false;
                    }
                }
            }
        }
        try (var deduct = c.prepareStatement("UPDATE products SET stock = stock - ? WHERE id = ?")) {
            deduct.setQueryTimeout(10);
            for (var entry : canonical.entrySet()) {
                deduct.setInt(1, entry.getValue());
                deduct.setLong(2, entry.getKey());
                if (deduct.executeUpdate() != 1) {
                    return false;
                }
            }
        }
        return true;
        // SOLUTION-END
    }

    // SOLUTION-BEGIN
    private static boolean isRetryableSqlState(SQLException root) {
        for (SQLException cur = root; cur != null; cur = cur.getNextException()) {
            String state = cur.getSQLState();
            if ("40001".equals(state) || "40P01".equals(state)) {
                return true;
            }
        }
        for (Throwable cause = root.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                String state = sql.getSQLState();
                if ("40001".equals(state) || "40P01".equals(state)) {
                    return true;
                }
            }
        }
        return false;
    }
    // SOLUTION-END
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Deadlock là vòng phụ thuộc lock: A giữ 1 đợi 2, B giữ 2 đợi 1; PostgreSQL phát hiện và hủy victim
 * với SQLSTATE 40P01. Lock wait timeout / NOWAIT không đòi hỏi vòng phụ thuộc mà chỉ do không lấy được
 * lock trong ngân sách chờ, trả SQLSTATE 55P03 (statement timeout/cancel là 57014). Sắp xếp lock theo
 * thứ tự productId tăng dần loại bỏ vòng chờ nên hai worker truyền thứ tự ngược nhau vẫn không deadlock.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * 40001 là serialization failure, có thể xuất hiện tại statement hoặc lúc commit. PostgreSQL SSI
 * hủy một transaction write skew dù ghi hai hàng riêng. Phải đọc lại và chạy toàn transaction mới;
 * 40P01 cũng retryable. Không retry mọi SQLException hay lỗi mạng commit không rõ kết quả (08xxx).
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Retry có thể thanh toán hai lần vì rollback DB không hoàn tác payment API đã thành công.
 * SqlWork lab chỉ DB. Ngoài lab cần idempotency/boundary/outbox phù hợp; outbox không biến
 * remote API thành một phần của DB rollback, và lỗi commit không rõ phải đối soát.
 * SOLUTION-END
 */

/* OBSERVATION B15 / ANSWER Q2,Q4:
 * SOLUTION-BEGIN
 * Hai TX update hai product theo thứ tự đối nghịch; barrier chỉ sau hai first locks riêng.
 * Một 40P01, victim rollback rồi connection mới chạy lại toàn work. Khi dùng thứ tự 1,2
 * thống nhất và gate trước lock, không có vòng. Serializable hai snapshot SUM=2 rồi ghi
 * hai hàng riêng sinh 40001; fresh retry đọc tổng mới và không phá invariant tổng>=1.
 * Giới hạn attempts ngăn storm/livelock và latency vô hạn; lab ceiling 10, không infinite spin.
 * SOLUTION-END
 */
