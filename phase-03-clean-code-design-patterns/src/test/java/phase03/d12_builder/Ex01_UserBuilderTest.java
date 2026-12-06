package phase03.d12_builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase03.support.Predictions.assertPrediction;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d12_builder.Ex01_UserBuilder.Difference;
import phase03.d12_builder.Ex01_UserBuilder.Location;
import phase03.d12_builder.Ex01_UserBuilder.User;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_UserBuilderTest {

    private static final String HINT_Q1 =
            "Tham số thứ 2 của TelescopingAccount(name, email, role) là email, nên nhận nhầm \"Alice\".";
    private static final String HINT_Q2 =
            "Builder ráp field của một lớp; Factory chọn lớp nào trong nhiều lớp.";
    private static final String HINT_Q3 =
            "Tách pha ráp ở Builder để User có mọi field final và List.copyOf bất biến.";
    private static final String HINT_Q4 =
            "Với 2 field bắt buộc như EmailAddress, constructor/record ngắn hơn nhiều so với Builder.";
    private static final String HINT_Q5 =
            "Mọi đường tạo đối tượng đều đi qua constructor của User nên đó là chốt cuối bắt buộc.";

    @Test
    @DisplayName("Q1 dự đoán: telescoping constructor dễ đảo nhầm 2 tham số String")
    void q01_prediction() {
        assertPrediction("Q1_SWAPPED_EMAIL_FIELD",
                Ex01_UserBuilder.Q1_BUGGY_CALL.email(),
                Ex01_UserBuilder.Q1_SWAPPED_EMAIL_FIELD, HINT_Q1);
    }

    @Test
    @DisplayName("Q2 dự đoán: Builder khác Factory thế nào")
    void q02_prediction() {
        assertPrediction("Q2_BUILDER_VS_FACTORY",
                Difference.BUILDER_ASSEMBLES_FIELDS_FACTORY_CHOOSES_CLASS,
                Ex01_UserBuilder.Q2_BUILDER_VS_FACTORY, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: Builder giúp tạo object immutable")
    void q03_prediction() {
        assertPrediction("Q3_IMMUTABLE", true, Ex01_UserBuilder.Q3_IMMUTABLE, HINT_Q3);
    }

    @Test
    @DisplayName("Q3: build tạo User với mọi field final và giá trị mặc định đúng contract")
    void q03_buildCreatesImmutableUserWithOptionalDefaults() {
        User minimal = User.builder()
                .name("Alice")
                .email("alice@example.com")
                .build();
        assertEquals("Alice", minimal.name());
        assertEquals("alice@example.com", minimal.email());
        assertEquals(0, minimal.age());
        assertEquals(List.of(), minimal.roles());

        User full = User.builder()
                .name("Bob")
                .email("bob@example.com")
                .age(30)
                .addRole("USER")
                .addRole("ADMIN")
                .build();
        assertEquals("Bob", full.name());
        assertEquals(30, full.age());
        assertEquals(List.of("USER", "ADMIN"), full.roles());

        for (Field field : User.class.getDeclaredFields()) {
            if (!field.isSynthetic() && !Modifier.isStatic(field.getModifiers())) {
                assertTrue(Modifier.isFinal(field.getModifiers()),
                        "Field " + field.getName() + " phải là final.");
            }
        }
    }

    @Test
    @DisplayName("Q3: sửa list ngoài hoặc tái sử dụng builder sau build() không làm đổi User đã tạo")
    void q03_defensiveCopyAndBuilderReuseDoNotMutateBuiltUser() {
        List<String> externalRoles = new ArrayList<>(List.of("USER"));
        User.Builder builder = User.builder()
                .name("Alice")
                .email("alice@example.com")
                .roles(externalRoles);

        User first = builder.build();
        externalRoles.add("HACKER");
        builder.name("Bob").age(40).addRole("ADMIN");
        User second = builder.build();

        assertEquals("Alice", first.name());
        assertEquals(0, first.age());
        assertEquals(List.of("USER"), first.roles());
        assertThrows(UnsupportedOperationException.class, () -> first.roles().add("INJECT"));

        assertEquals("Bob", second.name());
        assertEquals(40, second.age());
        assertEquals(List.of("USER", "ADMIN"), second.roles());
    }

    @Test
    @DisplayName("Q4 dự đoán: class 2 field không đáng dùng Builder")
    void q04_prediction() {
        assertPrediction("Q4_TWO_FIELD_CLASS_NEEDS_BUILDER", false,
                Ex01_UserBuilder.Q4_TWO_FIELD_CLASS_NEEDS_BUILDER, HINT_Q4);
    }

    @Test
    @DisplayName("Q5 dự đoán: validation chốt cuối nằm ở constructor")
    void q05_prediction() {
        assertPrediction("Q5_VALIDATION_LOCATION", Location.OBJECT_CONSTRUCTOR,
                Ex01_UserBuilder.Q5_VALIDATION_LOCATION, HINT_Q5);
    }

    @Test
    @DisplayName("Q5: User constructor từ chối name trống, email thiếu @, age âm và role trống")
    void q05_buildRejectsInvalidFields() {
        User valid = User.builder().name("Alice").email("alice@example.com").age(20).build();
        assertEquals("Alice", valid.name());

        assertThrows(IllegalArgumentException.class,
                () -> User.builder().name(" ").email("bob@ex.com").build());
        assertThrows(IllegalArgumentException.class,
                () -> User.builder().name("Bob").email("bob").build());
        assertThrows(IllegalArgumentException.class,
                () -> User.builder().name("Bob").email("bob@ex.com").age(-1).build());
        assertThrows(IllegalArgumentException.class,
                () -> User.builder().name("Bob").email("bob@ex.com").addRole(" ").build());
        assertThrows(IllegalArgumentException.class,
                () -> User.builder().roles(null));
    }
}
