package phase03.d05_dip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d05_dip.Ex02_RepositoryLayer.InMemoryOrderRepository;
import phase03.d05_dip.Ex02_RepositoryLayer.Layer;
import phase03.d05_dip.Ex02_RepositoryLayer.Order;
import phase03.d05_dip.Ex02_RepositoryLayer.OrderCancellationService;
import phase03.d05_dip.Ex02_RepositoryLayer.OrderRepository;
import phase03.d05_dip.Ex02_RepositoryLayer.OrderStatus;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex02_RepositoryLayerTest {

    private static final String HINT_Q4 =
            "Interface repository thuộc domain/application; adapter DB ở infrastructure phụ thuộc vào nó.";
    private static final String HINT_Q5 =
            "Không phải lúc nào 1 implementation cũng cần interface: chỉ cần ở I/O boundary hoặc khi có biến thể thật.";

    @Test
    @DisplayName("Q4 dự đoán: Repository interface thuộc layer DOMAIN_OR_APPLICATION")
    void q04_repositoryLayer_prediction() {
        assertPrediction("Q4_REPOSITORY_INTERFACE_LAYER", Layer.DOMAIN_OR_APPLICATION,
                Ex02_RepositoryLayer.Q4_REPOSITORY_INTERFACE_LAYER, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: một implementation không phải lúc nào cũng cần interface")
    void q05_singleImplementation_prediction() {
        assertPrediction("Q5_ONE_IMPL_ALWAYS_NEEDS_INTERFACE", false,
                Ex02_RepositoryLayer.Q5_ONE_IMPL_ALWAYS_NEEDS_INTERFACE, HINT_Q5);
    }

    @Test
    @DisplayName("Q6: InMemoryOrderRepository hỗ trợ save, findById và findByCustomer")
    void q06_inMemoryRepository_saveAndQueries() {
        InMemoryOrderRepository repo = new InMemoryOrderRepository();
        Order o1 = new Order("o-1", "alice", 1_000, OrderStatus.CREATED);
        Order o2 = new Order("o-2", "bob", 2_000, OrderStatus.PAID);
        Order o3 = new Order("o-3", "alice", 3_000, OrderStatus.SHIPPED);

        repo.save(o1);
        repo.save(o2);
        repo.save(o3);

        assertEquals(Optional.of(o2), repo.findById("o-2"));
        assertTrue(repo.findById("missing").isEmpty());
        assertEquals(List.of(o1, o3), repo.findByCustomer("alice"));

        assertThrows(IllegalArgumentException.class, () -> repo.save(null));
        assertThrows(IllegalArgumentException.class, () -> repo.findById(" "));
        assertThrows(IllegalArgumentException.class, () -> repo.findByCustomer(""));
    }

    @Test
    @DisplayName("Q6: OrderCancellationService huỷ đơn CREATED/PAID thành CANCELLED và idempotent")
    void q06_cancelOrder_updatesStatus() {
        InMemoryOrderRepository repo = new InMemoryOrderRepository();
        repo.save(new Order("o-1", "alice", 1_000, OrderStatus.PAID));
        OrderCancellationService service = new OrderCancellationService(repo);

        Order cancelled = service.cancelOrder("o-1");
        assertEquals(OrderStatus.CANCELLED, cancelled.status());
        assertEquals(OrderStatus.CANCELLED, repo.findById("o-1").orElseThrow().status());

        Order idempotent = service.cancelOrder("o-1");
        assertEquals(OrderStatus.CANCELLED, idempotent.status());

        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder("missing"));
        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(" "));
    }

    @Test
    @DisplayName("Q6: OrderCancellationService chặn huỷ đơn SHIPPED và lan truyền lỗi lưu trữ giả lập")
    void q06_cancelOrder_rejectsShippedAndSimulatesStorageFailure() {
        InMemoryOrderRepository repo = new InMemoryOrderRepository();
        repo.save(new Order("o-1", "alice", 1_000, OrderStatus.CREATED));
        repo.save(new Order("o-shipped", "alice", 2_000, OrderStatus.SHIPPED));
        OrderCancellationService service = new OrderCancellationService(repo);

        assertEquals(OrderStatus.CANCELLED, service.cancelOrder("o-1").status());
        assertThrows(IllegalStateException.class, () -> service.cancelOrder("o-shipped"));

        OrderRepository failingSaveRepo = new OrderRepository() {
            @Override
            public void save(Order order) {
                throw new RuntimeException("DB timeout");
            }

            @Override
            public Optional<Order> findById(String id) {
                return Optional.of(new Order(id, "alice", 1_000, OrderStatus.CREATED));
            }

            @Override
            public List<Order> findByCustomer(String customerId) {
                return List.of();
            }
        };
        OrderCancellationService failureService = new OrderCancellationService(failingSaveRepo);
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> failureService.cancelOrder("o-fail"));
        assertEquals("DB timeout", ex.getMessage());
    }
}
