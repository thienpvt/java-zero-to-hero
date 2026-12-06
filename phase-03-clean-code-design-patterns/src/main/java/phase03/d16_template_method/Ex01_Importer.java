package phase03.d16_template_method;

import java.util.ArrayList;
import java.util.List;

/**
 * Template Method — Bài 1: khung thuật toán cố định và các bước trừu tượng
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 16 (Template Method), câu 1–3.
 * Cần làm trước: d15_observer.
 * Cách làm: làm lần lượt Q1–Q3; chạy test trong {@code Ex01_ImporterTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [DỰ ĐOÁN] Template Method giải quyết vấn đề gì?
 *   Bắt đầu   : điền {@code Q1_TEMPLATE_PROBLEM} bằng một giá trị của {@code Problem}.
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q1} nêu khung thuật toán cố định ở lớp cha.
 * <p>
 * Q2 [DỰ ĐOÁN] Template Method khác Strategy thế nào?
 *   Bắt đầu   : điền {@code Q2_TEMPLATE_VS_STRATEGY} bằng một giá trị của {@code Difference}.
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} nêu inheritance (khung cố định) vs composition (đổi bước lúc runtime).
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Pattern này dựa trên inheritance hay composition, và {@code final} bảo vệ điều gì?
 *   Bắt đầu   : điền {@code Q3_USES_INHERITANCE} và {@code Q3_IMPORT_DATA_IS_FINAL} (true nếu subclass
 *               không thể override {@code importData} để phá thứ tự bước).
 *   Code      : cài {@code DataImporter.importData(String)}, {@code CsvImporter} và {@code JsonArrayImporter}:
 *               - {@code DataImporter.importData(String rawInput)}:
 *                 1) Ném {@code IllegalArgumentException} nếu {@code rawInput == null}.
 *                 2) Xóa {@code stepTrace} cũ của instance, gọi {@code read(rawInput)} và ghi {@code "read"}.
 *                 3) Với từng phần tử, gọi {@code validate(row)} và ghi {@code "validate"}.
 *                 4) Với từng bản ghi sạch, gọi {@code formatRecord(cleanRow)} và ghi {@code "formatRecord"}.
 *                 5) Trả về {@code List.copyOf(formatted)}.
 *               - {@code CsvImporter}:
 *                 - {@code read}: nếu {@code rawInput.isBlank()} trả {@code List.of()}; ngược lại tách bằng
 *                   {@code rawInput.split(",", -1)}.
 *                 - {@code validate}: {@code row == null ? "" : row.strip()}; nếu rỗng ném {@code IllegalArgumentException}.
 *                 - {@code formatRecord}: trả {@code "csv:" + cleanRow}.
 *               - {@code JsonArrayImporter}:
 *                 - {@code read}: {@code rawInput.strip()}; nếu rỗng hoặc {@code "[]"} trả {@code List.of()};
 *                   nếu không bắt đầu bằng {@code "["} và kết thúc bằng {@code "]"} ném {@code IllegalArgumentException};
 *                   cắt bỏ {@code [} và {@code ]}, nếu phần trong rỗng/blank trả {@code List.of()}, ngược lại
 *                   tách bằng {@code inner.split(",", -1)}.
 *                 - {@code validate}: {@code row == null ? "" : row.strip()}; nếu rỗng ném {@code IllegalArgumentException}.
 *                 - {@code formatRecord}: trả {@code "json:" + cleanRow}.
 *   Kiểm chứng: chạy {@code q03_prediction}, {@code q03_csvAndJsonShareFinalSkeletonAndTraceOrder},
 *               {@code q03_blankInputAndInvalidRowsHandled}.
 *   Hoàn thành khi: mọi test {@code q03_*} xanh và {@code ANSWER Q3} giải thích vai trò inheritance và {@code final}.
 */
public class Ex01_Importer {

    /** Vấn đề Template Method giải quyết. */
    public enum Problem {
        FASTER_IO,
        FIXED_ALGORITHM_WITH_VARIABLE_STEPS,
        FEWER_CLASSES
    }

    /** Template Method khác Strategy ở đâu. */
    public enum Difference {
        SAME_THING,
        INHERITANCE_FIXED_FLOW_VS_COMPOSITION_SWAPPABLE_STEPS,
        TEMPLATE_IS_FASTER
    }

    // Q1 — Template Method giải quyết vấn đề gì.
    static final Problem Q1_TEMPLATE_PROBLEM = null;
    // Q2 — Template Method khác Strategy ở đâu.
    static final Difference Q2_TEMPLATE_VS_STRATEGY = null;
    // Q3a — Template Method dựa trên inheritance.
    static final Boolean Q3_USES_INHERITANCE = null;
    // Q3b — importData là final nên subclass không override làm lệch thứ tự read -> validate -> formatRecord.
    static final Boolean Q3_IMPORT_DATA_IS_FINAL = null;

    /** Class cha cố định bộ khung {@code read -> validate -> formatRecord}; subclass cài từng bước. */
    public abstract static class DataImporter {

        private final List<String> stepTrace = new ArrayList<>();

        /**
         * Chạy quy trình import theo thứ tự cố định: {@code read -> validate -> formatRecord}.
         *
         * @param rawInput dữ liệu thô đầu vào (không null; chuỗi blank trả về danh sách rỗng)
         * @return danh sách bản ghi đã định dạng (không thể thay đổi)
         * @throws IllegalArgumentException nếu {@code rawInput} null, sai cú pháp hoặc có phần tử rỗng
         */
        public final List<String> importData(String rawInput) {
            throw new UnsupportedOperationException("TODO Q3");
        }

        /** Thứ tự các bước đã chạy trong lần {@link #importData(String)} gần nhất. */
        public final List<String> stepTrace() {
            return List.copyOf(stepTrace);
        }

        protected abstract List<String> read(String rawInput);

        protected abstract String validate(String row);

        protected abstract String formatRecord(String cleanRow);
    }

    public static final class CsvImporter extends DataImporter {

        @Override
        protected List<String> read(String rawInput) {
            throw new UnsupportedOperationException("TODO Q3");
        }

        @Override
        protected String validate(String row) {
            throw new UnsupportedOperationException("TODO Q3");
        }

        @Override
        protected String formatRecord(String cleanRow) {
            throw new UnsupportedOperationException("TODO Q3");
        }
    }

    public static final class JsonArrayImporter extends DataImporter {

        @Override
        protected List<String> read(String rawInput) {
            throw new UnsupportedOperationException("TODO Q3");
        }

        @Override
        protected String validate(String row) {
            throw new UnsupportedOperationException("TODO Q3");
        }

        @Override
        protected String formatRecord(String cleanRow) {
            throw new UnsupportedOperationException("TODO Q3");
        }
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
