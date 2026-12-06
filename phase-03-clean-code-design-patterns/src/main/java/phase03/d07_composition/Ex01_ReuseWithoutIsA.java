package phase03.d07_composition;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Composition — Bài 1: dùng lại hành vi không cần is-a (bẫy kế thừa dễ vỡ)
 * <p>
 * Nguồn: 03-clean-code-design-patterns.md, mục 7 (Composition vs Inheritance), câu 1–4.
 * Cần làm trước: d06_di.
 * Cách làm: làm lần lượt từng câu; chạy test trong Ex01_ReuseWithoutIsATest
 * bằng nút ▶ cạnh tên test (Ctrl+Shift+F10). Câu trước xanh mới sang câu sau.
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] Khi nào inheritance phù hợp?
 *   Bắt đầu   : điền hằng số {@code Q1_INHERITANCE_FIT} bằng một giá trị của {@code Fit}
 *               (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_prediction}.
 *   Hoàn thành khi: test {@code q01_prediction} xanh và {@code ANSWER Q1} nêu rõ quan hệ
 *               {@code is-a} thật và thay thế được base type (LSP).
 * <p>
 * Q2 [DỰ ĐOÁN + CODE] Vì sao kế thừa để dùng lại code dễ vỡ, còn composition thì an toàn hơn?
 *   Bắt đầu   : đọc {@code BaseStringList} và {@code BrokenCountingList} (mô phỏng bẫy kinh điển
 *               Effective Java Item 18: {@code addAll} cộng {@code items.size()} rồi gọi
 *               {@code super.addAll(items)}, trong khi {@code super.addAll} lại lặp gọi
 *               {@code this.add} cho từng phần tử — giống {@code AbstractCollection.addAll} của JDK).
 *               Điền hằng số {@code Q2_BROKEN_LIST_ADD_ALL_COUNT} (thay {@code null}) cho kết quả
 *               {@code broken.addCount()} sau khi gọi {@code broken.addAll(List.of("a", "b", "c"))}.
 *               Sau đó cài {@code ComposedCountingList} dùng composition bọc {@code List<String>}.
 *   Kiểm chứng: chạy các test {@code q02_*}.
 *   Code      : {@code ComposedCountingList.add(item)} ném {@code IllegalArgumentException} nếu
 *               {@code item == null}; thêm vào {@code backing}, tăng {@code addCount} lên 1 và trả
 *               về {@code true}. {@code addAll(items)} ném {@code IllegalArgumentException} nếu
 *               {@code items == null} hoặc có phần tử {@code null}; thêm tất cả vào {@code backing},
 *               tăng {@code addCount} thêm {@code items.size()}, và trả về {@code !items.isEmpty()}.
 *   Hoàn thành khi: mọi test {@code q02_*} xanh và viết xong khối {@code ANSWER Q2}.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] "is-a" và "has-a" khác nhau thế nào?
 *   Bắt đầu   : điền hằng số {@code Q3_RUNTIME_SWAP_REQUIRES_HAS_A} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_prediction}.
 *   Hoàn thành khi: test {@code q03_prediction} xanh và viết xong khối {@code ANSWER Q3}.
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Vì sao deep inheritance hierarchy khó bảo trì?
 *   Bắt đầu   : điền hằng số {@code Q4_DEEP_HIERARCHY_PAIN} bằng một giá trị của {@code Pain}
 *               (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_prediction}.
 *   Hoàn thành khi: test {@code q04_prediction} xanh và viết xong khối {@code ANSWER Q4}.
 */
public class Ex01_ReuseWithoutIsA {

    /** Khi inheritance phù hợp. */
    public enum Fit {
        TRULY_IS_A,
        REUSE_CODE,
        SHORTER_CLASS
    }

    /** Vì sao hierarchy sâu khó bảo trì. */
    public enum Pain {
        SLOWER_RUNTIME,
        BEHAVIOR_SPREAD_ACROSS_LEVELS,
        MORE_FILES
    }

    /**
     * Cho sẵn: lớp cha giả lập hành vi của {@code AbstractCollection.addAll} trong JDK:
     * {@code addAll} duyệt từng phần tử và gọi {@code this.add(item)}.
     */
    public static class BaseStringList {

        private final List<String> elements = new ArrayList<>();

        public boolean add(String item) {
            return elements.add(item);
        }

        public boolean addAll(Collection<String> items) {
            boolean modified = false;
            for (String item : items) {
                if (add(item)) {
                    modified = true;
                }
            }
            return modified;
        }

        public List<String> items() {
            return List.copyOf(elements);
        }
    }

    /**
     * Cho sẵn (phản ví dụ): phụ thuộc vào chi tiết cài đặt bên trong của {@code BaseStringList.addAll}.
     * Cả {@code addAll} lẫn {@code add} đều cộng vào {@code addCount} nên bị đếm trùng.
     */
    public static final class BrokenCountingList extends BaseStringList {

        private int addCount;

        @Override
        public boolean add(String item) {
            addCount++;
            return super.add(item);
        }

        @Override
        public boolean addAll(Collection<String> items) {
            addCount += items.size();
            return super.addAll(items);
        }

        public int addCount() {
            return addCount;
        }
    }

    /**
     * Giải pháp composition: giữ một {@code List<String>} bên trong thay vì {@code extends}.
     *
     * <p>Hợp đồng:
     * <ul>
     *   <li>Constructor {@code ComposedCountingList(List<String> backing)} ném
     *       {@code IllegalArgumentException} nếu {@code backing == null}.</li>
     *   <li>{@code add(item)} ném {@code IllegalArgumentException} nếu {@code item == null};
     *       ngược lại thêm vào {@code backing}, tăng {@code addCount} thêm 1, trả về {@code true}.</li>
     *   <li>{@code addAll(items)} ném {@code IllegalArgumentException} nếu {@code items == null}
     *       hoặc có bất kỳ phần tử nào {@code null}; ngược lại thêm tất cả vào {@code backing},
     *       tăng {@code addCount} thêm {@code items.size()}, trả về {@code !items.isEmpty()}.</li>
     *   <li>{@code addCount()} trả về tổng số phần tử đã thêm thành công.</li>
     *   <li>{@code items()} trả về bản sao bất biến của {@code backing}.</li>
     * </ul>
     */
    public static final class ComposedCountingList {

        private final List<String> backing;
        private int addCount;

        public ComposedCountingList() {
            this(new ArrayList<>());
        }

        public ComposedCountingList(List<String> backing) {
            if (backing == null) {
                throw new IllegalArgumentException("Backing list không được null.");
            }
            this.backing = backing;
        }

        public boolean add(String item) {
            throw new UnsupportedOperationException("TODO Q2");
        }

        public boolean addAll(Collection<String> items) {
            throw new UnsupportedOperationException("TODO Q2");
        }

        public int addCount() {
            return addCount;
        }

        public List<String> items() {
            return List.copyOf(backing);
        }
    }

    // Q1 — inheritance phù hợp khi nào.
    static final Fit Q1_INHERITANCE_FIT = null;

    // Q2 — broken.addAll(List.of("a", "b", "c")) xong thì broken.addCount() bằng bao nhiêu?
    static final Integer Q2_BROKEN_LIST_ADD_ALL_COUNT = null;

    // Q3 — Chỉ has-a (composition) mới thay được phần phụ thuộc bên trong lúc runtime mà không đổi class của object?
    static final Boolean Q3_RUNTIME_SWAP_REQUIRES_HAS_A = null;

    // Q4 — hierarchy sâu khó bảo trì vì sao.
    static final Pain Q4_DEEP_HIERARCHY_PAIN = null;
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */
