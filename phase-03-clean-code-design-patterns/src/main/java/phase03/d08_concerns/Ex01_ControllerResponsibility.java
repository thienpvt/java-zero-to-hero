package phase03.d08_concerns;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Separation of Concerns — Bài 1: trách nhiệm của Controller và Repository
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 8 (Separation of Concerns), câu 1, 3, 5.
 * Cần làm trước: d07_composition.
 * Cách làm: làm lần lượt từng câu; chạy test trong Ex01_ControllerResponsibilityTest
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Controller nên chịu trách nhiệm gì?
 *   Bắt đầu   : điền hằng số {@code Q1_CONTROLLER_RESPONSIBILITY} bằng một giá trị của
 *               {@code Duty} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test {@code q01_prediction} xanh và viết xong khối {@code ANSWER Q1}.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Repository có nên gửi email không?
 *   Bắt đầu   : đọc {@code EmailSendingRepository} bên dưới (tác dụng phụ gửi email ngay khi
 *               gọi {@code save}); điền {@code Q3_REPOSITORY_SENDS_EMAIL} (thay {@code null})
 *               và {@code Q3_BAD_REPO_SURPRISE_EMAILS} (số email bất ngờ sinh ra sau một lần
 *               dựng fixture {@code repo.save("o-1", 1_000)}).
 *   Kiểm chứng: chạy các test {@code q03_*}.
 *   Hoàn thành khi: mọi test {@code q03_*} xanh và viết xong khối {@code ANSWER Q3}.
 * <p>
 * Q5 [CODE + TỰ TRẢ LỜI] Separation of Concerns giúp testability thế nào?
 *   Bắt đầu   : đọc {@code OrderApplicationService} và cài {@code OrderController.handle(HttpRequest)}.
 *               Controller chỉ đọc/tách body HTTP, ủy quyền cho {@code OrderApplicationService},
 *               và ánh xạ kết quả/lỗi sang {@code HttpResponse}.
 *   Kiểm chứng: chạy các test {@code q05_*}.
 *   Code      :
 *               <ul>
 *                 <li>Định dạng {@code request.body()} hợp lệ: {@code "<orderId>:<unitCents>:<qty>"}
 *                     (3 phần ngăn cách bởi {@code :}, có thể có khoảng trắng quanh mỗi phần).</li>
 *                 <li>Nếu {@code request == null || request.body() == null || request.body().isBlank()}:
 *                     trả về {@code HttpResponse(400, "invalid:empty body")}.</li>
 *                 <li>Nếu không đủ đúng 3 phần: trả về
 *                     {@code HttpResponse(400, "invalid:expected orderId:unitCents:qty")}.</li>
 *                 <li>Nếu {@code unitCents} hoặc {@code qty} không parse được thành số: trả về
 *                     {@code HttpResponse(400, "invalid:bad number")}.</li>
 *                 <li>Gọi {@code service.placeOrder(orderId, unitCents, qty)}:
 *                     <ul>
 *                       <li>Thành công -&gt; {@code HttpResponse(200, "created:" + orderId + ":" + totalCents)}.</li>
 *                       <li>{@code IllegalArgumentException e} -&gt; {@code HttpResponse(400, "invalid:" + e.getMessage())}.</li>
 *                       <li>{@code IllegalStateException e} -&gt; {@code HttpResponse(409, "conflict:" + e.getMessage())}.</li>
 *                     </ul>
 *                 </li>
 *               </ul>
 *   Hoàn thành khi: mọi test {@code q05_*} xanh và viết xong khối {@code ANSWER Q5}.
 */
public class Ex01_ControllerResponsibility {

    /** Trách nhiệm của controller. */
    public enum Duty {
        CALCULATE_PRICE,
        TRANSLATE_HTTP_TO_BUSINESS_CALL,
        PERSIST_AND_EMAIL
    }

    public record HttpRequest(String path, String body) {
    }

    public record HttpResponse(int status, String body) {
    }

    /** Cổng lưu trữ đơn hàng. */
    public interface OrderRepository {

        boolean exists(String orderId);

        void save(String orderId, long totalCents);
    }

    /** Cho sẵn: repository thuần chỉ lưu/đọc trong bộ nhớ, không gây tác dụng phụ ngoài. */
    public static final class InMemoryOrderRepository implements OrderRepository {

        private final Map<String, Long> stored = new HashMap<>();

        @Override
        public boolean exists(String orderId) {
            return stored.containsKey(orderId);
        }

        @Override
        public void save(String orderId, long totalCents) {
            stored.put(orderId, totalCents);
        }

        public Long totalOf(String orderId) {
            return stored.get(orderId);
        }
    }

    /**
     * Cho sẵn (phản ví dụ cho Q3): repository trộn việc gửi email vào {@code save(...)}.
     * Mọi test gọi {@code save(...)} để dựng dữ liệu mẫu đều vô tình bắn email.
     */
    public static final class EmailSendingRepository implements OrderRepository {

        private final Map<String, Long> stored = new HashMap<>();
        private final List<String> sentEmails = new ArrayList<>();

        @Override
        public boolean exists(String orderId) {
            return stored.containsKey(orderId);
        }

        @Override
        public void save(String orderId, long totalCents) {
            stored.put(orderId, totalCents);
            sentEmails.add("email:order-created:" + orderId);
        }

        public List<String> sentEmails() {
            return List.copyOf(sentEmails);
        }
    }

    /**
     * Cho sẵn: tầng ứng dụng thuần không biết HTTP; có thể unit test trực tiếp không cần web server.
     *
     * <p>Hợp đồng {@code placeOrder(orderId, unitCents, qty)}:
     * <ul>
     *   <li>Ném {@code IllegalArgumentException} nếu {@code orderId == null || orderId.isBlank()},
     *       {@code unitCents < 0}, hoặc {@code qty <= 0}.</li>
     *   <li>Ném {@code IllegalStateException} nếu {@code repository.exists(orderId)} là {@code true}.</li>
     *   <li>Lưu {@code totalCents = unitCents * qty} vào {@code repository} và trả về {@code totalCents}.</li>
     * </ul>
     */
    public static final class OrderApplicationService {

        private final OrderRepository repository;

        public OrderApplicationService(OrderRepository repository) {
            if (repository == null) {
                throw new IllegalArgumentException("Repository không được null.");
            }
            this.repository = repository;
        }

        public long placeOrder(String orderId, long unitCents, int qty) {
            if (orderId == null || orderId.isBlank()) {
                throw new IllegalArgumentException("OrderId không được rỗng.");
            }
            if (unitCents < 0) {
                throw new IllegalArgumentException("Đơn giá không được âm.");
            }
            if (qty <= 0) {
                throw new IllegalArgumentException("Số lượng phải dương.");
            }
            if (repository.exists(orderId)) {
                throw new IllegalStateException("Đơn hàng đã tồn tại: " + orderId);
            }
            long totalCents = unitCents * qty;
            repository.save(orderId, totalCents);
            return totalCents;
        }
    }

    /** Controller biên HTTP: chỉ dịch HTTP sang lời gọi service và ánh xạ response/status code. */
    public static final class OrderController {

        private final OrderApplicationService service;

        public OrderController(OrderApplicationService service) {
            if (service == null) {
                throw new IllegalArgumentException("Service không được null.");
            }
            this.service = service;
        }

        public HttpResponse handle(HttpRequest request) {
            // SOLUTION-BEGIN throw Q5
            if (request == null || request.body() == null || request.body().isBlank()) {
                return new HttpResponse(400, "invalid:empty body");
            }
            String[] parts = request.body().split(":", -1);
            if (parts.length != 3) {
                return new HttpResponse(400, "invalid:expected orderId:unitCents:qty");
            }
            String orderId = parts[0].strip();
            long unitCents;
            int qty;
            try {
                unitCents = Long.parseLong(parts[1].strip());
                qty = Integer.parseInt(parts[2].strip());
            } catch (NumberFormatException badNumber) {
                return new HttpResponse(400, "invalid:bad number");
            }
            try {
                long totalCents = service.placeOrder(orderId, unitCents, qty);
                return new HttpResponse(200, "created:" + orderId + ":" + totalCents);
            } catch (IllegalArgumentException invalid) {
                return new HttpResponse(400, "invalid:" + invalid.getMessage());
            } catch (IllegalStateException conflict) {
                return new HttpResponse(409, "conflict:" + conflict.getMessage());
            }
            // SOLUTION-END
        }
    }

    // Q1 — controller chịu trách nhiệm gì.
    static final Duty Q1_CONTROLLER_RESPONSIBILITY = Duty.TRANSLATE_HTTP_TO_BUSINESS_CALL; // SOLUTION-VALUE

    // Q3 — repository có nên gửi email không.
    static final Boolean Q3_REPOSITORY_SENDS_EMAIL = false; // SOLUTION-VALUE

    // Q3 — sau một lần gọi EmailSendingRepository.save("o-1", 1_000), có bao nhiêu email bất ngờ phát sinh?
    static final Integer Q3_BAD_REPO_SURPRISE_EMAILS = 1; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Controller chịu trách nhiệm ở biên giao thức HTTP: đọc/parse request DTO, ủy quyền xử lý
 * nghiệp vụ cho application/service layer, và ánh xạ kết quả hoặc exception sang status code
 * và response body phù hợp (như 200, 400, 409). Controller không nên chứa business rule.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Không. Repository chỉ chịu trách nhiệm lưu và truy xuất dữ liệu.
 * Gửi email là tác dụng phụ tới hệ thống ngoài thuộc tầng ứng dụng hoặc notification riêng.
 * Khi trộn vào repository (như EmailSendingRepository), ngay cả bước chuẩn bị dữ liệu trong test
 * cũng kích hoạt side effect không mong muốn.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Khi tách biệt các mối quan tâm, OrderApplicationService không phụ thuộc HttpRequest hay
 * HttpResponse nên test nghiệp vụ gọi trực tiếp bằng dữ liệu Java thuần. Ngược lại, test của
 * OrderController chỉ kiểm tra phần parse body và ánh xạ status code (200/400/409).
 * Mỗi tầng có lý do hỏng riêng và test độc lập rất nhanh.
 * SOLUTION-END
 */
