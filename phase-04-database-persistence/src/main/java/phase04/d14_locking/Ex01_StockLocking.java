package phase04.d14_locking;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;

/**
 * Bảo vệ invariant tồn kho bằng locking — B14: conditional update, optimistic version và pessimistic row lock.
 *
 * <p>Nguồn: 04-database-persistence.md, mục 14. Cần trước: JDBC transaction, affected-row count.
 * Bắt đầu: hoàn thành các dự đoán {@code Q1}, {@code Q3}, {@code Q4} và cài đặt bốn phương thức
 * {@code reserve}, {@code reserveConditional}, {@code reserveOptimistic}, {@code reservePessimistic};
 * chạy {@code Ex01_StockLockingTest} với PostgreSQL 18.
 * Debug: đọc stock đã commit bằng connection thứ ba; không dùng Java lock cho correctness.
 * Tài liệu: https://www.postgresql.org/docs/18/explicit-locking.html
 * Hoàn thành: {@code acceptedQuantity + finalStock == initialStock}; thiếu stock hoặc thiếu product trả {@code false}.
 *
 * <p>Hợp đồng API:
 * <ul>
 *   <li>Validation chung: {@code ds != null}, {@code c != null}, {@code productId >= 1},
 *       {@code quantity} trong {@code 1..1000}, {@code expectedVersion >= 0} — vi phạm ném
 *       {@link IllegalArgumentException} trước khi thực thi SQL.</li>
 *   <li>{@code reserve(Connection c, long productId, int quantity)}: caller sở hữu transaction
 *       (commit/rollback); thực thi {@code UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?}
 *       và trả {@code true} khi {@code executeUpdate() == 1}, trả {@code false} nếu thiếu product hoặc không đủ stock.</li>
 *   <li>{@code reserveConditional(DataSource ds, long productId, int quantity)}: tự mở connection,
 *       tắt auto-commit ({@code c.setAutoCommit(false)}), thực thi conditional update như trên,
 *       commit khi thành công và rollback nguyên tử (giữ lỗi gốc, gắn lỗi rollback bằng
 *       {@code addSuppressed}) khi có lỗi.</li>
 *   <li>{@code reserveOptimistic(Connection c, long productId, int quantity, int expectedVersion)}:
 *       caller sở hữu transaction; thực thi
 *       {@code UPDATE products SET stock = stock - ?, version = version + 1 WHERE id = ? AND version = ? AND stock >= ?}
 *       và trả {@code updated == 1} (cột {@code products.version} chỉ thêm ở fixture cục bộ).</li>
 *   <li>{@code reservePessimistic(Connection c, long productId, int quantity)}: bắt buộc caller đã mở
 *       transaction tường minh ({@code c.getAutoCommit() == true} phải ném {@link IllegalArgumentException});
 *       thực thi {@code SELECT stock FROM products WHERE id = ? FOR UPDATE}, trả {@code false} nếu
 *       thiếu product hoặc {@code stock < quantity}, ngược lại thực thi
 *       {@code UPDATE products SET stock = stock - ? WHERE id = ?}.</li>
 * </ul>
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao read-then-write không điều kiện có race condition?
 *   Bắt đầu: giả sử {@code stock = 5}, hai connection {@code READ COMMITTED} đồng thời chạy
 *   {@code SELECT stock} (cùng đọc {@code 5 >= 4}) rồi dừng tại {@code CyclicBarrier} trước khi chạy
 *   {@code UPDATE products SET stock = ?} (ghi {@code 5 - 4 = 1}).
 *   Điền {@code Q1_UNCONDITIONAL_READ_THEN_WRITE_SUCCESSES} (số người mua được báo thành công)
 *   và {@code Q1_UNCONDITIONAL_FINAL_STOCK} (stock còn lại trong DB).
 *   Kiểm chứng: chạy {@code q01_naiveReadThenWriteOversellsAndPredicts} và viết {@code ANSWER Q1}.
 *   Hoàn thành khi giải thích lost update và oversell dù mỗi câu lệnh {@code UPDATE} riêng đều nguyên tử.
 * <p>
 * Q2 [CODE] Số dòng update có ý nghĩa gì với conditional stock update?
 *   Bắt đầu: cài {@code reserve(Connection, long, int)} và {@code reserveConditional(DataSource, long, int)},
 *   chạy {@code q02_affectedRowsAndValidation} trên product đủ, thiếu và không tồn tại.
 *   Hoàn thành khi boolean trả về phản ánh đúng affected count, không coi zero rows là thành công.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Optimistic và pessimistic locking đánh đổi điều gì?
 *   Bắt đầu: khi 2 connection tranh nhau trên {@code stock = 10}, {@code version = 0}, mỗi bên mua {@code 3}:
 *   - Với optimistic locking ({@code expectedVersion = 0}, không retry): điền {@code Q3_OPTIMISTIC_NO_RETRY_SUCCESSES}.
 *   - Với pessimistic {@code SELECT ... FOR UPDATE} (bên thứ hai đợi bên thứ nhất commit):
 *     điền {@code Q3_PESSIMISTIC_SUCCESSES}.
 *   Cài đặt {@code reserveOptimistic} và {@code reservePessimistic}; chạy {@code q03_optimisticVsPessimisticContentionPrediction}.
 *   Hoàn thành khi test xanh và {@code ANSWER Q3} nêu rõ conflict/retry so với chờ lock và giữ transaction ngắn.
 * <p>
 * Q4 [DỰ ĐOÁN] Vì sao Java lock không đủ cho nhiều instance ứng dụng?
 *   Bắt đầu: chọn giá trị đúng cho {@code Q4_MULTI_INSTANCE_LOCK_SCOPE} và chạy {@code q04_multiInstanceLockScopePrediction}.
 *   Hoàn thành khi đặt invariant tại database, không giả định mọi writer nằm chung một JVM.
 * <p>
 * Q5 [CODE] Làm sao đảm bảo invariant `stock >= 0` cả khi có nhiều writer?
 *   Bắt đầu: hoàn thành {@code reservePessimistic}, chạy {@code q05_b14_conditionalConservation} và các bài {@code b14_*}
 *   với barrier trước contested UPDATE/lock.
 *   Hoàn thành khi kiểm tra conservation, không vượt tồn kho ban đầu và có DB {@code CHECK (stock >= 0)}.
 */
public class Ex01_StockLocking {

    /** Phạm vi phối hợp của Java lock so với database lock khi có nhiều instance ứng dụng. */
    public enum MultiInstanceScope {
        JVM_LOCK_PROTECTS_ALL_SERVERS,
        JVM_LOCK_IS_SINGLE_PROCESS_ONLY_DB_ENFORCES_INVARIANT
    }

    // Q1 — stock=5, 2 connection READ COMMITTED cùng đọc 5 >= 4 qua barrier rồi UPDATE stock = 1: số giao dịch báo thành công.
    static final Integer Q1_UNCONDITIONAL_READ_THEN_WRITE_SUCCESSES = 2; // SOLUTION-VALUE
    // Q1 — stock còn lại trong DB sau 2 lần ghi đè (lost update) bán tổng cộng 4 + 4 = 8 từ kho 5.
    static final Integer Q1_UNCONDITIONAL_FINAL_STOCK = 1; // SOLUTION-VALUE
    // Q3 — stock=10, version=0, 2 connection cùng mua 3 bằng optimistic locking không retry: số bên thành công.
    static final Integer Q3_OPTIMISTIC_NO_RETRY_SUCCESSES = 1; // SOLUTION-VALUE
    // Q3 — stock=10, 2 connection cùng mua 3 bằng pessimistic FOR UPDATE: số bên thành công.
    static final Integer Q3_PESSIMISTIC_SUCCESSES = 2; // SOLUTION-VALUE
    // Q4 — Vai trò của Java lock (synchronized/ReentrantLock) khi có nhiều JVM/instance.
    static final MultiInstanceScope Q4_MULTI_INSTANCE_LOCK_SCOPE = MultiInstanceScope.JVM_LOCK_IS_SINGLE_PROCESS_ONLY_DB_ENFORCES_INVARIANT; // SOLUTION-VALUE

    /**
     * Giảm tồn kho có điều kiện trên {@link Connection} do caller quản lý transaction.
     *
     * @param c         connection đang mở (không null)
     * @param productId mã sản phẩm (>= 1)
     * @param quantity  số lượng cần giữ (1..1000)
     * @return {@code true} nếu cập nhật được đúng 1 dòng ({@code stock >= quantity})
     * @throws IllegalArgumentException nếu tham số không hợp lệ
     * @throws SQLException             nếu lỗi truy cập DB
     */
    static boolean reserve(Connection c, long productId, int quantity) throws SQLException {
        // SOLUTION-BEGIN throw Q2
        if (c == null || productId < 1 || quantity < 1 || quantity > 1000) {
            throw new IllegalArgumentException("Connection bắt buộc; productId >= 1 và quantity 1–1000");
        }
        try (var s = c.prepareStatement("UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
            s.setQueryTimeout(10);
            s.setInt(1, quantity);
            s.setLong(2, productId);
            s.setInt(3, quantity);
            return s.executeUpdate() == 1;
        }
        // SOLUTION-END
    }

    /**
     * Giảm tồn kho có điều kiện trong một transaction ngắn tự quản lý trên {@link DataSource}.
     *
     * @param ds        nguồn kết nối DB (không null)
     * @param productId mã sản phẩm (>= 1)
     * @param quantity  số lượng cần giữ (1..1000)
     * @return {@code true} nếu cập nhật được đúng 1 dòng ({@code stock >= quantity})
     * @throws IllegalArgumentException nếu tham số không hợp lệ
     * @throws SQLException             nếu lỗi truy cập DB
     */
    static boolean reserveConditional(DataSource ds, long productId, int quantity) throws SQLException {
        // SOLUTION-BEGIN throw Q2
        if (ds == null || productId < 1 || quantity < 1 || quantity > 1000) {
            throw new IllegalArgumentException("DataSource bắt buộc; productId >= 1 và quantity 1–1000");
        }
        try (var c = ds.getConnection()) {
            c.setAutoCommit(false);
            try (var s = c.prepareStatement("UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
                s.setQueryTimeout(10);
                s.setInt(1, quantity);
                s.setLong(2, productId);
                s.setInt(3, quantity);
                boolean updated = s.executeUpdate() == 1;
                c.commit();
                return updated;
            } catch (SQLException | RuntimeException | Error failure) {
                try {
                    c.rollback();
                } catch (SQLException | RuntimeException | Error rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
        // SOLUTION-END
    }

    /**
     * Giảm tồn kho bằng optimistic locking kiểm tra {@code version} và {@code stock >= quantity}.
     *
     * @param c               connection đang mở (không null)
     * @param productId       mã sản phẩm (>= 1)
     * @param quantity        số lượng cần giữ (1..1000)
     * @param expectedVersion phiên bản kỳ vọng (>= 0)
     * @return {@code true} nếu {@code executeUpdate() == 1}; {@code false} nếu conflict version, thiếu stock hoặc thiếu product
     * @throws IllegalArgumentException nếu tham số không hợp lệ
     * @throws SQLException             nếu lỗi truy cập DB
     */
    static boolean reserveOptimistic(Connection c, long productId, int quantity, int expectedVersion)
            throws SQLException {
        // SOLUTION-BEGIN throw B14
        if (c == null || productId < 1 || quantity < 1 || quantity > 1000 || expectedVersion < 0) {
            throw new IllegalArgumentException("Connection/productId/quantity/expectedVersion không hợp lệ");
        }
        try (var s = c.prepareStatement(
                "UPDATE products SET stock = stock - ?, version = version + 1 WHERE id = ? AND version = ? AND stock >= ?")) {
            s.setQueryTimeout(10);
            s.setInt(1, quantity);
            s.setLong(2, productId);
            s.setInt(3, expectedVersion);
            s.setInt(4, quantity);
            return s.executeUpdate() == 1;
        }
        // SOLUTION-END
    }

    /**
     * Giảm tồn kho bằng pessimistic row lock ({@code SELECT stock FROM products WHERE id = ? FOR UPDATE}).
     *
     * @param c         connection đang mở với {@code getAutoCommit() == false} (không null)
     * @param productId mã sản phẩm (>= 1)
     * @param quantity  số lượng cần giữ (1..1000)
     * @return {@code true} nếu khóa được hàng, đủ stock và trừ thành công
     * @throws IllegalArgumentException nếu tham số sai hoặc caller chưa tắt auto-commit
     * @throws SQLException             nếu lỗi truy cập DB
     */
    static boolean reservePessimistic(Connection c, long productId, int quantity) throws SQLException {
        // SOLUTION-BEGIN throw Q5
        if (c == null || productId < 1 || quantity < 1 || quantity > 1000) {
            throw new IllegalArgumentException("Connection bắt buộc; productId >= 1 và quantity 1–1000");
        }
        if (c.getAutoCommit()) {
            throw new IllegalArgumentException("Caller phải mở transaction (autoCommit = false)");
        }
        try (var read = c.prepareStatement("SELECT stock FROM products WHERE id = ? FOR UPDATE")) {
            read.setQueryTimeout(10);
            read.setLong(1, productId);
            try (var r = read.executeQuery()) {
                if (!r.next() || r.getInt(1) < quantity) {
                    return false;
                }
            }
        }
        try (var write = c.prepareStatement("UPDATE products SET stock = stock - ? WHERE id = ?")) {
            write.setQueryTimeout(10);
            write.setInt(1, quantity);
            write.setLong(2, productId);
            return write.executeUpdate() == 1;
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Hai request đọc cùng stock (5 >= 4) rồi ghi giá trị tính từ stock cũ (5 - 4 = 1) sẽ cùng báo mua thành công.
 * UPDATE không điều kiện không liên kết điều kiện kiểm tra lúc đọc với thao tác giảm stock; lost update che mất
 * 4 đơn vị đã bán và gây oversell (bán 8 từ kho 5). Dùng atomic conditional update hoặc row lock/version trong DB.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Optimistic kiểm tra version khi ghi, không giữ row lock từ lúc đọc; conflict không làm bên thứ hai chờ lock
 * nhưng khiến 1 bên thất bại và caller phải đọc lại/retry toàn quyết định nghiệp vụ. Pessimistic SELECT FOR UPDATE
 * giữ lock tới commit/rollback: bên thứ hai chờ bên thứ nhất commit rồi thấy stock mới (nếu đủ vẫn mua được),
 * đổi lại tăng latency và có nguy cơ deadlock nếu khóa nhiều dòng sai thứ tự.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Java lock (synchronized/ReentrantLock) chỉ phối hợp các thread dùng chung monitor trong một JVM.
 * JVM khác trên server khác hoặc SQL client bên ngoài không tham gia lock đó. Phải đặt invariant
 * tại database (conditional update, row lock, CHECK constraint).
 * SOLUTION-END
 */

/* OBSERVATION B14 / ANSWER Q2,Q5:
 * SOLUTION-BEGIN
 * Conditional update kiểm tra affected count: 1 = đủ stock và đã trừ; 0 = thiếu stock hoặc thiếu product.
 * Optimistic cùng expectedVersion: chỉ 1 writer thành công, writer kia nhận false và phải retry.
 * Pessimistic FOR UPDATE: writer sau chờ writer trước commit rồi đọc stock đã cập nhật.
 * CHECK (stock >= 0) là chốt chặn cuối ở DB; bảo toàn tồn kho: accepted quantity + final stock = initial stock.
 * SOLUTION-END
 */
