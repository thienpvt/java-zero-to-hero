package phase03.d06_di;

import java.util.ArrayList;
import java.util.List;
import phase03.d06_di.Ex01_InjectionStyles.Clock;

/**
 * DI — Bài 2: dependency graph và nối bằng Java thuần
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 6 (Dependency Injection), câu 5–7.
 * Cần làm trước: Ex01_InjectionStyles.
 * Cách làm: làm lần lượt từng câu; chạy test trong Ex02_GraphAndManualWiringTest
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q5 [DỰ ĐOÁN + TỰ TRẢ LỜI] Constructor có 12 dependencies cho thấy điều gì?
 *   Bắt đầu   : điền hằng số {@code Q5_TWELVE_DEPS_SIGNAL} bằng một giá trị của {@code Signal}
 *               (thay {@code null}).
 *   Kiểm chứng: chạy {@code q05_prediction}.
 *   Hoàn thành khi: test {@code q05_prediction} xanh và {@code ANSWER Q5} nêu class đang gộp
 *               nhiều trách nhiệm.
 * <p>
 * Q6 [DỰ ĐOÁN + TỰ TRẢ LỜI] DI container có phải điều kiện bắt buộc để áp dụng DI không?
 *   Bắt đầu   : điền hằng số {@code Q6_CONTAINER_REQUIRED} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q06_prediction}.
 *   Hoàn thành khi: test {@code q06_prediction} xanh và {@code ANSWER Q6} phân biệt DI
 *               với DI container.
 * <p>
 * Q7 [CODE + TỰ TRẢ LỜI] Có thể thực hiện DI bằng Java thuần không?
 *   Bắt đầu   : đọc {@code InMemoryAuditStore}, {@code ReportGenerator}, {@code ReportFacade};
 *               cài đặt composition root {@code AppWiring.assemble(Clock)} nối đồ thị 3 tầng
 *               ({@code InMemoryAuditStore} + {@code Clock} -&gt; {@code ReportGenerator} -&gt;
 *               {@code ReportFacade}) mà không dùng thư viện hay container nào.
 *   Kiểm chứng: chạy các test {@code q07_*}.
 *   Code      : {@code AppWiring.assemble(clock)} ném {@code IllegalArgumentException} nếu
 *               {@code clock == null}. Tạo một instance {@code InMemoryAuditStore} dùng chung cho
 *               cả {@code ReportGenerator(clock, store)} và {@code ReportFacade(generator, store)},
 *               rồi trả về {@code ReportFacade}.
 *   Hoàn thành khi: mọi test {@code q07_*} xanh và viết xong khối {@code ANSWER Q7}.
 */
public class Ex02_GraphAndManualWiring {

    /** Dấu hiệu khi constructor có 12 dependencies. */
    public enum Signal {
        FAST_STARTUP,
        MANY_RESPONSIBILITIES,
        STRONG_TYPING
    }

    /** Cổng ghi nhật ký kiểm toán. */
    public interface AuditStore {

        void record(String entry);

        List<String> entries();
    }

    /**
     * Cho sẵn: kho lưu audit trong bộ nhớ.
     * {@code record(entry)} ném {@code IllegalArgumentException} nếu {@code entry == null || entry.isBlank()}.
     */
    public static final class InMemoryAuditStore implements AuditStore {

        private final List<String> entries = new ArrayList<>();

        @Override
        public void record(String entry) {
            if (entry == null || entry.isBlank()) {
                throw new IllegalArgumentException("Audit entry không được rỗng.");
            }
            entries.add(entry);
        }

        @Override
        public List<String> entries() {
            return List.copyOf(entries);
        }
    }

    /**
     * Tầng 2 trong graph: tạo báo cáo dựa trên {@code Clock} và ghi dấu vào {@code AuditStore}.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Constructor ném {@code IllegalArgumentException} nếu {@code clock == null || auditStore == null}.</li>
     *   <li>{@code generate(title)} ném {@code IllegalArgumentException} nếu {@code title == null || title.isBlank()};
     *       ngược lại tạo chuỗi {@code report = title + "@" + clock.now()}, gọi
     *       {@code auditStore.record("generated:" + report)}, và trả về {@code report}.</li>
     * </ul>
     */
    public static final class ReportGenerator {

        private final Clock clock;
        private final AuditStore auditStore;

        public ReportGenerator(Clock clock, AuditStore auditStore) {
            if (clock == null || auditStore == null) {
                throw new IllegalArgumentException("Clock và AuditStore phải khác null.");
            }
            this.clock = clock;
            this.auditStore = auditStore;
        }

        public String generate(String title) {
            if (title == null || title.isBlank()) {
                throw new IllegalArgumentException("Title không được rỗng.");
            }
            String report = title + "@" + clock.now();
            auditStore.record("generated:" + report);
            return report;
        }
    }

    /**
     * Tầng 3 trong graph: điều phối phát hành báo cáo qua {@code ReportGenerator} và {@code AuditStore}.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Constructor ném {@code IllegalArgumentException} nếu {@code generator == null || auditStore == null}.</li>
     *   <li>{@code publish(title)} gọi {@code generator.generate(title)}, ghi thêm
     *       {@code auditStore.record("published:" + title)}, và trả về chuỗi báo cáo vừa tạo.</li>
     *   <li>{@code auditLog()} trả về bản sao bất biến các bản ghi hiện có trong {@code auditStore}.</li>
     * </ul>
     */
    public static final class ReportFacade {

        private final ReportGenerator generator;
        private final AuditStore auditStore;

        public ReportFacade(ReportGenerator generator, AuditStore auditStore) {
            if (generator == null || auditStore == null) {
                throw new IllegalArgumentException("ReportGenerator và AuditStore phải khác null.");
            }
            this.generator = generator;
            this.auditStore = auditStore;
        }

        public String publish(String title) {
            String report = generator.generate(title);
            auditStore.record("published:" + title);
            return report;
        }

        public List<String> auditLog() {
            return auditStore.entries();
        }
    }

    /** Composition root bằng Java thuần: nối đồ thị 3 tầng mà không cần DI container. */
    public static final class AppWiring {

        private AppWiring() {
        }

        /**
         * Dựng đồ thị {@code InMemoryAuditStore} + {@code Clock} -&gt; {@code ReportGenerator}
         * -&gt; {@code ReportFacade}, dùng chung một {@code InMemoryAuditStore}.
         *
         * @throws IllegalArgumentException nếu {@code clock == null}
         */
        public static ReportFacade assemble(Clock clock) {
            throw new UnsupportedOperationException("TODO Q7");
        }
    }

    // Q5 — constructor có 12 dependencies là dấu hiệu gì.
    static final Signal Q5_TWELVE_DEPS_SIGNAL = null;

    // Q6 — DI container có phải điều kiện bắt buộc để áp dụng DI không.
    static final Boolean Q6_CONTAINER_REQUIRED = null;
}

/* ANSWER Q5:
 *
 */

/* ANSWER Q6:
 *
 */

/* ANSWER Q7:
 *
 */
