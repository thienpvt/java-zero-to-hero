package phase05.d04_mvc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;
import static phase05.support.Predictions.assertPrediction;

@WebMvcTest(Ex01_RequestPipeline.OrderController.class)
@AutoConfigureMockMvc(addFilters = false)
@ContextConfiguration(classes = Ex01_RequestPipeline.MvcConfiguration.class)
@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_RequestPipelineTest {

    private static final String HINT_Q1 =
            "Filter bọc ngoài DispatcherServlet; preHandle chạy sau mapping, afterCompletion luôn chạy kể cả khi @RequestBody parse lỗi 400.";
    private static final String HINT_Q4 =
            "Jackson deserialization thất bại tại HttpMessageConverter trước khi controller gọi OrderService.";

    @Autowired MockMvc mvc;
    @MockitoBean Ex01_RequestPipeline.OrderService service;

    @Test
    @DisplayName("Q1 dự đoán + code: Filter bao ngoài DispatcherServlet, Interceptor chạy quanh handler kể cả khi JSON lỗi")
    void q01_pipelineTraceOnMalformedJson() throws Exception {
        List<String> trace = new ArrayList<>();
        MockMvc standalone = standaloneSetup(Ex01_RequestPipeline.controller(req -> "ok"))
                .addFilter(new Ex01_RequestPipeline.TracingFilter(trace))
                .addInterceptors(new Ex01_RequestPipeline.TracingInterceptor(trace))
                .build();

        standalone.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest());

        assertPrediction("Q1_PIPELINE_TRACE_ON_MALFORMED_JSON", trace,
                Ex01_RequestPipeline.Q1_PIPELINE_TRACE_ON_MALFORMED_JSON, HINT_Q1);
    }

    @Test
    @DisplayName("B04: request DTO được deserialize rồi gọi service và trả JSON 200 OK")
    void b04_validJsonReachesServiceAndReturnsJson() throws Exception {
        when(service.place(any())).thenReturn("accepted");

        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"order-1\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"result\":\"accepted\"}"));
        verify(service).place(new Ex01_RequestPipeline.CreateOrderRequest("order-1"));
    }

    @Test
    @DisplayName("B04: JSON sai cú pháp bị từ chối 400 trước service")
    void b04_malformedJsonFailsBeforeServiceCall() throws Exception {
        when(service.place(any())).thenReturn("accepted");
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"control\"}"))
                .andExpect(status().isOk());
        clearInvocations(service);

        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        verify(service, never()).place(any());
    }

    @Test
    @DisplayName("B04: media type không hỗ trợ bị từ chối 415 trước service")
    void b04_unsupportedMediaTypeFailsBeforeServiceCall() throws Exception {
        when(service.place(any())).thenReturn("accepted");
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"control\"}"))
                .andExpect(status().isOk());
        clearInvocations(service);

        mvc.perform(post("/api/orders").contentType(MediaType.TEXT_PLAIN).content("order-1"))
                .andExpect(status().isUnsupportedMediaType());
        verify(service, never()).place(any());
    }

    @Test
    @DisplayName("Q4 dự đoán: service không được gọi khi deserialization/binding lỗi")
    void q04_serviceNotCalledOnBindingError() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        MockMvc standalone = standaloneSetup(Ex01_RequestPipeline.controller(req -> {
            calls.incrementAndGet();
            return "accepted";
        })).build();

        standalone.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"control\"}"))
                .andExpect(status().isOk());
        calls.set(0);

        standalone.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());

        assertPrediction("Q4_SERVICE_CALLED_ON_BINDING_ERROR", calls.get() > 0,
                Ex01_RequestPipeline.Q4_SERVICE_CALLED_ON_BINDING_ERROR, HINT_Q4);
    }
}
