package phase03.d04_isp;

import java.util.ArrayList;
import java.util.List;

/**
 * ISP — Bài 1: Vai trò của máy in và ranh giới tách Interface
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 4 (Interface Segregation Principle), câu 1–5.
 * Cần làm trước: d03_lsp.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_MachineRolesTest} bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [CODE + TỰ TRẢ LỜI] ISP giải quyết vấn đề gì?
 *   Bắt đầu   : đọc các interface vai trò đã tách ({@code Printer}, {@code Scanner}, {@code Fax})
 *               bên dưới rồi cài {@code SimplePrinter} (chỉ {@code Printer}),
 *               {@code MultiFunctionMachine} ({@code Printer, Scanner, Fax}), và client method
 *               {@code runPrintBatch(List<? extends Printer>, String)}.
 *   Code      :
 *               - {@code SimplePrinter.print(doc)}: ném {@code IllegalArgumentException} nếu
 *                 {@code doc} null/blank; ngược lại trả {@code "print:" + doc}.
 *               - {@code MultiFunctionMachine}: {@code print(doc)} trả {@code "print:" + doc},
 *                 {@code scan(doc)} trả {@code "scan:" + doc}, {@code fax(doc)} trả {@code "fax:" + doc}
 *                 (đều ném {@code IllegalArgumentException} nếu {@code doc} null/blank).
 *               - {@code runPrintBatch(printers, doc)}: ném {@code IllegalArgumentException} nếu
 *                 {@code printers == null}, chứa phần tử {@code null}, hoặc {@code doc} null/blank;
 *                 trả về {@code List<String>} kết quả {@code p.print(doc)} theo đúng thứ tự.
 *   Kiểm chứng: chạy {@code q01_segregatedRolesAndBatchPrint}.
 *   Hoàn thành khi: test q01 xanh + viết xong khối ANSWER Q1 nêu rõ client {@code runPrintBatch}
 *               chỉ phụ thuộc vào {@code Printer} chứ không phụ thuộc {@code Scanner}/{@code Fax}.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Interface có càng nhỏ càng tốt không?
 *   Bắt đầu   : đọc {@code TransactionControl} (3 method {@code begin}, {@code commit},
 *               {@code rollback} gắn chặt trong một vòng đời transaction) và
 *               {@code TxBeginner}/{@code TxCommitter}/{@code TxRollbacker}.
 *               Việc gộp 3 method cùng vòng đời đó vào một interface {@code TransactionControl}
 *               có vi phạm ISP không? Điền {@code Q2_TRANSACTION_CONTROL_VIOLATES_ISP} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q02_cohesiveInterfaceNotViolation_prediction}.
 *   Hoàn thành khi: test q02 xanh + viết xong khối ANSWER Q2 phân biệt "vừa đủ một vai trò gắn kết"
 *               với "càng nhỏ càng tốt bất chấp cắt vụn".
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Một implementation có nhiều method throw
 * {@code UnsupportedOperationException} nói lên điều gì?
 *   Bắt đầu   : đọc {@code FatMachine}, {@code BasicLaserPrinter}, và
 *               {@code runFatScanBatch(List<FatMachine>, String)} bên dưới. Khi chạy batch scan
 *               trên danh sách chứa {@code AllInOneFat} và {@code BasicLaserPrinter}, lời gọi có
 *               ném {@code UnsupportedOperationException} không?
 *               Điền {@code Q3_FAT_SCAN_BATCH_THROWS_UNSUPPORTED} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_fatScanBatchFailure_prediction}.
 *   Hoàn thành khi: test q03 xanh + viết xong khối ANSWER Q3 chỉ ra nguyên nhân là fat interface
 *               ép implementation hứa những vai trò nó không có.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] ISP liên quan đến cohesion như thế nào?
 *   Bắt đầu   : sau khi tách {@code Printer}, {@code Scanner}, {@code Fax} ở Q1, giả sử giao thức
 *               {@code Fax} đổi chữ ký thêm tham số {@code retryCount}. Bao nhiêu client chỉ dùng
 *               {@code Printer} (như {@code runPrintBatch} và {@code SimplePrinter}) bị buộc sửa
 *               chữ ký hay biên dịch lại vì thay đổi ở {@code Fax}?
 *               Điền {@code Q4_PRINTER_CLIENTS_AFFECTED_WHEN_FAX_CHANGES} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_ispCohesionIsolation_prediction}.
 *   Hoàn thành khi: test q04 xanh + viết xong khối ANSWER Q4 giải thích ISP chính là cohesion nhìn
 *               từ góc độ client sử dụng interface.
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khi nào tách interface gây fragmentation quá mức?
 *   Bắt đầu   : đọc chữ ký {@code FragmentedTxCaller.execute} (phải nhận rời
 *               {@code TxBeginner}, {@code TxCommitter}, {@code TxRollbacker}) so với
 *               {@code CohesiveTxCaller.execute(TransactionControl, Runnable)}.
 *               {@code FragmentedTxCaller.execute} phải nhận bao nhiêu tham số interface chỉ cho
 *               một transaction? Điền {@code Q5_FRAGMENTED_TX_PARAM_COUNT} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q05_fragmentationParamCount_prediction}.
 *   Hoàn thành khi: test q05 xanh + viết xong khối ANSWER Q5 nêu dấu hiệu tách vụn quá mức (mọi
 *               caller luôn phải nhận cả chùm interface nhỏ cùng lúc).
 */
public class Ex01_MachineRoles {

    /** Cho sẵn, không sửa: ví dụ fat interface gộp 3 vai trò khác nhau. */
    public interface FatMachine {
        String print(String doc);

        String scan(String doc);

        String fax(String doc);
    }

    public static final class AllInOneFat implements FatMachine {
        @Override
        public String print(String doc) {
            return "print:" + doc;
        }

        @Override
        public String scan(String doc) {
            return "scan:" + doc;
        }

        @Override
        public String fax(String doc) {
            return "fax:" + doc;
        }
    }

    /** Cho sẵn, không sửa: máy in thường bị ép cài {@code FatMachine} nên phải ném exception. */
    public static final class BasicLaserPrinter implements FatMachine {
        @Override
        public String print(String doc) {
            return "print:" + doc;
        }

        @Override
        public String scan(String doc) {
            throw new UnsupportedOperationException("BasicLaserPrinter không hỗ trợ scan.");
        }

        @Override
        public String fax(String doc) {
            throw new UnsupportedOperationException("BasicLaserPrinter không hỗ trợ fax.");
        }
    }

    static List<String> runFatScanBatch(List<FatMachine> machines, String doc) {
        List<String> results = new ArrayList<>(machines.size());
        for (FatMachine machine : machines) {
            results.add(machine.scan(doc));
        }
        return results;
    }

    /** Vai trò in tài liệu. */
    public interface Printer {
        String print(String doc);
    }

    /** Vai trò quét tài liệu. */
    public interface Scanner {
        String scan(String doc);
    }

    /** Vai trò gửi fax tài liệu. */
    public interface Fax {
        String fax(String doc);
    }

    /** Máy chỉ in: chỉ cài {@code Printer}, không bị ép cài {@code Scanner} hay {@code Fax}. */
    public static final class SimplePrinter implements Printer {

        @Override
        public String print(String doc) {
            // SOLUTION-BEGIN throw Q1
            if (doc == null || doc.isBlank()) {
                throw new IllegalArgumentException("Tài liệu in không được rỗng.");
            }
            return "print:" + doc;
            // SOLUTION-END
        }
    }

    /** Máy đa năng: ghép cả 3 vai trò {@code Printer}, {@code Scanner}, {@code Fax}. */
    public static final class MultiFunctionMachine implements Printer, Scanner, Fax {

        @Override
        public String print(String doc) {
            // SOLUTION-BEGIN throw Q1
            if (doc == null || doc.isBlank()) {
                throw new IllegalArgumentException("Tài liệu in không được rỗng.");
            }
            return "print:" + doc;
            // SOLUTION-END
        }

        @Override
        public String scan(String doc) {
            // SOLUTION-BEGIN throw Q1
            if (doc == null || doc.isBlank()) {
                throw new IllegalArgumentException("Tài liệu scan không được rỗng.");
            }
            return "scan:" + doc;
            // SOLUTION-END
        }

        @Override
        public String fax(String doc) {
            // SOLUTION-BEGIN throw Q1
            if (doc == null || doc.isBlank()) {
                throw new IllegalArgumentException("Tài liệu fax không được rỗng.");
            }
            return "fax:" + doc;
            // SOLUTION-END
        }
    }

    /**
     * Client chỉ cần vai trò in: nhận mọi {@code Printer} (cả {@code SimplePrinter} lẫn
     * {@code MultiFunctionMachine}) mà không biết đến {@code Scanner} hay {@code Fax}.
     *
     * @throws IllegalArgumentException nếu {@code printers} null, chứa phần tử null, hoặc {@code doc}
     *                                  null/blank
     */
    static List<String> runPrintBatch(List<? extends Printer> printers, String doc) {
        // SOLUTION-BEGIN throw Q1
        if (printers == null) {
            throw new IllegalArgumentException("Danh sách máy in không được null.");
        }
        if (doc == null || doc.isBlank()) {
            throw new IllegalArgumentException("Tài liệu in không được rỗng.");
        }
        List<String> results = new ArrayList<>(printers.size());
        for (Printer printer : printers) {
            if (printer == null) {
                throw new IllegalArgumentException("Phần tử Printer không được null.");
            }
            results.add(printer.print(doc));
        }
        return List.copyOf(results);
        // SOLUTION-END
    }

    /** Interface gắn kết (cohesive): 3 thao tác luôn đi cùng nhau trong 1 vòng đời transaction. */
    interface TransactionControl {
        void begin();

        void commit();

        void rollback();
    }

    interface TxBeginner {
        void begin();
    }

    interface TxCommitter {
        void commit();
    }

    interface TxRollbacker {
        void rollback();
    }

    static final class CohesiveTxCaller {
        static void execute(TransactionControl tx, Runnable work) {
            tx.begin();
            try {
                work.run();
                tx.commit();
            } catch (RuntimeException ex) {
                tx.rollback();
                throw ex;
            }
        }
    }

    static final class FragmentedTxCaller {
        static void execute(TxBeginner beginner, TxCommitter committer, TxRollbacker rollbacker, Runnable work) {
            beginner.begin();
            try {
                work.run();
                committer.commit();
            } catch (RuntimeException ex) {
                rollbacker.rollback();
                throw ex;
            }
        }
    }

    // Q2 — TransactionControl gộp begin/commit/rollback có vi phạm ISP không?
    static final Boolean Q2_TRANSACTION_CONTROL_VIOLATES_ISP = false; // SOLUTION-VALUE

    // Q3 — runFatScanBatch với BasicLaserPrinter trong danh sách có ném UnsupportedOperationException?
    static final Boolean Q3_FAT_SCAN_BATCH_THROWS_UNSUPPORTED = true; // SOLUTION-VALUE

    // Q4 — Số client chỉ phụ thuộc Printer bị ảnh hưởng khi Fax đổi chữ ký.
    static final Integer Q4_PRINTER_CLIENTS_AFFECTED_WHEN_FAX_CHANGES = 0; // SOLUTION-VALUE

    // Q5 — Số tham số interface tách rời mà FragmentedTxCaller.execute phải nhận chỉ cho 1 transaction.
    static final Integer Q5_FRAGMENTED_TX_PARAM_COUNT = 3; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * ISP giải quyết tình trạng client bị ép phụ thuộc vào những method nó không gọi. Khi tách FatMachine
 * thành Printer, Scanner, Fax, client runPrintBatch chỉ phụ thuộc Printer và làm việc an toàn với
 * cả SimplePrinter lẫn MultiFunctionMachine.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Không phải cứ nhỏ nhất có thể là tốt. Interface đúng chuẩn ISP cần gắn kết theo một vai trò trọn vẹn:
 * TransactionControl có 3 method begin, commit, rollback nhưng mọi client điều phối transaction đều
 * cần cả 3 method đó cùng lúc, nên đây là interface cohesive chứ không phải fat interface.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Việc một implementation ném UnsupportedOperationException cho nhiều method chứng tỏ interface đang
 * gộp nhiều vai trò không cùng tồn tại trên mọi thiết bị. Thay vì vá bằng exception lúc runtime, cần
 * tách interface theo vai trò để compiler chặn ngay việc dùng sai khả năng.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * ISP chính là cohesion nhìn từ phía client. Khi mỗi interface chỉ chứa một vai trò gắn kết, thay đổi
 * ở vai trò Fax (như thêm tham số retry) làm 0 client chỉ dùng Printer bị ảnh hưởng hay phải biên dịch lại.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Tách interface gây fragmentation quá mức khi bạn bẻ một vòng đời gắn kết (begin/commit/rollback)
 * thành các interface 1-method rời rạc, buộc mọi caller như FragmentedTxCaller phải nhận cùng lúc 3
 * tham số rời chỉ để chạy một transaction, tăng boilerplate mà không giảm coupling thật sự.
 * SOLUTION-END
 */
