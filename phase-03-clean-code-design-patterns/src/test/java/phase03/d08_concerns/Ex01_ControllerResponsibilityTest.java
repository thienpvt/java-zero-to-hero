package phase03.d08_concerns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_ControllerResponsibilityTest {

    private static final String HINT_Q1 =
            "Controller chỉ dịch giao thức HTTP sang lời gọi nghiệp vụ và đóng gói response.";
    private static final String HINT_Q3 =
            "Repository chỉ lưu/đọc dữ liệu; gửi email là side effect ngoài phạm vi lưu trữ.";

    @Test
    @DisplayName("Q1 dự đoán: controller chịu trách nhiệm gì")
    void q01_prediction() {
        assertPrediction("Q1_CONTROLLER_RESPONSIBILITY",
                Ex01_ControllerResponsibility.Duty.TRANSLATE_HTTP_TO_BUSINESS_CALL,
                Ex01_ControllerResponsibility.Q1_CONTROLLER_RESPONSIBILITY, HINT_Q1);
    }

    @Test
    @DisplayName("Q3 dự đoán: repository có nên gửi email và tác dụng phụ bất ngờ khi setup")
    void q03_prediction() {
        assertPrediction("Q3_REPOSITORY_SENDS_EMAIL", false,
                Ex01_ControllerResponsibility.Q3_REPOSITORY_SENDS_EMAIL, HINT_Q3);

        Ex01_ControllerResponsibility.EmailSendingRepository badRepo =
                new Ex01_ControllerResponsibility.EmailSendingRepository();
        badRepo.save("o-1", 1_000);
        assertPrediction("Q3_BAD_REPO_SURPRISE_EMAILS", badRepo.sentEmails().size(),
                Ex01_ControllerResponsibility.Q3_BAD_REPO_SURPRISE_EMAILS,
                "EmailSendingRepository.save tự chèn thêm 1 email vào sentEmails.");
    }

    @Test
    @DisplayName("Q5: request hợp lệ trả 200 và service chạy được không cần HTTP")
    void q05_okResponseAndDirectServiceTest() {
        Ex01_ControllerResponsibility.InMemoryOrderRepository repo =
                new Ex01_ControllerResponsibility.InMemoryOrderRepository();
        Ex01_ControllerResponsibility.OrderApplicationService service =
                new Ex01_ControllerResponsibility.OrderApplicationService(repo);
        Ex01_ControllerResponsibility.OrderController controller =
                new Ex01_ControllerResponsibility.OrderController(service);

        Ex01_ControllerResponsibility.HttpResponse response =
                controller.handle(new Ex01_ControllerResponsibility.HttpRequest("/orders", "o-1:500:3"));
        assertEquals(new Ex01_ControllerResponsibility.HttpResponse(200, "created:o-1:1500"), response);
        assertEquals(1_500L, repo.totalOf("o-1"));

        long directTotal = service.placeOrder("o-2", 400, 2);
        assertEquals(800L, directTotal);
    }

    @Test
    @DisplayName("Q5: lỗi đầu vào trả 400, lỗi trùng đơn trả 409")
    void q05_maps400And409() {
        Ex01_ControllerResponsibility.OrderController controller =
                new Ex01_ControllerResponsibility.OrderController(
                        new Ex01_ControllerResponsibility.OrderApplicationService(
                                new Ex01_ControllerResponsibility.InMemoryOrderRepository()));

        Ex01_ControllerResponsibility.HttpResponse ok =
                controller.handle(new Ex01_ControllerResponsibility.HttpRequest("/orders", "o-1:100:2"));
        assertEquals(200, ok.status());

        Ex01_ControllerResponsibility.HttpResponse conflict =
                controller.handle(new Ex01_ControllerResponsibility.HttpRequest("/orders", "o-1:100:2"));
        assertEquals(409, conflict.status());
        assertTrue(conflict.body().startsWith("conflict:"));

        Ex01_ControllerResponsibility.HttpResponse empty =
                controller.handle(new Ex01_ControllerResponsibility.HttpRequest("/orders", " "));
        assertEquals(new Ex01_ControllerResponsibility.HttpResponse(400, "invalid:empty body"), empty);

        Ex01_ControllerResponsibility.HttpResponse badFormat =
                controller.handle(new Ex01_ControllerResponsibility.HttpRequest("/orders", "o-2:100"));
        assertEquals(new Ex01_ControllerResponsibility.HttpResponse(400, "invalid:expected orderId:unitCents:qty"),
                badFormat);

        Ex01_ControllerResponsibility.HttpResponse badNumber =
                controller.handle(new Ex01_ControllerResponsibility.HttpRequest("/orders", "o-2:abc:1"));
        assertEquals(new Ex01_ControllerResponsibility.HttpResponse(400, "invalid:bad number"), badNumber);

        Ex01_ControllerResponsibility.HttpResponse badBusinessArg =
                controller.handle(new Ex01_ControllerResponsibility.HttpRequest("/orders", "o-2:100:0"));
        assertEquals(400, badBusinessArg.status());
        assertTrue(badBusinessArg.body().startsWith("invalid:"));
    }
}
