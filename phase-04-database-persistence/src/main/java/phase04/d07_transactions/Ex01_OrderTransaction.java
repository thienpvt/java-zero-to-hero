package phase04.d07_transactions;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import javax.sql.DataSource;

/**
 * ACID và transaction boundary — B7: order, items và stock trong DB local.
 * <p>Nguồn: 04-database-persistence.md, mục 7. Cần trước: JDBC và bảng domain được cung cấp.
 * Bắt đầu: hoàn thành {@code create}, {@code readCommittedStockDuringUncommittedUpdate} và dự đoán Q2;
 * chạy {@code Ex01_OrderTransactionTest} trên PostgreSQL 18.
 * Giá USD dùng {@code BigDecimal}; {@code Line} không nhận giá hoặc tổng tiền từ caller.
 * Hoàn thành: control hợp lệ commit; valid-first/insufficient-second không để lại thay đổi.
 * Không gọi payment API, email hoặc mạng ngoài DB trong bài này.
 * <p>
 * Q1 [CODE] Transaction boundary của tạo order và giảm stock nên bao gồm thao tác nào?
 * Bắt đầu: cài {@code create} cho nhiều {@code Line}; kiểm tra {@code q01} và {@code b07} bằng connection mới sau mỗi lời gọi.
 * Hoàn thành khi order, snapshot items và stock cùng thành công hoặc cùng không thay đổi.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] MVCC giúp readers và writers tương tác ra sao?
 * Bắt đầu: điền {@code Q2_MVCC_READER_BLOCKS_ON_UNCOMMITTED_UPDATE} và {@code Q2_MVCC_READER_SEEN_STOCK} (thay {@code null}),
 * cài {@code readCommittedStockDuringUncommittedUpdate}, chạy {@code q02_mvccReaderDoesNotBlockAndSeesCommittedStock} và viết ANSWER Q2.
 * Hoàn thành khi chứng minh reader không bị chặn bởi row lock và chỉ thấy snapshot đã commit, đồng thời nêu giới hạn khi hai writer tranh một hàng.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Local DB transaction không đảm bảo điều gì với payment API?
 * Bắt đầu: viết ANSWER Q3 bằng một tình huống DB và nhà cung cấp payment có kết quả khác nhau.
 * Hoàn thành khi nêu phạm vi atomicity và cách xử lý tác dụng ngoài DB.
 * <p>
 * Q4 [TỰ TRẢ LỜI] Vì sao transaction dài có thể gây vấn đề cho hệ thống?
 * Bắt đầu: viết ANSWER Q4, xét lock, snapshot và tài nguyên khi request kéo dài.
 * Hoàn thành khi nêu chi phí và đề xuất ranh giới ngắn cho flow này.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Khi DB commit thành công nhưng email gửi lỗi, hệ thống cần xem đây là loại failure nào?
 * Bắt đầu: viết ANSWER Q5, phân biệt kết quả đặt hàng với kết quả thông báo.
 * Hoàn thành khi mô tả trạng thái đã commit và cơ chế phục hồi gửi email.
 */
public class Ex01_OrderTransaction {
    public record Line(long productId, int quantity) {}
    public static final class InsufficientStockException extends RuntimeException {
        InsufficientStockException(long productId) { super("Không đủ stock cho product " + productId); }
    }

    // Q2 — Writer (autoCommit=false) UPDATE stock của product 1 (ban đầu=4) thành 99 nhưng chưa commit;
    // reader độc lập (READ COMMITTED) SELECT stock của product 1: có bị chặn bởi row lock không, và đọc thấy giá trị nào?
    static final Boolean Q2_MVCC_READER_BLOCKS_ON_UNCOMMITTED_UPDATE = false; // SOLUTION-VALUE
    static final Integer Q2_MVCC_READER_SEEN_STOCK = 4; // SOLUTION-VALUE

    /**
     * Tạo đơn hàng mới, trừ tồn kho có điều kiện và ghi snapshot giá trong một local transaction.
     * <ul>
     *   <li>Validate đầu vào trước khi mở connection: ném {@link IllegalArgumentException} nếu {@code ds == null},
     *       {@code orderId <= 0}, {@code customerId <= 0}, {@code items == null || items.isEmpty()},
     *       phần tử {@code Line} null, {@code productId <= 0}, {@code quantity} ngoài {@code 1..1000}, hoặc trùng {@code productId} trong {@code items}.</li>
     *   <li>Đặt {@code status = 'NEW'}, đọc {@code unit_price} từ {@code products.price} trên server qua {@code UPDATE ... WHERE id=? AND stock>=? RETURNING price}.</li>
     *   <li>Nếu product thiếu hoặc {@code stock < quantity}, rollback mọi ghi trước đó trong cùng transaction và ném {@link InsufficientStockException}.</li>
     *   <li>Nếu DB trả lỗi constraint (ví dụ {@code 23503} thiếu customer, {@code 23505} trùng {@code orderId}), rollback (gắn lỗi rollback qua {@code addSuppressed} nếu có) và ném nguyên {@link SQLException}.</li>
     * </ul>
     */
    static void create(DataSource ds, long orderId, long customerId, List<Line> items) throws SQLException {
        // SOLUTION-BEGIN throw B7
        if (ds == null || orderId <= 0 || customerId <= 0 || items == null || items.isEmpty()) {
            throw new IllegalArgumentException("DataSource, orderId/customerId dương và items không rỗng bắt buộc");
        }
        var productIds = new HashSet<Long>();
        for (var line : items) {
            if (line == null || line.productId() <= 0 || line.quantity() < 1 || line.quantity() > 1000
                    || !productIds.add(line.productId())) {
                throw new IllegalArgumentException("Line không hợp lệ hoặc product trùng");
            }
        }
        try (var connection = ds.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (var order = connection.prepareStatement(
                        "INSERT INTO orders(id,customer_id,status,created_at) VALUES (?,?,'NEW',CURRENT_TIMESTAMP)")) {
                    order.setLong(1, orderId);
                    order.setLong(2, customerId);
                    order.executeUpdate();
                }
                try (var reserve = connection.prepareStatement(
                        "UPDATE products SET stock=stock-? WHERE id=? AND stock>=? RETURNING price");
                     var item = connection.prepareStatement(
                        "INSERT INTO order_items(order_id,product_id,quantity,unit_price) VALUES (?,?,?,?)")) {
                    for (var line : items) {
                        reserve.setInt(1, line.quantity());
                        reserve.setLong(2, line.productId());
                        reserve.setInt(3, line.quantity());
                        BigDecimal price;
                        try (var result = reserve.executeQuery()) {
                            if (!result.next()) throw new InsufficientStockException(line.productId());
                            price = result.getBigDecimal("price");
                        }
                        item.setLong(1, orderId);
                        item.setLong(2, line.productId());
                        item.setInt(3, line.quantity());
                        item.setBigDecimal(4, price);
                        item.executeUpdate();
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                try { connection.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
        }
        // SOLUTION-END
    }

    /**
     * Minh họa tương tác MVCC reader/writer ở mức {@code READ COMMITTED}:
     * <ol>
     *   <li>Mở {@code writerConn} ({@code autoCommit = false}) và chạy {@code UPDATE products SET stock = ? WHERE id = ?} nhưng CHƯA commit.</li>
     *   <li>Mở {@code readerConn} độc lập, chạy {@code SELECT stock FROM products WHERE id = ?} và ghi nhận giá trị đọc được (không bị row lock của writer chặn).</li>
     *   <li>Rollback {@code writerConn} trong mọi tình huống rồi trả về giá trị {@code stock} mà {@code readerConn} đã đọc.</li>
     * </ol>
     * Ném {@link IllegalArgumentException} nếu {@code ds == null || productId <= 0 || uncommittedNewStock < 0}.
     */
    static int readCommittedStockDuringUncommittedUpdate(DataSource ds, long productId, int uncommittedNewStock)
            throws SQLException {
        // SOLUTION-BEGIN throw Q2
        if (ds == null || productId <= 0 || uncommittedNewStock < 0) {
            throw new IllegalArgumentException("DataSource, productId dương và uncommittedNewStock >= 0 bắt buộc");
        }
        try (var writerConn = ds.getConnection()) {
            writerConn.setAutoCommit(false);
            try {
                try (var update = writerConn.prepareStatement("UPDATE products SET stock = ? WHERE id = ?")) {
                    update.setQueryTimeout(5);
                    update.setInt(1, uncommittedNewStock);
                    update.setLong(2, productId);
                    if (update.executeUpdate() != 1) {
                        throw new SQLException("Không tìm thấy product id=" + productId, "02000");
                    }
                }
                try (var readerConn = ds.getConnection();
                     var select = readerConn.prepareStatement("SELECT stock FROM products WHERE id = ?")) {
                    select.setQueryTimeout(5);
                    select.setLong(1, productId);
                    try (var rs = select.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Không tìm thấy product id=" + productId, "02000");
                        }
                        return rs.getInt(1);
                    }
                }
            } finally {
                writerConn.rollback();
            }
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Một transaction chứa insert order, mọi item với đơn giá lấy từ products, và mọi giảm stock có điều kiện.
 * Chỉ commit sau tất cả thao tác; lỗi bất kỳ rollback toàn transaction. Không bao gồm tác dụng mạng bên ngoài.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * PostgreSQL MVCC cho reader đọc phiên bản hàng đã commit phù hợp snapshot, không bị chặn bởi row lock của writer chưa commit.
 * Writer cùng sửa một hàng vẫn phải chờ row lock; snapshot không thay thế invariant hoặc conditional update.
 * Snapshot và anomaly còn phụ thuộc isolation level.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Rollback local DB không hoàn tác payment đã thành công; commit DB cũng không đảm bảo payment thành công.
 * Không có atomic commit chung với API bên ngoài. Dùng idempotency, trạng thái nghiệp vụ và compensation;
 * outbox có thể lưu ý định gửi cùng transaction, không biến API thành một phần của rollback DB.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Transaction dài giữ lock và connection lâu, tăng contention/deadlock; snapshot cũ cản thu hồi phiên bản MVCC.
 * Giữ phần kiểm tra/ghi DB ngắn; không chờ email, payment hay người dùng khi đang giữ transaction.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Đây là lỗi notification sau commit, không phải thất bại atomic của order đã lưu.
 * Giữ order đã commit; retry email có idempotency, ghi trạng thái gửi hoặc outbox, không rollback tưởng tượng.
 * SOLUTION-END
 */
