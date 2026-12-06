package phase05.d17_capstone;

import java.net.URI;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import phase05.d17_capstone.CapstoneFailures.Conflict;
import phase05.d17_capstone.CapstoneFailures.InvalidOrder;
import phase05.d17_capstone.CapstoneFailures.InvalidPage;
import phase05.d17_capstone.CapstoneFailures.NotFound;

/**
 * <h2>B6 — Error contract RFC 9457 ({@code ProblemDetail}) ở MVC boundary</h2>
 * <p>Mọi lỗi nghiệp vụ/MVC do {@code @RestControllerAdvice} xử lý đều trả {@code application/problem+json}
 * với {@code type = urn:phase05:capstone:<status>} và thông điệp cố định, tuyệt đối không rò rỉ
 * SQL, stack trace, tên bảng hay secret. Lỗi 401/403 ở Security filter chain do
 * {@link CapstoneSecurity} xử lý riêng.</p>
 *
 * <h3>Bảng ánh xạ lỗi</h3>
 * <ul>
 *   <li>{@code handleExceptionInternal} (JSON sai cú pháp 400, 415 Unsupported Media Type,
 *       type mismatch, lỗi constructor DTO): giữ nguyên HTTP status, gắn {@code ProblemDetail}
 *       với {@code detail = "Request is invalid."} (4xx) hoặc {@code "Request could not be completed."} (5xx).</li>
 *   <li>{@code InvalidOrder}, {@code InvalidPage} -&gt; {@code 400 Bad Request}
 *       ({@code urn:phase05:capstone:400}, {@code "Request is invalid."}).</li>
 *   <li>{@code NotFound} -&gt; {@code 404 Not Found}
 *       ({@code urn:phase05:capstone:404}, {@code "Resource not found."}).</li>
 *   <li>{@code Conflict} -&gt; {@code 409 Conflict}
 *       ({@code urn:phase05:capstone:409}, {@code "Resource state conflicts with this request."}).</li>
 *   <li>{@code DataAccessException} -&gt; {@code 500 Internal Server Error}
 *       ({@code urn:phase05:capstone:500}, {@code "Request could not be completed."}).</li>
 *   <li>Các {@code RuntimeException} JDK không liên quan (ví dụ {@code IllegalStateException},
 *       {@code IllegalArgumentException}) không bị bắt tại đây để tránh biến lỗi server thành 400/409.</li>
 * </ul>
 */
@RestControllerAdvice
public class CapstoneErrors extends ResponseEntityExceptionHandler {
    /** Standard MVC failures (malformed JSON, 415, type mismatch, record ctor) keep status, drop internal detail. */
    @Override protected ResponseEntity<Object> handleExceptionInternal(Exception failure, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // SOLUTION-BEGIN throw B6
        return super.handleExceptionInternal(failure, problem(status, status.is4xxClientError()
                ? "Request is invalid." : "Request could not be completed."), headers, status, request);
        // SOLUTION-END
    }
    @ExceptionHandler({InvalidOrder.class, InvalidPage.class}) public ProblemDetail invalid(RuntimeException failure) {
        // SOLUTION-BEGIN throw B6
        return problem(HttpStatus.BAD_REQUEST, "Request is invalid.");
        // SOLUTION-END
    }
    @ExceptionHandler(NotFound.class) public ProblemDetail missing(NotFound failure) {
        // SOLUTION-BEGIN throw B6
        return problem(HttpStatus.NOT_FOUND, "Resource not found.");
        // SOLUTION-END
    }
    @ExceptionHandler(Conflict.class) public ProblemDetail conflict(Conflict failure) {
        // SOLUTION-BEGIN throw B6
        return problem(HttpStatus.CONFLICT, "Resource state conflicts with this request.");
        // SOLUTION-END
    }
    @ExceptionHandler(DataAccessException.class) public ProblemDetail database(DataAccessException failure) {
        // SOLUTION-BEGIN throw B6
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Request could not be completed.");
        // SOLUTION-END
    }
    private static ProblemDetail problem(HttpStatusCode status, String detail) {
        // SOLUTION-BEGIN throw B6
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setType(URI.create("urn:phase05:capstone:" + status.value()));
        return body;
        // SOLUTION-END
    }
}
