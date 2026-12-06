package phase03.d18_singleton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.lang.reflect.Constructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d18_singleton.Ex01_EnumSingletonAndState.EnumAppConfig;
import phase03.d18_singleton.Ex01_EnumSingletonAndState.GlobalFeatureFlags;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_EnumSingletonAndStateTest {

    private static final String HINT_Q1 =
            "Singleton đảm bảo duy nhất một instance dùng chung trong JVM.";
    private static final String HINT_Q2 =
            "Test A bật cờ trên INSTANCE mà không reset sẽ làm Test B đọc thấy true dù Test B không bật.";
    private static final String HINT_Q3 =
            "Không thay được bằng fake qua constructor và dễ dính test order pollution.";
    private static final String HINT_Q4 =
            "Hai thread đồng thời có thể cùng thấy instance == null nếu không đồng bộ.";
    private static final String HINT_Q7 =
            "java.lang.reflect.Constructor.newInstance chặn kiểu enum bằng IllegalArgumentException.";

    @AfterEach
    void cleanupSingletons() {
        GlobalFeatureFlags.INSTANCE.reset();
        // Chỉ dọn EnumAppConfig khi không ném TODO Q7 ở test skeleton nếu cần, hoặc test tự reset
    }

    @Test
    @DisplayName("Q1 dự đoán: Singleton giải quyết vấn đề gì")
    void q01_prediction() {
        assertPrediction("Q1_SINGLETON_PROBLEM",
                Ex01_EnumSingletonAndState.Problem.SINGLE_SHARED_INSTANCE,
                Ex01_EnumSingletonAndState.Q1_SINGLETON_PROBLEM, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: Singleton là global state gây test order pollution")
    void q02_prediction() {
        assertPrediction("Q2_SINGLETON_GLOBAL_STATE", true,
                Ex01_EnumSingletonAndState.Q2_SINGLETON_GLOBAL_STATE, HINT_Q2);

        // Mô phỏng Test A bật cờ rồi quên reset trước khi Test B chạy:
        GlobalFeatureFlags.INSTANCE.enable("beta-checkout");
        boolean leakedToTestB = GlobalFeatureFlags.INSTANCE.isEnabled("beta-checkout");
        assertTrue(leakedToTestB);
        assertPrediction("Q2_TEST_B_POLLUTED_WHEN_TEST_A_FORGETS_RESET", leakedToTestB,
                Ex01_EnumSingletonAndState.Q2_TEST_B_POLLUTED_WHEN_TEST_A_FORGETS_RESET, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: Singleton gây khó testing")
    void q03_prediction() {
        assertPrediction("Q3_SINGLETON_TESTING_PAIN", true,
                Ex01_EnumSingletonAndState.Q3_SINGLETON_TESTING_PAIN, HINT_Q3);
    }

    @Test
    @DisplayName("Q4 dự đoán: lazy singleton không đồng bộ không thread-safe")
    void q04_prediction() {
        assertPrediction("Q4_SINGLETON_THREAD_SAFE", false,
                Ex01_EnumSingletonAndState.Q4_SINGLETON_THREAD_SAFE, HINT_Q4);
    }

    @Test
    @DisplayName("Q7: Enum singleton duy nhất và chặn tạo instance mới qua reflection")
    void q07_enumSingletonResistsReflectionAndKeepsSingleInstance() throws Exception {
        Constructor<?>[] constructors = EnumAppConfig.class.getDeclaredConstructors();
        Constructor<?> ctor = constructors[0];
        ctor.setAccessible(true);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ctor.newInstance("HACKED", 1));
        assertPrediction("Q7_REFLECTION_EXCEPTION_SIMPLE_NAME", ex.getClass().getSimpleName(),
                Ex01_EnumSingletonAndState.Q7_REFLECTION_EXCEPTION_SIMPLE_NAME, HINT_Q7);

        assertSame(EnumAppConfig.INSTANCE, EnumAppConfig.valueOf("INSTANCE"));
        assertEquals(1, EnumAppConfig.values().length);
        EnumAppConfig.INSTANCE.put("env", "prod");
        assertEquals("prod", EnumAppConfig.INSTANCE.get("env"));
        EnumAppConfig.INSTANCE.reset();
    }

    @Test
    @DisplayName("Q7: EnumAppConfig put, get và reset dùng chung an toàn")
    void q07_sharedConfigThreadSafePutGetReset() {
        EnumAppConfig.INSTANCE.reset();
        EnumAppConfig.INSTANCE.put("region", "ap-southeast-1");
        EnumAppConfig.INSTANCE.put("region", "us-east-1");
        assertEquals("us-east-1", EnumAppConfig.INSTANCE.get("region"));
        assertThrows(NullPointerException.class, () -> EnumAppConfig.INSTANCE.put(null, "v"));
        assertThrows(NullPointerException.class, () -> EnumAppConfig.INSTANCE.put("k", null));

        EnumAppConfig.INSTANCE.reset();
        assertNull(EnumAppConfig.INSTANCE.get("region"));
    }
}
