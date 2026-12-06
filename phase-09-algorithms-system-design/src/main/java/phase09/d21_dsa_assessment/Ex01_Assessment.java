package phase09.d21_dsa_assessment;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * DSA assessment — bài thực hành tổng hợp, không phải curriculum topic.
 * <p>
 * Nguồn prompt: 09-algorithms-system-design.md, mục “DSA — Bài kiểm tra tổng hợp”.
 * Chọn arrays/strings, graph hoặc DP; trình bày input/output, biên, invariant, complexity
 * và brute-force oracle trước khi code. Test malformed/empty/duplicate/out-of-range theo contract.
 * <p>
 * Quy ước lưới nhị phân của bài này: {@code 1} = ô mở (đi được), {@code 0} = ô bị chặn.
 * Di chuyển 4 hướng (lên, xuống, trái, phải) với chi phí 1 bước mỗi cạnh.
 * <p>
 * B1 [DỰ ĐOÁN] Phân tích input contract, trường hợp biên và bẫy greedy trên snake maze.
 *   Bắt đầu   : xét lưới chữ S {@code 5x4}:
 *               hàng 0 {@code [1,1,1,1]}, hàng 1 {@code [0,0,0,1]}, hàng 2 {@code [1,1,1,1]},
 *               hàng 3 {@code [1,0,0,0]}, hàng 4 {@code [1,1,1,1]} đi từ {@code (0,0)} tới {@code (4,3)}.
 *               Điền {@code B1_GREEDY_RIGHT_DOWN_TRAP_STEPS} (kết quả nếu chỉ đi phải/xuống không quay trái)
 *               và {@code B1_BFS_SNAKE_MAZE_STEPS} (số bước ngắn nhất thực tế bằng BFS 4 hướng).
 *   Kiểm chứng: chạy {@code b01_greedyTrapVsBfsSnakeMazePrediction}.
 *   Hoàn thành khi: test b01 xanh và hiểu vì sao bài toán lưới có chướng ngại không thể dùng greedy 2 hướng.
 * <p>
 * B2 [CODE] Cài {@code shortestPath} dùng BFS ({@code O(rows * cols)} thời gian và bộ nhớ).
 *   Bắt đầu   : cài đặt {@code shortestPath(int[][] grid)} (từ {@code (0,0)} tới {@code (rows-1, cols-1)})
 *               và {@code shortestPath(int[][] grid, int startRow, int startColumn, int goalRow, int goalColumn)}
 *               theo đầy đủ contract validation trong Javadoc.
 *   Kiểm chứng: chạy {@code b02_*}.
 *   Hoàn thành khi: mọi test b02 xanh trên biên {@code 1x1}, ô chặn và đường vòng.
 * <p>
 * B3 [CODE] Cài {@code bruteForceShortestPath} cho input nhỏ làm oracle đối chiếu.
 *   Bắt đầu   : cài đặt {@code bruteForceShortestPath} (tách biệt với BFS {@code ArrayDeque})
 *               với cùng contract validation.
 *   Kiểm chứng: chạy {@code b03_shortestPathMatchesBruteForceOracle}.
 *   Hoàn thành khi: kết quả BFS khớp 100% với brute-force oracle trên 200 lưới ngẫu nhiên có seed.
 * <p>
 * B4 [TỰ TRẢ LỜI] Hoàn thiện lập luận kiểm chứng và trường hợp biên.
 *   Bắt đầu   : kiểm tra các case rỗng, không đều (ragged), vượt kích thước {@code 256},
 *               giá trị ô khác {@code 0}/{@code 1}, tọa độ ngoài biên, và lưới {@code 1x1} bị chặn;
 *               ghi tóm tắt lập luận vào ANSWER B4 ở cuối file.
 *   Kiểm chứng: chạy {@code b04_rejectsMalformedRaggedOversizedAndBlockedOneByOne}.
 *   Hoàn thành khi: mọi test b04 xanh và ANSWER B4 nêu đủ invariant, complexity và điều kiện biên.
 */
class Ex01_Assessment {

    // B1 — snake maze 5x4 từ (0,0) tới (4,3) đòi hỏi đi sang trái ở hàng 2:
    // greedy chỉ đi phải/xuống bị kẹt (-1) so với BFS 4 hướng (13 bước).
    static final Integer B1_GREEDY_RIGHT_DOWN_TRAP_STEPS = null;
    static final Integer B1_BFS_SNAKE_MAZE_STEPS = null;

    /**
     * Tìm đường đi ngắn nhất từ góc trên-trái {@code (0, 0)} tới góc dưới-phải {@code (rows - 1, cols - 1)}
     * trên lưới nhị phân ({@code 1} = mở, {@code 0} = chặn).
     *
     * @param grid lưới chữ nhật khác {@code null}, kích thước {@code 1..256 x 1..256}, chỉ chứa {@code 0} hoặc {@code 1}
     * @return số bước ngắn nhất ({@code 0} nếu lưới {@code 1x1} mở); {@code -1} nếu {@code (0, 0)} hoặc
     *     {@code (rows - 1, cols - 1)} bị chặn (kể cả trên lưới {@code 1x1} có giá trị {@code 0}),
     *     hoặc không có đường đi
     * @throws IllegalArgumentException nếu {@code grid == null}, rỗng, không đều (ragged),
     *     có chiều {@code > 256}, hoặc chứa giá trị khác {@code 0}/{@code 1}
     */
    static int shortestPath(int[][] grid) {
        throw new UnsupportedOperationException("TODO B2");
    }

    /**
     * Tìm đường đi ngắn nhất từ {@code (startRow, startColumn)} tới {@code (goalRow, goalColumn)}
     * trên lưới nhị phân ({@code 1} = mở, {@code 0} = chặn) bằng BFS ({@code O(rows * cols)}).
     *
     * @param grid lưới chữ nhật khác {@code null}, kích thước {@code 1..256 x 1..256}, chỉ chứa {@code 0} hoặc {@code 1}
     * @param startRow chỉ số hàng bắt đầu ({@code 0 <= startRow < rows})
     * @param startColumn chỉ số cột bắt đầu ({@code 0 <= startColumn < cols})
     * @param goalRow chỉ số hàng đích ({@code 0 <= goalRow < rows})
     * @param goalColumn chỉ số cột đích ({@code 0 <= goalColumn < cols})
     * @return {@code 0} nếu điểm đầu trùng điểm cuối và mở; số bước ngắn nhất nếu tới được;
     *     {@code -1} nếu ô đầu hoặc ô cuối bằng {@code 0} (kể cả lưới {@code 1x1} {@code [0]}),
     *     hoặc không tới được
     * @throws IllegalArgumentException nếu {@code grid == null}, rỗng, không đều (ragged),
     *     có chiều {@code > 256}, ô khác {@code 0}/{@code 1}, hoặc tọa độ nằm ngoài lưới
     */
    static int shortestPath(int[][] grid, int startRow, int startColumn, int goalRow, int goalColumn) {
        throw new UnsupportedOperationException("TODO B2");
    }

    /**
     * Oracle brute-force đối chiếu cho input nhỏ, tính đường đi ngắn nhất từ {@code (0, 0)}
     * tới {@code (rows - 1, cols - 1)} với cùng quy ước {@code 1} = mở, {@code 0} = chặn và cùng validation.
     *
     * @param grid lưới chữ nhật khác {@code null}, kích thước {@code 1..256 x 1..256}, chỉ chứa {@code 0} hoặc {@code 1}
     * @return số bước ngắn nhất hoặc {@code -1} nếu ô đầu/cuối bị chặn hoặc không tới được
     * @throws IllegalArgumentException nếu lưới không hợp lệ theo contract của {@code shortestPath}
     */
    static int bruteForceShortestPath(int[][] grid) {
        throw new UnsupportedOperationException("TODO B3");
    }

    /**
     * Oracle brute-force đối chiếu cho input nhỏ bằng dãn khoảng cách theo từng lớp độ sâu {@code 0..R*C-1},
     * độc lập với hàng đợi BFS của {@code shortestPath}.
     *
     * @param grid lưới chữ nhật khác {@code null}, kích thước {@code 1..256 x 1..256}, chỉ chứa {@code 0} hoặc {@code 1}
     * @param startRow chỉ số hàng bắt đầu
     * @param startColumn chỉ số cột bắt đầu
     * @param goalRow chỉ số hàng đích
     * @param goalColumn chỉ số cột đích
     * @return số bước ngắn nhất hoặc {@code -1} nếu ô đầu/cuối bị chặn hoặc không tới được
     * @throws IllegalArgumentException nếu lưới hoặc tọa độ không hợp lệ theo contract của {@code shortestPath}
     */
    static int bruteForceShortestPath(int[][] grid, int startRow, int startColumn, int goalRow, int goalColumn) {
        throw new UnsupportedOperationException("TODO B3");
    }

    //
}

/* ANSWER B4:
 *
 */
