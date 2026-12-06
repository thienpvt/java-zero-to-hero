package phase03.d07_composition;

/**
 * Composition — Bài 2: Template Method (inheritance) vs Strategy (composition)
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 7 (Composition vs Inheritance), câu 5.
 * Cần làm trước: Ex01_ReuseWithoutIsA.
 * Cách làm: chạy test trong Ex02_TemplateVsStrategyTradeoffTest bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Template Method dùng inheritance; Strategy dùng composition. Trade-off là gì?
 *   Bắt đầu   : điền hằng số {@code Q5_TEMPLATE_VS_STRATEGY} bằng một giá trị của {@code Tradeoff}
 *               (thay {@code null}). Sau đó cài đặt {@code CsvTemplateImporter} (kế thừa
 *               {@code AbstractImporter}) và {@code StrategyImporter(Reader, Validator, Persister)}.
 *   Kiểm chứng: chạy các test {@code q05_*}.
 *   Code      :
 *               <ul>
 *                 <li>{@code CsvTemplateImporter.read()} trả về {@code "csv-row"}.</li>
 *                 <li>{@code CsvTemplateImporter.validate(raw)} ném {@code IllegalArgumentException}
 *                     nếu {@code raw == null || raw.isBlank()}, ngược lại trả về {@code "valid:" + raw}.</li>
 *                 <li>{@code CsvTemplateImporter.persist(valid)} ném {@code IllegalArgumentException}
 *                     nếu {@code valid == null || valid.isBlank()}, ngược lại trả về {@code "saved:" + valid}.</li>
 *                 <li>{@code StrategyImporter(Reader, Validator, Persister)}: constructor ném
 *                     {@code IllegalArgumentException} nếu bất kỳ tham số nào {@code null}.
 *                     {@code importData()} gọi {@code reader.read()}, kiểm tra kết quả không
 *                     {@code null}/blank (ném {@code IllegalArgumentException} nếu rỗng), gọi
 *                     {@code validator.validate(raw)}, kiểm tra không {@code null}/blank (ném
 *                     {@code IllegalArgumentException} nếu rỗng), rồi trả về
 *                     {@code persister.persist(valid)}.</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q05_*} xanh và viết xong khối {@code ANSWER Q5}.
 */
public class Ex02_TemplateVsStrategyTradeoff {

    /** Trade-off chính giữa Template Method và Strategy. */
    public enum Tradeoff {
        NONE,
        FIXED_SKELETON_VS_SWAPPABLE_STEPS,
        TEMPLATE_IS_ALWAYS_FASTER
    }

    /** Template Method: khung thuật toán cố định ở lớp cha, lớp con override từng bước. */
    public abstract static class AbstractImporter {

        public final String importData() {
            String raw = read();
            String valid = validate(raw);
            return persist(valid);
        }

        protected abstract String read();

        protected abstract String validate(String raw);

        protected abstract String persist(String valid);
    }

    /** Bước đọc dữ liệu cho StrategyImporter. */
    @FunctionalInterface
    public interface Reader {

        String read();
    }

    /** Bước kiểm tra dữ liệu cho StrategyImporter. */
    @FunctionalInterface
    public interface Validator {

        String validate(String raw);
    }

    /** Bước lưu dữ liệu cho StrategyImporter. */
    @FunctionalInterface
    public interface Persister {

        String persist(String valid);
    }

    /**
     * Cài đặt cố định theo Template Method cho nguồn CSV.
     *
     * <p>Định dạng chuẩn: {@code read()} -&gt; {@code "csv-row"};
     * {@code validate(raw)} -&gt; {@code "valid:" + raw} (từ chối null/blank);
     * {@code persist(valid)} -&gt; {@code "saved:" + valid} (từ chối null/blank).
     */
    public static final class CsvTemplateImporter extends AbstractImporter {

        @Override
        protected String read() {
            // SOLUTION-BEGIN throw Q5
            return "csv-row";
            // SOLUTION-END
        }

        @Override
        protected String validate(String raw) {
            // SOLUTION-BEGIN throw Q5
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException("Dữ liệu nhập không được rỗng.");
            }
            return "valid:" + raw;
            // SOLUTION-END
        }

        @Override
        protected String persist(String valid) {
            // SOLUTION-BEGIN throw Q5
            if (valid == null || valid.isBlank()) {
                throw new IllegalArgumentException("Dữ liệu đã kiểm tra không được rỗng.");
            }
            return "saved:" + valid;
            // SOLUTION-END
        }
    }

    /**
     * Cài đặt theo Strategy + Composition: các bước được đưa vào qua constructor và có thể
     * thay thế độc lập ở runtime.
     */
    public static final class StrategyImporter {

        private final Reader reader;
        private final Validator validator;
        private final Persister persister;

        public StrategyImporter(Reader reader, Validator validator, Persister persister) {
            if (reader == null || validator == null || persister == null) {
                throw new IllegalArgumentException("Reader, Validator và Persister phải khác null.");
            }
            this.reader = reader;
            this.validator = validator;
            this.persister = persister;
        }

        /**
         * Chạy pipeline {@code read -> validate -> persist}; ném {@code IllegalArgumentException}
         * nếu dữ liệu đọc được hoặc kết quả validate là {@code null} hoặc blank.
         */
        public String importData() {
            // SOLUTION-BEGIN throw Q5
            String raw = reader.read();
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException("Dữ liệu đọc vào không được rỗng.");
            }
            String valid = validator.validate(raw);
            if (valid == null || valid.isBlank()) {
                throw new IllegalArgumentException("Dữ liệu sau validate không được rỗng.");
            }
            return persister.persist(valid);
            // SOLUTION-END
        }
    }

    // Q5 — trade-off giữa Template Method và Strategy.
    static final Tradeoff Q5_TEMPLATE_VS_STRATEGY = Tradeoff.FIXED_SKELETON_VS_SWAPPABLE_STEPS; // SOLUTION-VALUE
}

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Template Method cố định bộ khung thuật toán ở class cha (importData là final) và dùng kế thừa
 * để subclass điền từng bước — ít class trung gian khi flow ổn định nhưng không tráo đổi từng
 * bước độc lập lúc runtime và gắn chặt subclass vào cây kế thừa.
 * Strategy dùng composition tách Reader, Validator, Persister thành các dependency riêng: dễ phối
 * ghép, thay đổi ở runtime và test từng bước độc lập, đổi lại phải tạo thêm interface và nối graph.
 * SOLUTION-END
 */
