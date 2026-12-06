package phase09.d06_stack_queue_deque;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_StackQueueDequeTest {

    @Test
    @DisplayName("Q3 dự đoán: bất biến của monotonic decreasing stack khi gặp phần tử mới")
    void q03_duDoan_monotonicStackInvariant() {
        int[] traceNums = {5, 3, 2, 4};
        ArrayDeque<Integer> stack = new ArrayDeque<>();
        int popsOn4 = 0;
        for (int i = 0; i < traceNums.length; i++) {
            int poppedHere = 0;
            while (!stack.isEmpty() && traceNums[stack.peek()] < traceNums[i]) {
                stack.pop();
                poppedHere++;
            }
            if (i == 3) popsOn4 = poppedHere;
            stack.push(i);
        }

        assertPrediction("Q3_POP_COUNT_WHEN_4_ARRIVES",
                popsOn4, Ex01_StackQueueDeque.Q3_POP_COUNT_WHEN_4_ARRIVES,
                "Trước khi gặp 4, stack đang giữ [5, 3, 2]; 4 lớn hơn 2 và 3 nhưng nhỏ hơn 5.");

        int[] equalResult = Ex01_StackQueueDeque.nextGreaterElements(new int[]{2, 2, 3});
        assertPrediction("Q3_RESULT_AT_0_FOR_2_2_3",
                equalResult[0], Ex01_StackQueueDeque.Q3_RESULT_AT_0_FOR_2_2_3,
                "Phần tử bằng nhau (2 == 2) không phải 'lớn hơn hẳn', nên chỉ bị pop khi gặp 3.");
    }

    @Test
    @DisplayName("Q3 nextGreaterElements dùng monotonic stack khớp biên và oracle vét cạn")
    void q03_nextGreaterElements_khopBienVaOracle() {
        assertArrayEquals(new int[0], Ex01_StackQueueDeque.nextGreaterElements(new int[0]));
        assertArrayEquals(new int[]{-1}, Ex01_StackQueueDeque.nextGreaterElements(new int[]{42}));
        assertArrayEquals(new int[]{-1, 4, 4, -1}, Ex01_StackQueueDeque.nextGreaterElements(new int[]{5, 3, 2, 4}));
        assertArrayEquals(new int[]{3, 3, -1}, Ex01_StackQueueDeque.nextGreaterElements(new int[]{2, 2, 3}));
        assertArrayEquals(new int[]{-1, -1, -1, -1}, Ex01_StackQueueDeque.nextGreaterElements(new int[]{4, 3, 2, 1}));

        Random random = new Random(9063);
        for (int trial = 0; trial < 200; trial++) {
            int[] nums = new int[random.nextInt(15)];
            for (int i = 0; i < nums.length; i++) nums[i] = random.nextInt(11) - 5;
            assertArrayEquals(bruteForceNextGreater(nums), Ex01_StackQueueDeque.nextGreaterElements(nums));
        }
        assertThrows(NullPointerException.class, () -> Ex01_StackQueueDeque.nextGreaterElements(null));
    }

    @Test
    @DisplayName("B1 kiểm tra ngoặc chỉ chấp nhận ba cặp ký tự")
    void b01_balancedBrackets() {
        assertTrue(Ex01_StackQueueDeque.balancedBrackets(""));
        assertTrue(Ex01_StackQueueDeque.balancedBrackets("{[()]}"));
        assertFalse(Ex01_StackQueueDeque.balancedBrackets("([)]"));
        assertFalse(Ex01_StackQueueDeque.balancedBrackets("(x)"));
        assertFalse(Ex01_StackQueueDeque.balancedBrackets("("));
        assertThrows(NullPointerException.class, () -> Ex01_StackQueueDeque.balancedBrackets(null));
    }

    @Test
    @DisplayName("B1 BFS lưới khớp oracle queue trên lưới nhỏ có seed")
    void b01_gridPathMatchesQueueOracle() {
        Random random = new Random(906);
        for (int trial = 0; trial < 200; trial++) {
            int rows = 1 + random.nextInt(6), columns = 2 + random.nextInt(6);
            char[][] grid = new char[rows][columns];
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < columns; column++) grid[row][column] = random.nextInt(4) == 0 ? '#' : '.';
            }
            int start = random.nextInt(rows * columns);
            int end = random.nextInt(rows * columns - 1);
            if (end >= start) end++;
            grid[start / columns][start % columns] = 'S';
            grid[end / columns][end % columns] = 'E';
            assertEquals(gridOracle(grid), Ex01_StackQueueDeque.shortestGridPath(grid));
        }
    }

    @Test
    @DisplayName("B1 BFS lưới đi bốn hướng, không xuyên tường và không đi chéo")
    void b01_shortestGridPath() {
        assertEquals(1, Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S', 'E'}}));
        assertEquals(4, Ex01_StackQueueDeque.shortestGridPath(new char[][]{
                {'S', '.', '.'}, {'#', '#', '.'}, {'.', '.', 'E'}}));
        assertEquals(-1, Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S', '#', 'E'}}));
        assertEquals(-1, Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S', '#'}, {'#', 'E'}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_StackQueueDeque.shortestGridPath(new char[0][]));
        assertThrows(IllegalArgumentException.class, () -> Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S'}, {'.', 'E'}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S', 'S', 'E'}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S', 'x', 'E'}}));
        assertThrows(IllegalArgumentException.class, () -> Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S'}}));
        assertThrows(NullPointerException.class, () -> Ex01_StackQueueDeque.shortestGridPath(null));
        assertThrows(IllegalArgumentException.class,
                () -> Ex01_StackQueueDeque.shortestGridPath(new char[][]{{'S', '.', 'E'}, null}));
    }

    private int[] bruteForceNextGreater(int[] nums) {
        int[] res = new int[nums.length];
        Arrays.fill(res, -1);
        for (int i = 0; i < nums.length; i++) {
            for (int j = i + 1; j < nums.length; j++) {
                if (nums[j] > nums[i]) {
                    res[i] = nums[j];
                    break;
                }
            }
        }
        return res;
    }

    private int gridOracle(char[][] grid) {
        int rows = grid.length, columns = grid[0].length;
        int[][] distance = new int[rows][columns];
        for (int[] row : distance) Arrays.fill(row, -1);
        Queue<int[]> queue = new ArrayDeque<>();
        outer:
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (grid[row][column] == 'S') {
                    queue.add(new int[]{row, column});
                    distance[row][column] = 0;
                    break outer;
                }
            }
        }
        int[] dr = {-1, 1, 0, 0}, dc = {0, 0, -1, 1};
        while (!queue.isEmpty()) {
            int[] current = queue.remove();
            for (int direction = 0; direction < 4; direction++) {
                int row = current[0] + dr[direction], column = current[1] + dc[direction];
                if (row < 0 || row >= rows || column < 0 || column >= columns
                        || distance[row][column] >= 0 || grid[row][column] == '#') continue;
                distance[row][column] = distance[current[0]][current[1]] + 1;
                if (grid[row][column] == 'E') return distance[row][column];
                queue.add(new int[]{row, column});
            }
        }
        return -1;
    }
}
