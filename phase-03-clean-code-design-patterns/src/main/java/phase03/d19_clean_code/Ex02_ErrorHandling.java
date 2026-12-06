package phase03.d19_clean_code;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Clean Code — Bài 2: dịch lỗi ở boundary, giữ cause và đóng resource đúng vòng đời
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 19 (Clean Code Fundamentals), câu 7–8.
 * Cần làm trước: Ex01_NamingAndFunctions.
 * Cách làm: chạy test trong Ex02_ErrorHandlingTest bằng nút ▶ cạnh tên test (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q7 [CODE + TỰ TRẢ LỜI] Exception nên được translate ở boundary nào và đóng resource ra sao?
 *   Bắt đầu   : đọc {@code RateStream}, {@code RateStreamFactory} và {@code RateUnavailableException};
 *               cài đặt {@code RateClientAdapter.fetchRate(String currency)}.
 *   Kiểm chứng: chạy các test {@code q07_*}.
 *   Code      : {@code RateClientAdapter.fetchRate(currency)}:
 *               <ul>
 *                 <li>Ném {@code IllegalArgumentException} nếu {@code currency == null || currency.isBlank()}.</li>
 *                 <li>Mở {@code RateStream} bằng {@code try-with-resources} ({@code factory.open()}) và gọi
 *                     {@code stream.readRate(currency)} để đảm bảo {@code close()} luôn chạy kể cả khi
 *                     {@code readRate} ném {@code IOException}.</li>
 *                 <li>Bắt {@code IOException} (từ {@code open()} hoặc {@code readRate()}) và ném
 *                     {@code RateUnavailableException(message, cause)} giữ nguyên {@code cause}.</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q07_*} xanh và viết xong khối {@code ANSWER Q7}.
 * <p>
 * Q8 [DỰ ĐOÁN + CODE] Catch {@code Exception} rồi log và tiếp tục có rủi ro gì?
 *   Bắt đầu   : đọc {@code SwallowingBatchCalculator.sumIgnoringErrors(List<String>)} bên dưới;
 *               điền hằng số {@code Q8_SWALLOWED_BATCH_TOTAL} (thay {@code null}) cho kết quả sai
 *               âm thầm khi đầu vào là {@code List.of("100", "BROKEN", "200")}.
 *               Sau đó cài đặt {@code parseAmountsStrict(Path file)} fail-fast khi dữ liệu hỏng.
 *   Kiểm chứng: chạy các test {@code q08_*}.
 *   Code      : {@code parseAmountsStrict(Path file)}:
 *               <ul>
 *                 <li>Ném {@code IllegalArgumentException} nếu {@code file == null}.</li>
 *                 <li>Đọc toàn bộ dòng từ {@code file}; nếu gặp {@code IOException}, ném
 *                     {@code UncheckedIOException} giữ nguyên {@code cause}.</li>
 *                 <li>Ném {@code IllegalArgumentException} nếu file không có dòng nào, hoặc có dòng
 *                     trống ({@code line.isBlank()}), hoặc số parse ra bị âm ({@code < 0}).</li>
 *                 <li>Nếu parse dòng (đã {@code strip()}) gặp {@code NumberFormatException}, ném
 *                     {@code IllegalArgumentException(message, cause)} giữ nguyên {@code NumberFormatException}
 *                     làm {@code getCause()}.</li>
 *                 <li>Trả về {@code List<Long>} bất biến theo đúng thứ tự các dòng.</li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q08_*} xanh và viết xong khối {@code ANSWER Q8}.
 */
public class Ex02_ErrorHandling {

    /** Luồng đọc tỉ giá từ hệ ngoài, cần đóng đúng vòng đời. */
    public interface RateStream extends AutoCloseable {

        long readRate(String currency) throws IOException;

        @Override
        void close() throws IOException;
    }

    /** Factory mở kết nối {@code RateStream} mới cho mỗi lần gọi. */
    @FunctionalInterface
    public interface RateStreamFactory {

        RateStream open() throws IOException;
    }

    /** Lỗi mức ứng dụng được dịch ở lớp biên, luôn giữ nguyên nguyên nhân gốc ({@code getCause()}). */
    public static class RateUnavailableException extends RuntimeException {

        public RateUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Adapter lớp biên: đóng {@code RateStream} bằng try-with-resources và dịch {@code IOException}. */
    public static final class RateClientAdapter {

        private final RateStreamFactory factory;

        public RateClientAdapter(RateStreamFactory factory) {
            if (factory == null) {
                throw new IllegalArgumentException("RateStreamFactory không được null.");
            }
            this.factory = factory;
        }

        public long fetchRate(String currency) {
            throw new UnsupportedOperationException("TODO Q7");
        }
    }

    /**
     * Cho sẵn (phản ví dụ cho Q8): nuốt mọi {@code Exception} trong vòng lặp rồi chạy tiếp,
     * làm tổng hóa đơn bị sai lệch âm thầm thay vì báo lỗi.
     */
    public static final class SwallowingBatchCalculator {

        private SwallowingBatchCalculator() {
        }

        public static long sumIgnoringErrors(List<String> lines) {
            long total = 0;
            for (String line : lines) {
                try {
                    total += Long.parseLong(line.strip());
                } catch (Exception ignored) {
                    // Phản ví dụ: chỉ log hoặc bỏ qua rồi tiếp tục làm sai lệch dữ liệu
                }
            }
            return total;
        }
    }

    /**
     * Đọc và parse danh sách số tiền từ file theo chế độ nghiêm ngặt (fail-fast).
     *
     * @throws IllegalArgumentException nếu {@code file == null}, file rỗng, có dòng trống,
     *         giá trị âm, hoặc dòng không parse được thành {@code long} (giữ nguyên
     *         {@code NumberFormatException} trong {@code getCause()})
     * @throws UncheckedIOException nếu đọc file gặp {@code IOException} (giữ nguyên {@code cause})
     */
    public static List<Long> parseAmountsStrict(Path file) {
        throw new UnsupportedOperationException("TODO Q8");
    }

    // Q8 — SwallowingBatchCalculator.sumIgnoringErrors(List.of("100", "BROKEN", "200")) trả về bao nhiêu?
    static final Long Q8_SWALLOWED_BATCH_TOTAL = null;
}

/* ANSWER Q7:
 *
 */

/* ANSWER Q8:
 *
 */
