package phase03.d16_template_method;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Template Method — Bài 2: rủi ro quá nhiều override point và chuyển sang Strategy composition
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 16 (Template Method), câu 4–5.
 * Cần làm trước: {@code Ex01_Importer}.
 * Cách làm: làm Q4 rồi Q5; chạy test trong {@code Ex02_OverridableStepsTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q4 [DỰ ĐOÁN] Khi có quá nhiều override point hoặc hook thì vấn đề gì xảy ra?
 *   Bắt đầu   : đọc {@code BaseAuditImporter} và subclass {@code ForgottenSuperHookImporter} bên dưới.
 *               {@code ForgottenSuperHookImporter} override {@code beforeImport()} nhưng quên gọi
 *               {@code super.beforeImport()}, làm mất bước {@code "audit:init"}.
 *               Điền hai dự đoán: {@code Q4_FRAGILE_HOOK_BREAKS_BASE_INVARIANT} và
 *               {@code Q4_FORGOTTEN_SUPER_INIT_COUNT} (số lần {@code "audit:init"} xuất hiện trong
 *               {@code trace} sau khi chạy {@code new ForgottenSuperHookImporter().importData("a,b")}).
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q4} giải thích vấn đề fragile base class và mất bất biến.
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Khi nào Strategy linh hoạt hơn Template Method?
 *   Bắt đầu   : điền {@code Q5_STRATEGY_SWAPPABLE_AT_RUNTIME} (true nếu pipeline ghép bằng composition
 *               cho phép đổi riêng từng bước lúc runtime mà không tạo thêm subclass).
 *   Code      : cài {@code ComposableImportPipeline}:
 *               - Constructor {@code (RowParser, RowValidator, RowFormatter)}: ném {@code NullPointerException}
 *                 nếu bất kỳ thành phần nào null.
 *               - {@code run(String rawInput)}: ném {@code IllegalArgumentException} nếu {@code rawInput == null};
 *                 gọi {@code parser.parse(rawInput)} → với mỗi phần tử gọi {@code validator.validate(row)} →
 *                 gọi {@code formatter.format(clean)} → trả {@code List.copyOf(result)}.
 *               - {@code withFormatter(RowFormatter newFormatter)}: trả về một {@code ComposableImportPipeline}
 *                 mới dùng lại {@code parser} và {@code validator} hiện tại cùng {@code newFormatter}.
 *   Kiểm chứng: chạy {@code q05_prediction} và {@code q05_composablePipelineSwapsStepsWithoutSubclassing}.
 *   Hoàn thành khi: mọi test {@code q05_*} xanh và {@code ANSWER Q5} nêu rõ khi nào nên chọn Strategy.
 */
public class Ex02_OverridableSteps {

    // Q4a — Quá nhiều hook làm lớp con dễ phá bất biến của lớp cha.
    static final Boolean Q4_FRAGILE_HOOK_BREAKS_BASE_INVARIANT = true; // SOLUTION-VALUE
    // Q4b — Số lần "audit:init" xuất hiện khi subclass override beforeImport() mà quên gọi super.beforeImport().
    static final Integer Q4_FORGOTTEN_SUPER_INIT_COUNT = 0; // SOLUTION-VALUE
    // Q5 — Strategy composition cho phép đổi từng bước lúc runtime mà không cần subclass mới.
    static final Boolean Q5_STRATEGY_SWAPPABLE_AT_RUNTIME = true; // SOLUTION-VALUE

    /** Cho sẵn để minh họa Q4: lớp cha dựa vào hook {@code beforeImport()} để ghi audit bắt buộc. */
    public abstract static class BaseAuditImporter {

        public final List<String> trace = new ArrayList<>();

        public final List<String> importData(String rawInput) {
            trace.clear();
            beforeImport();
            List<String> out = new ArrayList<>();
            for (String row : read(rawInput)) {
                out.add(formatRecord(row.strip()));
            }
            afterImport(out);
            return List.copyOf(out);
        }

        /** Bất biến kỳ vọng: mọi subclass phải ghi {@code "audit:init"} trước khi chạy. */
        protected void beforeImport() {
            trace.add("audit:init");
        }

        protected void afterImport(List<String> out) {
            trace.add("audit:done:" + out.size());
        }

        protected abstract List<String> read(String rawInput);

        protected abstract String formatRecord(String cleanRow);
    }

    /** Cho sẵn để minh họa Q4: subclass override hook nhưng quên gọi {@code super.beforeImport()}. */
    public static final class ForgottenSuperHookImporter extends BaseAuditImporter {

        @Override
        protected void beforeImport() {
            trace.add("subclass:custom-prep");
        }

        @Override
        protected List<String> read(String rawInput) {
            return rawInput.isBlank() ? List.of() : List.of(rawInput.split(","));
        }

        @Override
        protected String formatRecord(String cleanRow) {
            return "item:" + cleanRow;
        }
    }

    public interface RowParser {
        List<String> parse(String rawInput);
    }

    public interface RowValidator {
        String validate(String row);
    }

    public interface RowFormatter {
        String format(String cleanRow);
    }

    /** Pipeline ghép bước bằng Strategy composition, thay đổi từng bước độc lập lúc runtime. */
    public static final class ComposableImportPipeline {

        private final RowParser parser;
        private final RowValidator validator;
        private final RowFormatter formatter;

        public ComposableImportPipeline(RowParser parser, RowValidator validator, RowFormatter formatter) {
            this.parser = Objects.requireNonNull(parser, "parser must not be null");
            this.validator = Objects.requireNonNull(validator, "validator must not be null");
            this.formatter = Objects.requireNonNull(formatter, "formatter must not be null");
        }

        /**
         * Chạy pipeline {@code parser -> validator -> formatter} trên {@code rawInput}.
         *
         * @param rawInput chuỗi dữ liệu đầu vào (không null)
         * @return danh sách chuỗi đã format (không thể thay đổi)
         * @throws IllegalArgumentException nếu {@code rawInput} null hoặc validator từ chối phần tử
         */
        public List<String> run(String rawInput) {
            // SOLUTION-BEGIN throw Q5
            if (rawInput == null) {
                throw new IllegalArgumentException("rawInput must not be null");
            }
            List<String> parsed = parser.parse(rawInput);
            List<String> out = new ArrayList<>(parsed.size());
            for (String row : parsed) {
                String clean = validator.validate(row);
                out.add(formatter.format(clean));
            }
            return List.copyOf(out);
            // SOLUTION-END
        }

        /**
         * Tạo pipeline mới dùng cùng parser và validator nhưng thay {@link RowFormatter} khác.
         *
         * @param newFormatter formatter thay thế (không null)
         * @return pipeline mới với formatter đã đổi
         */
        public ComposableImportPipeline withFormatter(RowFormatter newFormatter) {
            // SOLUTION-BEGIN throw Q5
            return new ComposableImportPipeline(parser, validator, newFormatter);
            // SOLUTION-END
        }
    }
}

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Quá nhiều override point và hook tạo ra vấn đề fragile base class: subclass phải hiểu thứ tự gọi,
 * trạng thái chia sẻ và quy ước ngầm (như phải gọi super.beforeImport()). Chỉ cần một subclass quên
 * gọi super là bất biến audit của lớp cha bị vỡ âm thầm mà compiler không hề báo lỗi.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Strategy linh hoạt hơn Template Method khi các bước thay đổi độc lập (tránh bùng nổ tổ hợp M x N
 * subclass), cần hoán đổi chiến lược theo cấu hình lúc runtime, hoặc cần test riêng từng bước mà không
 * phải khởi tạo cả cây kế thừa.
 * SOLUTION-END
 */
