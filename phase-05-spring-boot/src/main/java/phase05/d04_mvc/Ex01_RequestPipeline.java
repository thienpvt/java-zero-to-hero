package phase05.d04_mvc;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * <h2>Chủ đề 4 — HTTP request pipeline và Spring MVC</h2>
 * <p>Nguồn: {@code 05-spring-boot.md}, §4 Spring MVC và vòng đời HTTP request, Q1–Q5 và B04.</p>
 * <p>Tiên quyết: servlet filter, MVC interceptor, JSON và constructor injection.</p>
 * <p>Test MVC tắt security filter riêng cho bài học pipeline, không chứng minh xác thực của capstone.</p>
 *
 * <p>
 * Q1 [DỰ ĐOÁN + CODE] Filter và Spring MVC interceptor khác vị trí trong request pipeline ra sao?
 *   Bắt đầu   : đọc {@code TracingFilter} (ghi {@code "filter:before"} và {@code "filter:after"})
 *               và {@code TracingInterceptor}; dự đoán thứ tự sự kiện trong {@code trace} khi client
 *               gửi JSON sai cú pháp {@code "{"} vào {@code Q1_PIPELINE_TRACE_ON_MALFORMED_JSON},
 *               rồi cài {@code TracingInterceptor.preHandle} ({@code "interceptor:pre"}, trả {@code true})
 *               và {@code afterCompletion} ({@code "interceptor:after"}).
 *   Kiểm chứng: chạy {@code q01_pipelineTraceOnMalformedJson}.
 *   Hoàn thành khi: test {@code q01_pipelineTraceOnMalformedJson} xanh và viết xong {@code ANSWER Q1}.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Deserialization khác serialization thế nào?
 *   Hoàn thành khi: viết xong {@code ANSWER Q2}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Vì sao controller không nên gọi {@code new} để khởi tạo dependency?
 *   Hoàn thành khi: viết xong {@code ANSWER Q3}.
 * <p>
 * Q4 [DỰ ĐOÁN] Binding lỗi có xảy ra trước khi service được gọi không?
 *   Bắt đầu   : dự đoán {@code OrderService.place} có được gọi khi client gửi JSON sai cú pháp {@code "{"}
 *               hay không vào {@code Q4_SERVICE_CALLED_ON_BINDING_ERROR} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_serviceNotCalledOnBindingError}.
 *   Hoàn thành khi: test xanh và viết xong {@code ANSWER Q4}.
 * <p>
 * Q5 [CODE] API nên trả gì khi client gửi JSON sai cú pháp hoặc media type không hỗ trợ?
 *   Bắt đầu   : hoàn thiện {@code OrderController.create} (B04) theo hợp đồng HTTP bên dưới.
 *   Kiểm chứng: chạy {@code b04_validJsonReachesServiceAndReturnsJson},
 *               {@code b04_malformedJsonFailsBeforeServiceCall}, và
 *               {@code b04_unsupportedMediaTypeFailsBeforeServiceCall}.
 *   Hoàn thành khi: toàn bộ test B04 xanh và viết xong {@code ANSWER Q5}.
 */
public final class Ex01_RequestPipeline {
    private Ex01_RequestPipeline() {}

    /** Q1 dự đoán: thứ tự dấu vết khi client gửi JSON hỏng {@code "{"} qua Filter + DispatcherServlet + Interceptor. */
    public static final List<String> Q1_PIPELINE_TRACE_ON_MALFORMED_JSON = List.of("filter:before", "interceptor:pre", "interceptor:after", "filter:after"); // SOLUTION-VALUE

    /** Q4 dự đoán: lỗi parse/binding JSON xảy ra ở MessageConverter trước khi handler gọi {@code OrderService}. */
    public static final Boolean Q4_SERVICE_CALLED_ON_BINDING_ERROR = false; // SOLUTION-VALUE

    public record CreateOrderRequest(String reference) {}

    public record CreateOrderResponse(String result) {}

    public interface OrderService {
        String place(CreateOrderRequest request);
    }

    /** Cho sẵn: Servlet filter bao quanh toàn bộ {@code DispatcherServlet}. */
    public static final class TracingFilter extends OncePerRequestFilter {
        private final List<String> trace;

        public TracingFilter(List<String> trace) {
            this.trace = Objects.requireNonNull(trace, "trace must not be null");
        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                throws ServletException, IOException {
            trace.add("filter:before");
            try {
                filterChain.doFilter(request, response);
            } finally {
                trace.add("filter:after");
            }
        }
    }

    /**
     * Q1: Spring MVC interceptor chạy sau handler mapping bên trong {@code DispatcherServlet}.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>{@code preHandle}: thêm {@code "interceptor:pre"} vào {@code trace} và trả về {@code true}.</li>
     *   <li>{@code afterCompletion}: thêm {@code "interceptor:after"} vào {@code trace} (chạy cả khi
     *       {@code @RequestBody} deserialization ném lỗi để thấy sự khác biệt với {@code postHandle}).</li>
     * </ul>
     */
    public static final class TracingInterceptor implements HandlerInterceptor {
        private final List<String> trace;

        public TracingInterceptor(List<String> trace) {
            this.trace = Objects.requireNonNull(trace, "trace must not be null");
        }

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            // SOLUTION-BEGIN throw Q1
            trace.add("interceptor:pre");
            return true;
            // SOLUTION-END
        }

        @Override
        public void afterCompletion(
                HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
            // SOLUTION-BEGIN throw Q1
            trace.add("interceptor:after");
            // SOLUTION-END
        }
    }

    /**
     * B04: REST controller điều phối HTTP {@code POST /api/orders}.
     *
     * <p>Hợp đồng HTTP & JSON:
     * <ul>
     *   <li>Endpoint: {@code POST /api/orders}, {@code consumes = application/json},
     *       {@code produces = application/json}.</li>
     *   <li>Request hợp lệ {@code {"reference":"..."}}: ủy quyền {@code service.place(request)} và trả
     *       {@code 200 OK} cùng body JSON {@code {"result":"<giá trị từ service>"}}.</li>
     *   <li>JSON sai cú pháp (ví dụ {@code "{"}): Spring MVC từ chối với {@code 400 Bad Request}
     *       trước khi vào {@code create} và không gọi {@code OrderService}.</li>
     *   <li>Media type không hỗ trợ (ví dụ {@code text/plain}): Spring MVC từ chối với
     *       {@code 415 Unsupported Media Type} trước khi gọi {@code OrderService}.</li>
     * </ul>
     */
    @RestController
    public static class OrderController {
        private final OrderService service;

        public OrderController(OrderService service) {
            this.service = Objects.requireNonNull(service, "service must not be null");
        }

        @PostMapping(path = "/api/orders", consumes = MediaType.APPLICATION_JSON_VALUE,
                produces = MediaType.APPLICATION_JSON_VALUE)
        public CreateOrderResponse create(@RequestBody CreateOrderRequest request) {
            // SOLUTION-BEGIN throw B04
            return new CreateOrderResponse(service.place(request));
            // SOLUTION-END
        }
    }

    @Configuration(proxyBeanMethods = false)
    public static class MvcConfiguration {
        @Bean
        @Lazy
        OrderController orderController(OrderService service) {
            return controller(service);
        }
    }

    public static OrderController controller(OrderService service) {
        return new OrderController(service);
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Filter nằm ngoài DispatcherServlet (Servlet container); HandlerInterceptor chạy bên trong DispatcherServlet sau handler mapping và trước/sau handler execution.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Deserialization chuyển JSON request thành DTO đầu vào qua HttpMessageConverter; serialization chuyển DTO đầu ra thành JSON response.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Gọi new trong controller làm cứng dependency vào implementation, bỏ qua DI container và làm mất seam để mock/fake khi test.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Có; HttpMessageConverter đọc và parse @RequestBody trước khi gọi method controller nên JSON lỗi không bao giờ chạm tới service.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * JSON sai cú pháp trả 400 Bad Request; media type không hỗ trợ trả 415 Unsupported Media Type và tuyệt đối không gọi service.
 * SOLUTION-END
 */
