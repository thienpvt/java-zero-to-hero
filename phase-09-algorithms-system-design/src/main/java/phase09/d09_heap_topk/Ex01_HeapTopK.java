package phase09.d09_heap_topk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Heap và Top-K.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 9 (Heap và Top-K), câu 1–5.
 * Cần làm trước: mục 6 (Stack, Queue và Deque), mục 8 (Tree và Binary Search Tree).
 * Cách làm: trả lời từng câu, điền hằng số dự đoán, cài đặt code và chạy test trong
 * {@code Ex01_HeapTopKTest} bằng nút ▶ (Ctrl+Shift+F10).
 * <p>
 * Q1 [DỰ ĐOÁN] Root của {@code PriorityQueue} mặc định là phần tử nào?
 *   Bắt đầu   : dự đoán giá trị trả về của {@code new PriorityQueue<>(List.of(5, 1, 9)).peek()}
 *               vào {@code Q1_DEFAULT_PQ_PEEK} và viết ANSWER Q1 ở cuối file.
 *   Kiểm chứng: chạy {@code q01_defaultPriorityQueuePeek}.
 *   Hoàn thành khi: test q01 xanh và ANSWER Q1 nêu rõ natural ordering của {@code PriorityQueue}.
 * <p>
 * Q2 [TỰ TRẢ LỜI] Vì sao heap không thể trả lời mọi truy vấn thứ tự như sorted array?
 *   Bắt đầu   : viết ANSWER Q2; phân biệt quan hệ cha-con và thứ tự toàn phần.
 *   Tra cứu   : heap invariant.
 *   Hoàn thành khi: ANSWER Q2 giải thích vì sao không thể truy vấn tùy ý như mảng đã sort.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Khi nào heap kích thước k tốt hơn sort toàn bộ?
 *   Bắt đầu   : viết ANSWER Q3; so sánh chi phí theo n và k.
 *   Tra cứu   : độ phức tạp top-K.
 *   Hoàn thành khi: ANSWER Q3 nêu điều kiện k nhỏ hơn nhiều so với n.
 * <p>
 * Q4 [DỰ ĐOÁN] Comparator dùng phép trừ có nguy cơ gì?
 *   Bắt đầu   : xét comparator lỗi {@code (a, b) -> a - b} với {@code a = Integer.MIN_VALUE}, {@code b = 1};
 *               điền {@code Q4_BROKEN_SUBTRACTION_RESULT} (giá trị {@code Integer.MIN_VALUE - 1})
 *               và {@code Q4_BROKEN_COMPARATOR_CLAIMS_MIN_GREATER_THAN_ONE}, cùng ANSWER Q4 ở cuối file.
 *   Kiểm chứng: chạy {@code q04_subtractionComparatorOverflow}.
 *   Hoàn thành khi: test q04 xanh và ANSWER Q4 chỉ ra dùng {@code Integer.compare(a, b)}.
 * <p>
 * Q5 [CODE] Cần quy định thế nào khi nhiều phần tử đồng hạng ở top-K?
 *   Bắt đầu   : cài đặt {@code topKFrequentWords(List<String> words, int k)} trả về {@code k} từ xuất hiện
 *               nhiều nhất theo thứ tự {@code (frequency DESC, word ASC)} bằng bounded {@code PriorityQueue},
 *               và viết ANSWER Q5 ở cuối file.
 *   Kiểm chứng: chạy {@code q05_*}.
 *   Hoàn thành khi: mọi test q05 xanh với tie-break tất định và validation đầy đủ.
 * <p>
 * B1 [CODE] Cài {@code topK(int[] values, int k)} bằng min-heap kích thước {@code k} trong {@code O(n log k)}.
 */
class Ex01_HeapTopK {

    // Q1 — giá trị peek() của new PriorityQueue<>(List.of(5, 1, 9))
    static final Integer Q1_DEFAULT_PQ_PEEK = 1; // SOLUTION-VALUE

    // Q4 — với comparator lỗi (a, b) -> a - b khi a = Integer.MIN_VALUE, b = 1:
    // kết quả phép trừ int là gì, và dấu > 0 có khiến comparator kết luận sai MIN_VALUE > 1 không?
    static final Integer Q4_BROKEN_SUBTRACTION_RESULT = Integer.MAX_VALUE; // SOLUTION-VALUE
    static final Boolean Q4_BROKEN_COMPARATOR_CLAIMS_MIN_GREATER_THAN_ONE = true; // SOLUTION-VALUE

    /**
     * Tìm {@code k} phần tử lớn nhất trong {@code values} theo thứ tự giảm dần,
     * dùng min-heap kích thước {@code k} ({@code O(n log k)} thời gian, {@code O(k)} bộ nhớ).
     * <p>
     * Giữ nguyên số lần xuất hiện trùng lặp tối đa {@code k} phần tử và dùng {@code Integer.compare}
     * để tránh tràn số khi so sánh các giá trị biên như {@code Integer.MIN_VALUE} / {@code Integer.MAX_VALUE}.
     *
     * @param values mảng đầu vào khác {@code null}
     * @param k số phần tử cần lấy ({@code 0 <= k <= values.length})
     * @return danh sách bất biến gồm {@code k} phần tử lớn nhất theo thứ tự giảm dần;
     *     trả về {@code List.of()} nếu {@code k == 0}
     * @throws NullPointerException nếu {@code values == null}
     * @throws IllegalArgumentException nếu {@code k < 0 || k > values.length}
     */
    static List<Integer> topK(int[] values, int k) {
        // SOLUTION-BEGIN throw B1
        if (values == null) throw new NullPointerException("values");
        if (k < 0 || k > values.length) throw new IllegalArgumentException("k must be between zero and n");
        if (k == 0) return List.of();
        record Ranked(int value, int index) { }
        PriorityQueue<Ranked> heap = new PriorityQueue<>((left, right) -> {
            int byValue = Integer.compare(left.value(), right.value());
            return byValue != 0 ? byValue : Integer.compare(right.index(), left.index());
        });
        for (int i = 0; i < values.length; i++) {
            Ranked candidate = new Ranked(values[i], i);
            if (heap.size() < k) heap.add(candidate);
            else {
                Ranked smallest = heap.peek();
                if (values[i] > smallest.value()) {
                    heap.remove();
                    heap.add(candidate);
                }
            }
        }
        List<Ranked> ranked = new ArrayList<>(heap);
        ranked.sort((left, right) -> {
            int byValue = Integer.compare(right.value(), left.value());
            return byValue != 0 ? byValue : Integer.compare(left.index(), right.index());
        });
        return ranked.stream().map(Ranked::value).toList();
        // SOLUTION-END
    }

    /**
     * Tìm {@code k} từ xuất hiện nhiều nhất trong {@code words}, sắp xếp theo
     * {@code (frequency DESC, word ASC)} bằng bounded {@code PriorityQueue} kích thước {@code k}.
     * <p>
     * Kiểm tra {@code words != null} và mọi phần tử đều khác {@code null} trước khi xét {@code k == 0}.
     *
     * @param words danh sách từ đầu vào (không {@code null}, không chứa phần tử {@code null})
     * @param k số lượng từ cần lấy ({@code 0 <= k <= distinctCount})
     * @return danh sách bất biến gồm {@code k} từ hàng đầu theo thứ tự {@code (frequency DESC, word ASC)};
     *     trả về {@code List.of()} nếu {@code k == 0}
     * @throws NullPointerException nếu {@code words == null} hoặc có phần tử {@code null}
     * @throws IllegalArgumentException nếu {@code k < 0} hoặc {@code k > distinctCount}
     */
    static List<String> topKFrequentWords(List<String> words, int k) {
        // SOLUTION-BEGIN throw Q5
        Objects.requireNonNull(words, "words");
        Map<String, Integer> frequencies = new HashMap<>();
        for (String word : words) {
            frequencies.merge(Objects.requireNonNull(word, "element"), 1, Integer::sum);
        }
        if (k < 0 || k > frequencies.size()) {
            throw new IllegalArgumentException("k must be between 0 and distinct word count");
        }
        if (k == 0) {
            return List.of();
        }
        record WordCount(String word, int count) {
        }
        // Min-heap giữ phần tử "tệ nhất" ở root để loại nhanh khi kích thước vượt k:
        // count nhỏ hơn đứng trước; cùng count thì từ lớn hơn theo từ điển đứng trước để bị loại trước.
        PriorityQueue<WordCount> heap = new PriorityQueue<>((left, right) -> {
            int byCount = Integer.compare(left.count(), right.count());
            return byCount != 0 ? byCount : right.word().compareTo(left.word());
        });
        for (Map.Entry<String, Integer> entry : frequencies.entrySet()) {
            heap.add(new WordCount(entry.getKey(), entry.getValue()));
            if (heap.size() > k) {
                heap.poll();
            }
        }
        List<WordCount> selected = new ArrayList<>(heap);
        selected.sort((left, right) -> {
            int byCount = Integer.compare(right.count(), left.count());
            return byCount != 0 ? byCount : left.word().compareTo(right.word());
        });
        return selected.stream().map(WordCount::word).toList();
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * PriorityQueue mặc định dùng natural ordering và đặt phần tử nhỏ nhất ở root (min-heap).
 * Với [5, 1, 9], peek() trả về 1; muốn đổi thứ tự ưu tiên phải truyền Comparator tùy chỉnh.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Heap chỉ bảo đảm quan hệ ưu tiên giữa cha và con, không sắp thứ tự các nhánh với nhau.
 * Muốn truy vấn tùy ý theo thứ tự, cần lấy nhiều phần tử hoặc dùng cấu trúc đã sort.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Heap giữ k phần tử tốt nhất xử lý n phần tử trong O(n log k), dùng O(k) bộ nhớ.
 * Nó thường có lợi khi k nhỏ hơn nhiều so với n; sort toàn bộ tốn O(n log n).
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Phép trừ int có thể tràn số có dấu: Integer.MIN_VALUE - 1 wrap thành Integer.MAX_VALUE (> 0),
 * khiến comparator khẳng định sai rằng Integer.MIN_VALUE > 1 và làm hỏng thứ tự heap.
 * Luôn dùng Integer.compare(a, b) để so sánh an toàn.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Contract cần quy định rõ quy tắc tie-break khi các phần tử bằng hạng ở ranh giới top-K.
 * Trong topKFrequentWords, khi tần suất bằng nhau, từ nhỏ hơn theo thứ tự từ điển được ưu tiên giữ lại;
 * min-heap giữ ứng viên yếu nhất ở root (tần suất nhỏ hơn, hoặc cùng tần suất nhưng từ lớn hơn) để loại.
 * SOLUTION-END
 */
