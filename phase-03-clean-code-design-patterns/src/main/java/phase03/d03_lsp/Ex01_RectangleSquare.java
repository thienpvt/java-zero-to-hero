package phase03.d03_lsp;

import java.util.AbstractList;
import java.util.List;

/**
 * LSP — Bài 1: Rectangle/Square và Behavioral Contract
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 3 (Liskov Substitution Principle), câu 1–3.
 * Cần làm trước: d02_ocp.
 * Cách làm: làm lần lượt từng câu; chạy test trong {@code Ex01_RectangleSquareTest} bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [CODE + TỰ TRẢ LỜI] LSP khác inheritance syntax như thế nào?
 *   Bắt đầu   : so sánh {@code BrokenSquare extends MutableRectangle} (biên dịch hoàn toàn hợp lệ)
 *               với hai lớp độc lập {@code Rectangle} và {@code Square} cùng cài {@code Shape}.
 *               Cài đặt constructor validation và {@code areaMm2()} cho {@code Rectangle} và
 *               {@code Square}.
 *   Code      :
 *               - {@code Rectangle(int widthMm, int heightMm)}: ném {@code IllegalArgumentException}
 *                 nếu {@code widthMm <= 0} hoặc {@code heightMm <= 0}; {@code areaMm2()} trả
 *                 {@code (long) widthMm * heightMm}.
 *               - {@code Square(int sideMm)}: ném {@code IllegalArgumentException} nếu
 *                 {@code sideMm <= 0}; {@code areaMm2()} trả {@code (long) sideMm * sideMm}.
 *   Kiểm chứng: chạy {@code q01_immutableShapesPreserveContract}.
 *   Hoàn thành khi: test q01 xanh + viết xong khối ANSWER Q1 tách "extends biên dịch được" khỏi
 *               "giữ đúng behavioral contract với caller".
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Rectangle/Square problem thể hiện vấn đề gì?
 *   Bắt đầu   : đọc {@code MutableRectangle}, {@code BrokenSquare extends MutableRectangle}, và hàm
 *               {@code resizeWidthToFiveHeightToFour(MutableRectangle rect)} bên dưới.
 *               Caller kỳ vọng sau {@code setWidth(5)} và {@code setHeight(4)} thì diện tích là 20.
 *               Nếu truyền {@code new BrokenSquare(2)} vào hàm đó, giá trị thực tế trả về là bao
 *               nhiêu? Điền {@code Q2_ACTUAL_AREA_AFTER_RESIZE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q02_brokenSquareArea_prediction}.
 *   Hoàn thành khi: test q02 xanh + viết xong khối ANSWER Q2 giải thích vì sao
 *               {@code BrokenSquare} phá postcondition của {@code setWidth}/{@code setHeight}.
 * <p>
 * Q3 [DỰ ĐOÁN + TỰ TRẢ LỜI] Một subtype throw {@code UnsupportedOperationException} cho method của
 * parent có thể là dấu hiệu gì?
 *   Bắt đầu   : đọc {@code ReadOnlyListStub extends AbstractList<String>} và
 *               {@code appendItemAndReturnSize(List<String>, String)} bên dưới.
 *               Khi truyền {@code new ReadOnlyListStub()} vào {@code appendItemAndReturnSize}, hàm
 *               có ném {@code UnsupportedOperationException} không? Điền
 *               {@code Q3_READ_ONLY_LIST_THROWS_ON_ADD} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q03_readOnlyListStub_prediction}.
 *   Hoàn thành khi: test q03 xanh + viết xong khối ANSWER Q3 nêu nguyên nhân: hợp đồng của parent
 *               chứa thao tác ghi mà subtype không thể giữ.
 */
public class Ex01_RectangleSquare {

    /** Cho sẵn, không sửa: base class có invariant width và height độc lập. */
    public static class MutableRectangle {

        protected int width;
        protected int height;

        public MutableRectangle(int width, int height) {
            this.width = width;
            this.height = height;
        }

        public void setWidth(int width) {
            this.width = width;
        }

        public void setHeight(int height) {
            this.height = height;
        }

        public int area() {
            return width * height;
        }
    }

    /**
     * Cho sẵn, không sửa: biên dịch hợp lệ với {@code extends MutableRectangle}, nhưng phá vỡ kỳ vọng
     * của caller rằng đổi {@code width} không làm đổi {@code height}.
     */
    public static final class BrokenSquare extends MutableRectangle {

        public BrokenSquare(int side) {
            super(side, side);
        }

        @Override
        public void setWidth(int width) {
            this.width = width;
            this.height = width;
        }

        @Override
        public void setHeight(int height) {
            this.width = height;
            this.height = height;
        }
    }

    /** Caller giả định {@code width} và {@code height} độc lập nên kỳ vọng kết quả 5 * 4 = 20. */
    static int resizeWidthToFiveHeightToFour(MutableRectangle rect) {
        rect.setWidth(5);
        rect.setHeight(4);
        return rect.area();
    }

    /** List chỉ đọc kế thừa {@code AbstractList}: {@code add} ném {@code UnsupportedOperationException}. */
    static final class ReadOnlyListStub extends AbstractList<String> {

        private final List<String> backing = List.of("seed");

        @Override
        public String get(int index) {
            return backing.get(index);
        }

        @Override
        public int size() {
            return backing.size();
        }
    }

    static int appendItemAndReturnSize(List<String> list, String item) {
        list.add(item);
        return list.size();
    }

    /** Contract đúng: chỉ hứa diện tích bất biến, không ép hình vuông phải thừa kế hình chữ nhật. */
    public interface Shape {
        long areaMm2();
    }

    /** Hình chữ nhật bất biến, không chia sẻ hệ thống kế thừa với {@code Square}. */
    public static final class Rectangle implements Shape {

        private final int widthMm;
        private final int heightMm;

        public Rectangle(int widthMm, int heightMm) {
            // SOLUTION-BEGIN throw Q1
            if (widthMm <= 0 || heightMm <= 0) {
                throw new IllegalArgumentException("Chiều rộng và chiều cao phải > 0.");
            }
            this.widthMm = widthMm;
            this.heightMm = heightMm;
            // SOLUTION-END
        }

        @Override
        public long areaMm2() {
            // SOLUTION-BEGIN throw Q1
            return (long) widthMm * heightMm;
            // SOLUTION-END
        }
    }

    /** Hình vuông bất biến cài trực tiếp {@code Shape}. */
    public static final class Square implements Shape {

        private final int sideMm;

        public Square(int sideMm) {
            // SOLUTION-BEGIN throw Q1
            if (sideMm <= 0) {
                throw new IllegalArgumentException("Cạnh hình vuông phải > 0.");
            }
            this.sideMm = sideMm;
            // SOLUTION-END
        }

        @Override
        public long areaMm2() {
            // SOLUTION-BEGIN throw Q1
            return (long) sideMm * sideMm;
            // SOLUTION-END
        }
    }

    // Q2 — Kết quả thực tế khi gọi resizeWidthToFiveHeightToFour(new BrokenSquare(2)).
    static final Integer Q2_ACTUAL_AREA_AFTER_RESIZE = 16; // SOLUTION-VALUE

    // Q3 — appendItemAndReturnSize(new ReadOnlyListStub(), "x") có ném UnsupportedOperationException không?
    static final Boolean Q3_READ_ONLY_LIST_THROWS_ON_ADD = true; // SOLUTION-VALUE
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Inheritance syntax (từ khoá extends/implements) chỉ kiểm tra chữ ký lúc biên dịch. LSP kiểm tra
 * behavioral contract lúc chạy: mọi điều caller được phép giả định về base type (ví dụ setWidth không
 * đổi height) phải giữ nguyên ở subtype. Rectangle và Square cùng cài Shape bất biến sẽ giữ đúng LSP.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Rectangle/Square problem chỉ ra quan hệ hình học "is-a" không tự động thành quan hệ subtype trong
 * OOP khi object có mutable state. BrokenSquare tăng cường ràng buộc (width == height) làm hỏng
 * postcondition của MutableRectangle.setWidth/setHeight, khiến resizeWidthToFiveHeightToFour trả 16
 * thay vì 20.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Việc subtype ném UnsupportedOperationException là dấu hiệu parent type hoặc interface đã gộp những
 * capability không thuộc về mọi subtype (như List gộp đọc và ghi trong cùng một contract). Giải pháp
 * đúng là tách contract hẹp hơn (ví dụ chỉ đọc vs có thể thêm phần tử) thay vì kế thừa rồi từ chối.
 * SOLUTION-END
 */
