package phase08.d07_structured_logging_mdc;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/**
 * Structured Logging, SLF4J {@link MDC} và Redaction / Chống CRLF Log Injection.
 * <p>
 * Nguồn: 08-production-devops.md, mục 7 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code RequestLoggingContext} và {@code LogSanitizer},
 * và viết câu trả lời vào các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Nếu đặt {@code MDC.put("traceId", ...)} trong handler nhưng quên xóa trong {@code finally}, lỗi gì xảy ra trên thread pool server?
 *   Bắt đầu   : điền {@code Q1_MISSING_MDC_CLEANUP_LEAKS_TO_NEXT_REQUEST} ({@code Boolean}) và giải thích cơ chế {@code ThreadLocal} trong {@code ANSWER Q1}.
 *   Kiểm chứng: chạy {@code q01_mdcLeakPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Vì sao {@code log.debug("Payload: " + obj)} tốn tài nguyên hơn {@code log.debug("Payload: {}", obj)} khi mức log thực tế là {@code INFO}?
 *   Bắt đầu   : điền {@code Q2_CONCAT_EVALUATES_BEFORE_LEVEL_CHECK} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q02_parameterizedLoggingPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Structured logging (JSON hoặc key-value đồng nhất) giúp ích gì so với log văn xuôi nhiều dòng khi điều tra sự cố?
 *   Kiểm chứng: chạy {@code q03_structuredFormatCheck} và trả lời trong {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Cần truyền {@code MDC} sang worker thread và làm sạch CRLF / redact header nhạy cảm bằng SLF4J/Logback như thế nào?
 *   Bắt đầu   : cài đặt {@code RequestLoggingContext} và {@code LogSanitizer}:
 *   <ul>
 *     <li>{@code RequestLoggingContext.runWithTrace(String traceId, String userId, Runnable task)}:
 *       <ul>
 *         <li>Ném {@link IllegalArgumentException} nếu {@code traceId == null || traceId.isBlank() || task == null}.</li>
 *         <li>Lưu lại toàn bộ snapshot {@code MDC.getCopyOfContextMap()} trước khi chạy.</li>
 *         <li>Đặt {@code "traceId"} (đã {@code LogSanitizer.sanitizeForLog}) và nếu {@code userId != null && !userId.isBlank()}
 *             thì đặt thêm {@code "userId"} (đã sanitize) vào {@link MDC}.</li>
 *         <li>Chạy {@code task.run()} và trong {@code finally} khôi phục chính xác snapshot {@code MDC} ban đầu
 *             (nếu snapshot ban đầu là {@code null} thì gọi {@code MDC.clear()}, ngược lại gọi {@code MDC.setContextMap(previous)}).</li>
 *       </ul>
 *     </li>
 *     <li>{@code RequestLoggingContext.wrapWithMdc(Runnable task)}:
 *       <ul>
 *         <li>Ném {@link IllegalArgumentException} nếu {@code task == null}.</li>
 *         <li>Chụp {@code captured = MDC.getCopyOfContextMap()} tại thread gọi, trả về {@link Runnable} mà khi thực thi trên worker thread sẽ
 *             lưu context hiện tại của worker, nạp {@code captured} (hoặc {@code MDC.clear()} nếu {@code captured == null}),
 *             chạy {@code task.run()}, rồi khôi phục lại context cũ của worker trong {@code finally}.</li>
 *       </ul>
 *     </li>
 *     <li>{@code LogSanitizer.sanitizeForLog(String raw)}:
 *       <ul>
 *         <li>Nếu {@code raw == null}, trả về {@code ""}.</li>
 *         <li>Thay mọi {@code '\r'}, {@code '\n'}, {@code '\t'} bằng dấu cách {@code ' '}.</li>
 *       </ul>
 *     </li>
 *     <li>{@code LogSanitizer.redactSensitiveHeaders(Map<String, String> headers)}:
 *       <ul>
 *         <li>Ném {@link IllegalArgumentException} nếu {@code headers == null}.</li>
 *         <li>Trả về {@code Map<String, String>} giữ thứ tự duyệt: nếu tên header (lowercase) thuộc tập
 *             {@code authorization}, {@code cookie}, {@code set-cookie}, {@code x-api-key}, {@code x-auth-token}
 *             thì thay giá trị bằng {@code "[REDACTED]"}; các header khác gọi {@code sanitizeForLog(value)}.</li>
 *       </ul>
 *     </li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*} dùng Logback {@code ListAppender} thật.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Những dữ liệu nào không bao giờ được phép xuất hiện ở dạng thô trong log ứng dụng?
 *   Kiểm chứng: chạy {@code q05_sensitiveDataPolicyCheck} và viết {@code ANSWER Q5}.
 */
public final class Ex01_Slf4jMdcAndRedaction {

    private Ex01_Slf4jMdcAndRedaction() {
    }

    static final Logger LOG = LoggerFactory.getLogger(Ex01_Slf4jMdcAndRedaction.class);

    // Q1 — Quên dọn MDC trong finally có làm traceId rò rỉ sang request tiếp theo trên cùng worker thread không?
    static final Boolean Q1_MISSING_MDC_CLEANUP_LEAKS_TO_NEXT_REQUEST = true; // SOLUTION-VALUE

    // Q2 — `log.debug("Payload: " + obj)` có nối chuỗi và gọi toString() trước khi SLF4J kiểm tra log level không?
    static final Boolean Q2_CONCAT_EVALUATES_BEFORE_LEVEL_CHECK = true; // SOLUTION-VALUE

    /** Quản lý vòng đời {@link MDC} theo scope request và truyền context sang thread con. */
    public static final class RequestLoggingContext {

        private RequestLoggingContext() {
        }

        public static void runWithTrace(String traceId, String userId, Runnable task) {
            // SOLUTION-BEGIN throw Q4
            if (traceId == null || traceId.isBlank() || task == null) {
                throw new IllegalArgumentException("traceId và task không được null hoặc rỗng.");
            }
            Map<String, String> previous = MDC.getCopyOfContextMap();
            try {
                MDC.put("traceId", LogSanitizer.sanitizeForLog(traceId.strip()));
                if (userId != null && !userId.isBlank()) {
                    MDC.put("userId", LogSanitizer.sanitizeForLog(userId.strip()));
                }
                LOG.info("request_started");
                task.run();
            } finally {
                restoreMdc(previous);
            }
            // SOLUTION-END
        }

        public static Runnable wrapWithMdc(Runnable task) {
            // SOLUTION-BEGIN throw Q4
            if (task == null) {
                throw new IllegalArgumentException("task không được null.");
            }
            Map<String, String> captured = MDC.getCopyOfContextMap();
            return () -> {
                Map<String, String> workerPrevious = MDC.getCopyOfContextMap();
                try {
                    restoreMdc(captured);
                    task.run();
                } finally {
                    restoreMdc(workerPrevious);
                }
            };
            // SOLUTION-END
        }

        private static void restoreMdc(Map<String, String> snapshot) {
            if (snapshot == null) {
                MDC.clear();
            } else {
                MDC.setContextMap(snapshot);
            }
        }
    }

    /** Làm sạch đầu vào khỏi CRLF log injection và che giấu các header chứa credential/token. */
    public static final class LogSanitizer {

        private static final Set<String> SENSITIVE_HEADER_NAMES = Set.of(
                "authorization",
                "cookie",
                "set-cookie",
                "x-api-key",
                "x-auth-token");

        private LogSanitizer() {
        }

        public static String sanitizeForLog(String raw) {
            // SOLUTION-BEGIN throw Q4
            if (raw == null) {
                return "";
            }
            return raw.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
            // SOLUTION-END
        }

        public static Map<String, String> redactSensitiveHeaders(Map<String, String> headers) {
            // SOLUTION-BEGIN throw Q4
            if (headers == null) {
                throw new IllegalArgumentException("headers không được null.");
            }
            Map<String, String> result = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                String key = entry.getKey();
                if (key == null) {
                    continue;
                }
                String lower = key.toLowerCase(Locale.ROOT);
                if (SENSITIVE_HEADER_NAMES.contains(lower)) {
                    result.put(key, "[REDACTED]");
                } else {
                    result.put(key, sanitizeForLog(entry.getValue()));
                }
            }
            return Map.copyOf(result);
            // SOLUTION-END
        }
    }

    /** Kiểm tra cấu trúc một bản ghi key=value có trường trace chuẩn hay không. */
    static boolean hasStructuredCorrelationFields(Map<String, String> mdcSnapshot) {
        // SOLUTION-BEGIN throw Q3
        return mdcSnapshot != null
                && mdcSnapshot.containsKey("traceId")
                && !mdcSnapshot.get("traceId").isBlank();
        // SOLUTION-END
    }

    /** Kiểm tra chính sách cấm ghi raw token/PII vào log. */
    static boolean isSafeToLogRaw(String fieldName) {
        // SOLUTION-BEGIN throw Q5
        if (fieldName == null || fieldName.isBlank()) {
            return false;
        }
        String lower = fieldName.toLowerCase(Locale.ROOT);
        return !lower.contains("password")
                && !lower.contains("token")
                && !lower.contains("secret")
                && !lower.contains("card");
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * MDC của SLF4J lưu map theo ThreadLocal trên mỗi worker thread. Trong mô hình thread pool,
 * thread được tái sử dụng cho request tiếp theo; nếu quên xóa MDC trong finally, log của request sau
 * sẽ bị gắn nhầm traceId/userId cũ của request trước.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Phép cộng chuỗi "Payload: " + obj được Java tính giá trị trước khi gọi method log.debug(...),
 * nghĩa là vẫn cấp phát StringBuilder và gọi obj.toString() ngay cả khi level DEBUG đang tắt.
 * Parameterized logging log.debug("Payload: {}", obj) chỉ format chuỗi nếu DEBUG thực sự được bật.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Structured logging (JSON hoặc key=value nhất quán) giúp hệ thống thu thập log (Loki/ELK)
 * đánh index và lọc chính xác theo traceId, status, userId hoặc errorCode thay vì dùng regex
 * dễ đoán sai trong văn bản tự do nhiều dòng dễ bị vỡ khi có stack trace.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Tuyệt đối không ghi password, JWT/OAuth token, API key, cookie phiên, mã PIN/OTP, số thẻ thanh toán (PCI)
 * hoặc dữ liệu định danh nhạy cảm (CCCD, hộ chiếu) ở dạng thô ra log.
 * SOLUTION-END
 */
