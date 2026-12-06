package phase03.d19_clean_code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_ErrorHandlingTest {

    private static final String HINT_Q8 =
            "sumIgnoringErrors nuốt lỗi ở dòng \"BROKEN\" nên chỉ cộng 100 + 200 = 300.";

    private static final class RecordingStream implements Ex02_ErrorHandling.RateStream {

        private final long rate;
        private final boolean failOnRead;
        boolean closed;

        RecordingStream(long rate, boolean failOnRead) {
            this.rate = rate;
            this.failOnRead = failOnRead;
        }

        @Override
        public long readRate(String currency) throws IOException {
            if (failOnRead) {
                throw new IOException("socket reset for " + currency);
            }
            return rate;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    @Test
    @DisplayName("Q7: fetchRate thành công và đóng RateStream đúng vòng đời")
    void q07_fetchRateSuccessClosesStream() {
        RecordingStream stream = new RecordingStream(25_400L, false);
        Ex02_ErrorHandling.RateClientAdapter adapter =
                new Ex02_ErrorHandling.RateClientAdapter(() -> stream);

        assertEquals(25_400L, adapter.fetchRate("USD"));
        assertTrue(stream.closed, "RateStream phải được đóng sau khi đọc xong.");
    }

    @Test
    @DisplayName("Q7: readRate ném IOException vẫn đóng stream và giữ nguyên cause")
    void q07_translatesExceptionPreservesCauseAndClosesStream() {
        RecordingStream okStream = new RecordingStream(25_400L, false);
        assertEquals(25_400L, new Ex02_ErrorHandling.RateClientAdapter(() -> okStream).fetchRate("USD"));

        RecordingStream failingStream = new RecordingStream(0L, true);
        Ex02_ErrorHandling.RateClientAdapter failingAdapter =
                new Ex02_ErrorHandling.RateClientAdapter(() -> failingStream);
        Ex02_ErrorHandling.RateUnavailableException thrown = assertThrows(
                Ex02_ErrorHandling.RateUnavailableException.class,
                () -> failingAdapter.fetchRate("USD"));
        assertInstanceOf(IOException.class, thrown.getCause());
        assertTrue(failingStream.closed, "try-with-resources phải đóng RateStream kể cả khi readRate lỗi.");

        Ex02_ErrorHandling.RateClientAdapter openFailingAdapter =
                new Ex02_ErrorHandling.RateClientAdapter(() -> {
                    throw new IOException("connect refused");
                });
        Ex02_ErrorHandling.RateUnavailableException openError = assertThrows(
                Ex02_ErrorHandling.RateUnavailableException.class,
                () -> openFailingAdapter.fetchRate("EUR"));
        assertInstanceOf(IOException.class, openError.getCause());
        assertThrows(IllegalArgumentException.class, () -> failingAdapter.fetchRate(" "));
    }

    @Test
    @DisplayName("Q8 dự đoán: SwallowingBatchCalculator làm hỏng tổng hóa đơn âm thầm")
    void q08_swallowedTotal_prediction() {
        long actual = Ex02_ErrorHandling.SwallowingBatchCalculator.sumIgnoringErrors(
                List.of("100", "BROKEN", "200"));
        assertPrediction("Q8_SWALLOWED_BATCH_TOTAL", actual,
                Ex02_ErrorHandling.Q8_SWALLOWED_BATCH_TOTAL, HINT_Q8);
    }

    @Test
    @DisplayName("Q8: parseAmountsStrict đọc danh sách hợp lệ và fail-fast giữ cause khi lỗi")
    void q08_parseAmountsStrictValidAndFailures(@TempDir Path tempDir) throws IOException {
        Path validFile = tempDir.resolve("valid.txt");
        Files.writeString(validFile, "100\n 250 \n300\n");
        assertEquals(List.of(100L, 250L, 300L), Ex02_ErrorHandling.parseAmountsStrict(validFile));

        Path brokenFile = tempDir.resolve("broken.txt");
        Files.writeString(brokenFile, "100\nBROKEN\n200\n");
        IllegalArgumentException parseError = assertThrows(IllegalArgumentException.class,
                () -> Ex02_ErrorHandling.parseAmountsStrict(brokenFile));
        assertInstanceOf(NumberFormatException.class, parseError.getCause());

        Path blankLineFile = tempDir.resolve("blank.txt");
        Files.writeString(blankLineFile, "100\n   \n200\n");
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ErrorHandling.parseAmountsStrict(blankLineFile));

        Path emptyFile = tempDir.resolve("empty.txt");
        Files.writeString(emptyFile, "");
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ErrorHandling.parseAmountsStrict(emptyFile));

        Path negativeFile = tempDir.resolve("negative.txt");
        Files.writeString(negativeFile, "100\n-5\n");
        assertThrows(IllegalArgumentException.class,
                () -> Ex02_ErrorHandling.parseAmountsStrict(negativeFile));

        UncheckedIOException ioError = assertThrows(UncheckedIOException.class,
                () -> Ex02_ErrorHandling.parseAmountsStrict(tempDir.resolve("missing.txt")));
        assertInstanceOf(NoSuchFileException.class, ioError.getCause());
    }
}
