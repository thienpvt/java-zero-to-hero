package phase09.d21_dsa_assessment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_AssessmentTest {

    @Test
    @DisplayName("B1 dự đoán: greedy phải/xuống bị kẹt trên snake maze 5x4 trong khi BFS đi 13 bước")
    void b01_greedyTrapVsBfsSnakeMazePrediction() {
        int[][] snakeMaze = {
                {1, 1, 1, 1},
                {0, 0, 0, 1},
                {1, 1, 1, 1},
                {1, 0, 0, 0},
                {1, 1, 1, 1}
        };
        int row = 0;
        int col = 0;
        int greedySteps = 0;
        while (row != 4 || col != 3) {
            if (col + 1 < 4 && snakeMaze[row][col + 1] == 1) {
                col++;
                greedySteps++;
            } else if (row + 1 < 5 && snakeMaze[row + 1][col] == 1) {
                row++;
                greedySteps++;
            } else {
                greedySteps = -1;
                break;
            }
        }
        assertPrediction("B1_GREEDY_RIGHT_DOWN_TRAP_STEPS",
                greedySteps, Ex01_Assessment.B1_GREEDY_RIGHT_DOWN_TRAP_STEPS,
                "Greedy chỉ đi phải/xuống tới (2,3) thì kẹt vì không thể rẽ trái.");
        assertPrediction("B1_BFS_SNAKE_MAZE_STEPS",
                13, Ex01_Assessment.B1_BFS_SNAKE_MAZE_STEPS,
                "BFS đi qua 13 cạnh: phải 3 -> xuống 2 -> trái 3 -> xuống 2 -> phải 3.");
    }

    @Test
    @DisplayName("B2 shortestPath: xử lý 1x1, lưới chữ S, điểm bị chặn và không tới được")
    void b02_shortestPathHandlesBoundariesAndValidInputs() {
        assertEquals(0, Ex01_Assessment.shortestPath(new int[][]{{1}}));
        assertEquals(0, Ex01_Assessment.shortestPath(new int[][]{{1}}, 0, 0, 0, 0));
        assertEquals(3, Ex01_Assessment.shortestPath(new int[][]{{1, 1, 1}, {0, 0, 1}}));
        assertEquals(3, Ex01_Assessment.shortestPath(new int[][]{{1, 1, 1}, {0, 0, 1}}, 0, 0, 1, 2));
        assertEquals(-1, Ex01_Assessment.shortestPath(new int[][]{{1, 0}, {0, 1}}, 0, 0, 1, 1));
        int[][] snakeMaze = {
                {1, 1, 1, 1},
                {0, 0, 0, 1},
                {1, 1, 1, 1},
                {1, 0, 0, 0},
                {1, 1, 1, 1}
        };
        assertEquals(13, Ex01_Assessment.shortestPath(snakeMaze));
    }

    @Test
    @DisplayName("B3 đối chiếu shortestPath với bruteForceShortestPath trên 200 lưới ngẫu nhiên có seed")
    void b03_shortestPathMatchesBruteForceOracle() {
        assertEquals(1, Ex01_Assessment.bruteForceShortestPath(new int[][]{{1, 1}}));
        Random random = new Random(2109);
        for (int trial = 0; trial < 200; trial++) {
            int rows = random.nextInt(1, 6), columns = random.nextInt(1, 6);
            int[][] grid = new int[rows][columns];
            for (int[] row : grid) {
                for (int column = 0; column < columns; column++) {
                    row[column] = random.nextInt(2);
                }
            }
            assertEquals(Ex01_Assessment.bruteForceShortestPath(grid), Ex01_Assessment.shortestPath(grid));
            int start = random.nextInt(rows * columns), goal = random.nextInt(rows * columns);
            int startRow = start / columns, startCol = start % columns;
            int goalRow = goal / columns, goalCol = goal % columns;
            assertEquals(
                    Ex01_Assessment.bruteForceShortestPath(grid, startRow, startCol, goalRow, goalCol),
                    Ex01_Assessment.shortestPath(grid, startRow, startCol, goalRow, goalCol));
        }
    }

    @Test
    @DisplayName("B4 từ chối lưới null, rỗng, ragged, >256, cell != 0/1, tọa độ ngoài biên và xử lý 1x1 bị chặn")
    void b04_rejectsMalformedRaggedOversizedAndBlockedOneByOne() {
        assertEquals(-1, Ex01_Assessment.shortestPath(new int[][]{{0}}));
        assertEquals(-1, Ex01_Assessment.shortestPath(new int[][]{{0}}, 0, 0, 0, 0));

        assertThrows(IllegalArgumentException.class, () -> Ex01_Assessment.shortestPath(null));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Assessment.shortestPath(new int[0][]));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Assessment.shortestPath(new int[][]{{}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Assessment.shortestPath(new int[][]{{1}, {1, 1}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Assessment.shortestPath(new int[][]{{1, 2}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Assessment.shortestPath(new int[257][1]));
        assertThrows(IllegalArgumentException.class, () -> Ex01_Assessment.shortestPath(new int[1][257]));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_Assessment.shortestPath(new int[][]{{1}}, -1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_Assessment.shortestPath(new int[][]{{1}}, 0, 0, 0, 1));
    }
}
