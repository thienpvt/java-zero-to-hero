package phase04.d02_constraints;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import javax.sql.DataSource;

/**
 * Kiểu dữ liệu và constraint — B2: kiểm chứng invariant ngay tại database.
 * <p>Nguồn: 04-database-persistence.md, mục 2. Cần làm trước: B1, JDBC và kiểu SQL cơ bản.
 * Cách làm: điền hằng số dự đoán Q1, Q2, Q5; cài {@code alterTableConstraintsSql()},
 * {@code insertOrderTimestamp(DataSource, long, long, Instant)} và {@code priceFor(long, DataSource)};
 * chạy {@code Ex01_DataConstraintsTest}.
 * Hoàn thành khi toàn bộ test xanh trên PostgreSQL 18 và điền đầy đủ ANSWER Q1..Q5.
 * <p>
 * Q1 [DỰ ĐOÁN] Vì sao {@code double} không phù hợp để biểu diễn tiền?
 * Bắt đầu: điền {@code Q1_DOUBLE_EXACT_SUM} ({@code 0.1d + 0.2d == 0.3d}) và
 * {@code Q1_BIGDECIMAL_EXACT_SUM} ({@code BigDecimal("0.10").add(BigDecimal("0.20")).compareTo(BigDecimal("0.30")) == 0}),
 * sau đó hoàn thành {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Constraint nào đảm bảo quantity của order item lớn hơn 0?
 * Bắt đầu: điền {@code Q2_CHECK_ALONE_ALLOWS_NULL} (liệu {@code CHECK (quantity > 0)} không có
 * {@code NOT NULL} có cho phép chèn {@code NULL} không) và cài {@code alterTableConstraintsSql()},
 * sau đó hoàn thành {@code ANSWER Q2}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Vì sao invariant quan trọng nên được bảo vệ cả ở DB?
 * Bắt đầu: viết {@code ANSWER Q3}; hoàn thành khi nêu được mọi writer ngoài Java cũng bị ràng buộc.
 * <p>
 * Q4 [CODE] Khi nào dùng {@code TIMESTAMP WITH TIME ZONE} thay cho {@code DATE}?
 * Bắt đầu: cài {@code insertOrderTimestamp(DataSource, long, long, Instant)} lưu {@code Instant}
 * vào cột {@code TIMESTAMPTZ} qua {@code OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC)} rồi đọc lại,
 * sau đó hoàn thành {@code ANSWER Q4}.
 * <p>
 * Q5 [DỰ ĐOÁN] Default có tự áp dụng khi ứng dụng ghi explicit {@code NULL} không?
 * Bắt đầu: điền {@code Q5_EXPLICIT_NULL_DEFAULT_SQLSTATE} (SQLSTATE khi chèn explicit {@code NULL}
 * vào cột {@code TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP}), sau đó hoàn thành {@code ANSWER Q5}.
 */
public class Ex01_DataConstraints {

    // Q1 — kết quả phép so sánh 0.1d + 0.2d == 0.3d trong Java.
    static final Boolean Q1_DOUBLE_EXACT_SUM = false; // SOLUTION-VALUE

    // Q1 — kết quả BigDecimal("0.10").add(BigDecimal("0.20")).compareTo(BigDecimal("0.30")) == 0.
    static final Boolean Q1_BIGDECIMAL_EXACT_SUM = true; // SOLUTION-VALUE

    // Q2 — cột có CHECK (qty > 0) nhưng thiếu NOT NULL có cho phép chèn NULL hay không.
    static final Boolean Q2_CHECK_ALONE_ALLOWS_NULL = true; // SOLUTION-VALUE

    // Q5 — SQLSTATE khi chèn explicit NULL vào cột NOT NULL DEFAULT CURRENT_TIMESTAMP.
    static final String Q5_EXPLICIT_NULL_DEFAULT_SQLSTATE = "23502"; // SOLUTION-VALUE

    /**
     * Trả về danh sách câu lệnh {@code ALTER TABLE} bổ sung ràng buộc {@code NOT NULL} và {@code CHECK}
     * lên hai bảng chưa có constraint sau:
     * <ul>
     *   <li>{@code raw_products(id BIGINT PRIMARY KEY, name TEXT, price NUMERIC(19,2), stock INTEGER)}:
     *       thêm {@code NOT NULL} cho {@code price}, {@code stock}; thêm {@code CHECK (price >= 0)}
     *       và {@code CHECK (stock >= 0)}.</li>
     *   <li>{@code raw_order_items(id BIGINT PRIMARY KEY, order_id BIGINT, product_id BIGINT, quantity INTEGER, unit_price NUMERIC(19,2))}:
     *       thêm {@code NOT NULL} cho {@code quantity}, {@code unit_price}; thêm
     *       {@code CHECK (quantity BETWEEN 1 AND 1000)} và {@code CHECK (unit_price >= 0)}.</li>
     * </ul>
     *
     * @return danh sách câu lệnh {@code ALTER TABLE} bất biến áp dụng được trực tiếp lên PostgreSQL
     */
    static List<String> alterTableConstraintsSql() {
        // SOLUTION-BEGIN throw Q2
        return List.of(
                """
                        ALTER TABLE raw_products
                            ALTER COLUMN price SET NOT NULL,
                            ALTER COLUMN stock SET NOT NULL,
                            ADD CONSTRAINT chk_raw_products_price CHECK (price >= 0),
                            ADD CONSTRAINT chk_raw_products_stock CHECK (stock >= 0)
                        """,
                """
                        ALTER TABLE raw_order_items
                            ALTER COLUMN quantity SET NOT NULL,
                            ALTER COLUMN unit_price SET NOT NULL,
                            ADD CONSTRAINT chk_raw_order_items_quantity CHECK (quantity BETWEEN 1 AND 1000),
                            ADD CONSTRAINT chk_raw_order_items_unit_price CHECK (unit_price >= 0)
                        """);
        // SOLUTION-END
    }

    /**
     * Chèn một đơn hàng trạng thái {@code 'NEW'} vào bảng {@code orders(id, customer_id, status, created_at)}
     * với {@code created_at} được bind dưới dạng {@code OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC)},
     * sau đó đọc lại cột {@code created_at} ({@code TIMESTAMPTZ}) thành {@link Instant}.
     *
     * @param ds nguồn kết nối PostgreSQL
     * @param orderId id đơn hàng (> 0)
     * @param customerId id khách hàng (> 0)
     * @param createdAt thời điểm tạo đơn ở UTC instant (không null)
     * @return {@link Instant} đọc lại từ cột {@code created_at}
     * @throws IllegalArgumentException nếu {@code ds == null}, {@code orderId <= 0},
     *                                  {@code customerId <= 0}, hoặc {@code createdAt == null}
     * @throws IllegalStateException bọc {@link SQLException} nếu thao tác SQL thất bại
     */
    static Instant insertOrderTimestamp(DataSource ds, long orderId, long customerId, Instant createdAt) {
        // SOLUTION-BEGIN throw Q4
        if (ds == null || orderId <= 0 || customerId <= 0 || createdAt == null) {
            throw new IllegalArgumentException("DataSource, createdAt không null và các ID phải > 0");
        }
        String sql = """
                INSERT INTO orders(id, customer_id, status, created_at)
                VALUES (?, ?, 'NEW', ?)
                RETURNING created_at
                """;
        try (var connection = ds.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, customerId);
            statement.setObject(3, OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC));
            try (var result = statement.executeQuery()) {
                result.next();
                return result.getObject("created_at", OffsetDateTime.class).toInstant();
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Không thể chèn đơn hàng với TIMESTAMPTZ", failure);
        }
        // SOLUTION-END
    }

    /**
     * B2: Đọc giá sản phẩm ({@code NUMERIC(19,2)}) từ bảng {@code products} giữ nguyên scale 2.
     *
     * @param productId id sản phẩm cần tra cứu (> 0)
     * @param ds nguồn kết nối PostgreSQL
     * @return giá sản phẩm dạng {@link BigDecimal} giữ nguyên scale từ DB (ví dụ {@code 12.50})
     * @throws IllegalArgumentException nếu {@code ds == null} hoặc {@code productId <= 0}
     * @throws NoSuchElementException nếu không tìm thấy sản phẩm có {@code id = productId}
     * @throws IllegalStateException bọc {@link SQLException} nếu truy vấn thất bại
     */
    static BigDecimal priceFor(long productId, DataSource ds) {
        // SOLUTION-BEGIN throw B2
        if (ds == null || productId <= 0) {
            throw new IllegalArgumentException("DataSource không null và productId phải > 0");
        }
        try (var connection = ds.getConnection();
             var statement = connection.prepareStatement("SELECT price FROM products WHERE id = ?")) {
            statement.setLong(1, productId);
            try (var result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new NoSuchElementException("Không tìm thấy product id=" + productId);
                }
                return result.getBigDecimal("price");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Không thể đọc giá sản phẩm", failure);
        }
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * double dùng chuẩn IEEE 754 nhị phân nên các số thập phân như 0.1 hay 0.2 bị làm tròn sai số,
 * dẫn tới 0.1d + 0.2d == 0.3d trả về false. NUMERIC(19,2) và BigDecimal tính chính xác hệ thập phân.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * CHECK (quantity BETWEEN 1 AND 1000) chỉ từ chối dòng khi biểu thức trả về FALSE; với NULL biểu thức
 * trả về UNKNOWN nên dòng vẫn qua được CHECK nếu thiếu NOT NULL. Cần kết hợp cả CHECK và NOT NULL.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Constraint ở DB bảo vệ invariant trước mọi writer (script SQL, migration, service khác hoặc lỗi
 * concurrency ở tầng ứng dụng), còn validation ở Java chỉ là lớp phản hồi sớm ở một ứng dụng.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Dùng TIMESTAMP WITH TIME ZONE khi cần lưu chính xác một instant (thời điểm tạo đơn); DATE chỉ lưu
 * ngày lịch. PostgreSQL lưu instant chuẩn hóa UTC và chuyển đổi sang timezone hiển thị khi truy vấn.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Không. DEFAULT chỉ áp dụng khi bỏ cột khỏi câu INSERT hoặc dùng từ khóa DEFAULT; khi ứng dụng gửi
 * explicit NULL, PostgreSQL chèn NULL vào cột đó và vi phạm NOT NULL (SQLSTATE 23502).
 * SOLUTION-END
 */
