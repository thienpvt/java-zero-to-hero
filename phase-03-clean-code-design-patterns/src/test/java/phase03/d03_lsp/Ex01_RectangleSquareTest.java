package phase03.d03_lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase03.support.Predictions.assertPrediction;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase03.d03_lsp.Ex01_RectangleSquare.BrokenSquare;
import phase03.d03_lsp.Ex01_RectangleSquare.MutableRectangle;
import phase03.d03_lsp.Ex01_RectangleSquare.ReadOnlyListStub;
import phase03.d03_lsp.Ex01_RectangleSquare.Rectangle;
import phase03.d03_lsp.Ex01_RectangleSquare.Shape;
import phase03.d03_lsp.Ex01_RectangleSquare.Square;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_RectangleSquareTest {

    private static final String HINT_Q2 =
            "BrokenSquare.setHeight(4) ghi đè cả width = 4 và height = 4 nên area() trả 4 * 4.";
    private static final String HINT_Q3 =
            "AbstractList.add mặc định ném UnsupportedOperationException nếu subclass không override.";

    @Test
    @DisplayName("Q1: Shape bất biến (Rectangle và Square) thoả hợp đồng areaMm2 và chặn kích thước <= 0")
    void q01_immutableShapesPreserveContract() {
        List<Shape> shapes = List.of(new Rectangle(5, 4), new Square(3));
        assertEquals(20L, shapes.get(0).areaMm2());
        assertEquals(9L, shapes.get(1).areaMm2());

        assertThrows(IllegalArgumentException.class, () -> new Rectangle(0, 4));
        assertThrows(IllegalArgumentException.class, () -> new Rectangle(5, -1));
        assertThrows(IllegalArgumentException.class, () -> new Square(0));
    }

    @Test
    @DisplayName("Q2 dự đoán: BrokenSquare bị đổi cả width khi setHeight nên diện tích thành 16")
    void q02_brokenSquareArea_prediction() {
        assertEquals(20, Ex01_RectangleSquare.resizeWidthToFiveHeightToFour(new MutableRectangle(2, 2)));
        int actualBrokenArea = Ex01_RectangleSquare.resizeWidthToFiveHeightToFour(new BrokenSquare(2));
        assertPrediction("Q2_ACTUAL_AREA_AFTER_RESIZE", actualBrokenArea,
                Ex01_RectangleSquare.Q2_ACTUAL_AREA_AFTER_RESIZE, HINT_Q2);
    }

    @Test
    @DisplayName("Q3 dự đoán: gọi add trên ReadOnlyListStub ném UnsupportedOperationException")
    void q03_readOnlyListStub_prediction() {
        boolean threw;
        try {
            Ex01_RectangleSquare.appendItemAndReturnSize(new ReadOnlyListStub(), "x");
            threw = false;
        } catch (UnsupportedOperationException ignored) {
            threw = true;
        }
        assertPrediction("Q3_READ_ONLY_LIST_THROWS_ON_ADD", threw,
                Ex01_RectangleSquare.Q3_READ_ONLY_LIST_THROWS_ON_ADD, HINT_Q3);
    }
}
