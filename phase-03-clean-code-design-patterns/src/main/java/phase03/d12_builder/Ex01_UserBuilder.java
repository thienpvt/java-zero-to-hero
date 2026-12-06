package phase03.d12_builder;

import java.util.ArrayList;
import java.util.List;

/**
 * Builder — Bài 1: lắp ráp đối tượng bất biến {@code User} và đối chiếu telescoping constructor.
 *
 * <p>Nguồn: {@code 03-clean-code-design-patterns.md}, mục 12 (Builder Pattern), câu 1–5.
 * Cần làm trước: {@code d11_factory}.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_UserBuilderTest}
 * bằng nút ▶ (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * <p>─────────────────────────────────────────────────────────────────────
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Builder giải quyết telescoping constructor thế nào?
 *   Bắt đầu   : đọc {@code TelescopingAccount(String name, String email, String role)} và lời gọi
 *               lỗi {@code new TelescopingAccount("alice@ex.com", "Alice", "USER")} bên dưới — hai
 *               tham số cùng kiểu {@code String} bị đảo vị trí mà trình biên dịch không hề báo lỗi.
 *               Điền {@code Q1_SWAPPED_EMAIL_FIELD} bằng giá trị thực tế của {@code buggy.email()}.
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q1} nêu rõ đặt tên bước gọi thay vì nhớ thứ tự.
 *
 * <p>
 * Q2 [DỰ ĐOÁN] Builder và Factory khác nhau ở đâu?
 *   Bắt đầu   : đối chiếu {@code User.builder()} (ráp nhiều field của một class đã biết) với
 *               {@code SimpleProviderFactory.create} ở {@code d11_factory} (chọn một lớp trong
 *               nhiều implementation); điền {@code Q2_BUILDER_VS_FACTORY}.
 *   Kiểm chứng: chạy {@code q02_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q2} phân biệt chọn lớp vs lắp ráp tham số.
 *
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Builder có giúp object immutable không?
 *   Bắt đầu   : điền {@code Q3_IMMUTABLE} (thay {@code null}).
 *   Code      : cài đặt các fluent setter của {@code User.Builder} và {@code build()}:
 *               <ul>
 *                 <li>{@code age} mặc định là {@code 0}; {@code roles} mặc định rỗng.</li>
 *                 <li>{@code name(String name)}, {@code email(String email)}, {@code age(int age)}:
 *                     gán field tương ứng trong builder và trả về {@code this}.</li>
 *                 <li>{@code roles(List<String> roles)}: nếu {@code roles == null} ném
 *                     {@code IllegalArgumentException}; ngược lại sao chép nội dung vào danh sách
 *                     nội bộ của builder (không giữ tham chiếu list ngoài) và trả {@code this}.</li>
 *                 <li>{@code addRole(String role)}: thêm {@code role} vào danh sách nội bộ của
 *                     builder và trả {@code this}.</li>
 *                 <li>{@code build()}: gọi {@code new User(name, email, age, roles)} để trả về
 *                     instance {@code User} bất biến (sửa builder hoặc sửa list ngoài sau khi
 *                     {@code build()} không được làm thay đổi {@code User} đã tạo).</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q03_*}.
 *   Hoàn thành khi: mọi test {@code q03_*} xanh (bao gồm defensive copy & tái sử dụng builder)
 *               và {@code ANSWER Q3} giải thích tách quá trình ráp khả biến khỏi object bất biến.
 *
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Builder có đáng dùng với object chỉ có hai field không?
 *   Bắt đầu   : đọc record hai field {@code EmailAddress(String localPart, String domain)} bên dưới;
 *               điền {@code Q4_TWO_FIELD_CLASS_NEEDS_BUILDER} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test xanh và {@code ANSWER Q4} nêu chi phí boilerplate vượt quá lợi ích khi
 *               ít field và không có tham số tùy chọn.
 *
 * <p>
 * Q5 [DỰ ĐOÁN + CODE] Validation nên xảy ra ở builder hay object constructor?
 *   Bắt đầu   : điền {@code Q5_VALIDATION_LOCATION} bằng một giá trị của {@code Location}.
 *   Code      : hoàn thành phần kiểm tra bất biến (invariants) trong constructor {@code private User(...)}:
 *               <ul>
 *                 <li>{@code name == null || name.isBlank()} → ném {@code IllegalArgumentException}.</li>
 *                 <li>{@code email == null || email.isBlank() || !email.contains("@")} → ném
 *                     {@code IllegalArgumentException}.</li>
 *                 <li>{@code age < 0} → ném {@code IllegalArgumentException}.</li>
 *                 <li>{@code roles}: nếu {@code null} dùng {@code List.of()}; nếu có bất kỳ phần tử
 *                     nào {@code null} hoặc {@code isBlank()} → ném {@code IllegalArgumentException};
 *                     ngược lại lưu bản sao bất biến bằng {@code List.copyOf(roles)}.</li>
 *               </ul>
 *   Kiểm chứng: chạy {@code q05_*}.
 *   Hoàn thành khi: mọi test {@code q05_*} xanh và {@code ANSWER Q5} nêu rõ constructor là chốt
 *               bảo vệ cuối cùng, còn builder có thể kiểm sớm để báo lỗi tại chỗ gọi.
 */
public class Ex01_UserBuilder {

    /** Ví dụ cho Q1: telescoping constructor với nhiều String liền kề rất dễ truyền nhầm thứ tự. */
    public record TelescopingAccount(String name, String email, String role) {
    }

    /** Ví dụ đối chiếu cho Q4: record chỉ hai field bắt buộc, dựng bằng {@code new} là tối giản nhất. */
    public record EmailAddress(String localPart, String domain) {

        public EmailAddress {
            if (localPart == null || localPart.isBlank() || domain == null || domain.isBlank()) {
                throw new IllegalArgumentException("localPart và domain không được trống.");
            }
        }
    }

    /** Builder khác Factory ở đâu. */
    public enum Difference {
        SAME_THING,
        BUILDER_ASSEMBLES_FIELDS_FACTORY_CHOOSES_CLASS,
        BUILDER_IS_ALWAYS_FASTER
    }

    /** Chốt kiểm tra dữ liệu bắt buộc phải có. */
    public enum Location {
        BUILDER_ONLY,
        OBJECT_CONSTRUCTOR,
        NOWHERE
    }

    /** Lời gọi nhầm vị trí hai String trong constructor: new TelescopingAccount("alice@ex.com", "Alice", "USER"). */
    static final TelescopingAccount Q1_BUGGY_CALL =
            new TelescopingAccount("alice@ex.com", "Alice", "USER");

    // Q1 — giá trị Q1_BUGGY_CALL.email() thực tế là gì.
    static final String Q1_SWAPPED_EMAIL_FIELD = "Alice"; // SOLUTION-VALUE

    // Q2 — Builder khác Factory ở đâu.
    static final Difference Q2_BUILDER_VS_FACTORY = Difference.BUILDER_ASSEMBLES_FIELDS_FACTORY_CHOOSES_CLASS; // SOLUTION-VALUE

    // Q3 — Builder có giúp tạo object bất biến (immutable) không.
    static final Boolean Q3_IMMUTABLE = true; // SOLUTION-VALUE

    // Q4 — đối tượng chỉ có 2 field bắt buộc (như EmailAddress) có đáng dùng Builder không.
    static final Boolean Q4_TWO_FIELD_CLASS_NEEDS_BUILDER = false; // SOLUTION-VALUE

    // Q5 — đâu là chốt cuối bắt buộc cho validation để không đường tạo nào lọt qua được.
    static final Location Q5_VALIDATION_LOCATION = Location.OBJECT_CONSTRUCTOR; // SOLUTION-VALUE

    /** Đối tượng bất biến: mọi field đều {@code private final}, constructor {@code private}. */
    public static final class User {

        private final String name;
        private final String email;
        private final int age;
        private final List<String> roles;

        private User(String name, String email, int age, List<String> roles) {
            // SOLUTION-BEGIN throw Q5
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Tên không được trống.");
            }
            if (email == null || email.isBlank() || !email.contains("@")) {
                throw new IllegalArgumentException("Email không hợp lệ: " + email);
            }
            if (age < 0) {
                throw new IllegalArgumentException("Tuổi không được âm: " + age);
            }
            List<String> copiedRoles;
            if (roles == null) {
                copiedRoles = List.of();
            } else {
                for (String role : roles) {
                    if (role == null || role.isBlank()) {
                        throw new IllegalArgumentException("Role không được trống.");
                    }
                }
                copiedRoles = List.copyOf(roles);
            }
            this.name = name;
            this.email = email;
            this.age = age;
            this.roles = copiedRoles;
            // SOLUTION-END
        }

        public String name() {
            return name;
        }

        public String email() {
            return email;
        }

        public int age() {
            return age;
        }

        public List<String> roles() {
            return roles;
        }

        public static Builder builder() {
            return new Builder();
        }

        /** Builder khả biến trong lúc lắp ráp, trả ra {@code User} bất biến khi gọi {@code build()}. */
        public static final class Builder {

            private String name;
            private String email;
            private int age;
            private List<String> roles = new ArrayList<>();

            public Builder name(String name) {
                // SOLUTION-BEGIN throw Q3
                this.name = name;
                return this;
                // SOLUTION-END
            }

            public Builder email(String email) {
                // SOLUTION-BEGIN throw Q3
                this.email = email;
                return this;
                // SOLUTION-END
            }

            public Builder age(int age) {
                // SOLUTION-BEGIN throw Q3
                this.age = age;
                return this;
                // SOLUTION-END
            }

            public Builder roles(List<String> roles) {
                // SOLUTION-BEGIN throw Q3
                if (roles == null) {
                    throw new IllegalArgumentException("roles không được null.");
                }
                this.roles = new ArrayList<>(roles);
                return this;
                // SOLUTION-END
            }

            public Builder addRole(String role) {
                // SOLUTION-BEGIN throw Q3
                this.roles.add(role);
                return this;
                // SOLUTION-END
            }

            public User build() {
                // SOLUTION-BEGIN throw Q3
                return new User(name, email, age, roles);
                // SOLUTION-END
            }
        }
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Telescoping constructor buộc caller nhớ vị trí nhiều tham số, đặc biệt nguy hiểm khi nhiều
 * tham số cùng kiểu String như (name, email, role) — đảo chỗ vẫn compile bình thường như ví dụ
 * TelescopingAccount khiến email nhận giá trị "Alice". Builder đặt tên tường minh cho từng bước
 * (.name(...).email(...)) và cho phép bỏ qua tham số tùy chọn mà không cần nhiều constructor overload.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Builder lắp ráp nhiều field (đặc biệt các field tùy chọn) cho một class đã biết trước.
 * Factory quyết định khởi tạo lớp cụ thể nào trong nhiều lớp cùng một interface/supertype.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Có. Builder tách pha lắp ráp khả biến (có thể gọi setter theo nhiều bước) khỏi sản phẩm cuối
 * cùng User có mọi field private final, không có setter và giữ bản sao bất biến List.copyOf(roles).
 * Nhờ defensive copy, cả việc sửa list truyền vào lẫn tái sử dụng builder sau build() đều không
 * làm thay đổi User đã tạo.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Không đáng. Với đối tượng chỉ 2 field bắt buộc như EmailAddress(localPart, domain), dùng
 * Java record hoặc constructor 2 tham số vừa ngắn vừa đủ rõ; thêm Builder chỉ tăng gấp đôi số
 * dòng code mà không giải quyết vấn đề tùy chọn nào.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Constructor của đối tượng (User) là chốt bảo vệ bắt buộc để đảm bảo mọi instance hợp lệ bất
 * kể được dựng bằng cách nào (kể cả reflection/package access). Builder có thể kiểm sớm ở từng
 * setter để báo lỗi ngay tại dòng gọi sai, nhưng không được bỏ qua kiểm tra ở constructor.
 * SOLUTION-END
 */
