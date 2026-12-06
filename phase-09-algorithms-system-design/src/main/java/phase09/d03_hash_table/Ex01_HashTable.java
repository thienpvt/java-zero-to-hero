package phase09.d03_hash_table;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Hashing và Hash Table.
 * <p>
 * Nguồn: 09-algorithms-system-design.md, mục 3, câu 1–5.
 * Cần làm trước: ôn equals/hashCode, Map và tính bất biến của key.
 * Cách làm: điền hằng số dự đoán, cài đặt TODO, trả lời từng câu trong ANSWER tương ứng; chạy toàn bộ test trong Ex01_HashTableTest.
 * <p>
 * Q1 [TỰ TRẢ LỜI] Hai object `equals()` nhau phải thỏa điều kiện gì về `hashCode()`?
 *   Bắt đầu: viết chiều bắt buộc của hợp đồng equals/hashCode.
 *   Tra cứu: Java 21 Object.hashCode contract và mục 3 tài liệu nguồn.
 *   Hoàn thành khi: nêu được equals true bắt buộc hashCode bằng nhau, chiều ngược lại không bắt buộc.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] Điều gì xảy ra nếu key thay đổi sau khi đưa vào `HashMap`?
 *   Bắt đầu: xem {@link MutableTag}; đưa {@code new MutableTag("java")} vào {@code HashMap},
 *            đổi tên thành {@code "kotlin"}, rồi tra cứu cả {@code new MutableTag("java")} lẫn {@code new MutableTag("kotlin")}.
 *            Điền dự đoán vào {@code Q2_MUTATED_KEY_LOOKUP_SUCCEEDS}.
 *   Tra cứu: Java 21 Map/HashMap API và mục 3 tài liệu nguồn.
 *   Hoàn thành khi: test q02_* xanh; giải thích được lookup thất bại do bucket mới và equals đều lệch với entry cũ.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Collision có làm sai kết quả hay chủ yếu ảnh hưởng hiệu năng?
 *   Bắt đầu: phân biệt hash dùng tìm bucket với equals dùng xác nhận key.
 *   Tra cứu: Java 21 HashMap API và mục 3 tài liệu nguồn.
 *   Hoàn thành khi: giải thích collision hợp lệ không đổi tính đúng nếu equals/hashCode đúng, nhưng có thể ảnh hưởng hiệu năng.
 * <p>
 * Q4 [CODE + TỰ TRẢ LỜI] Khi nào chọn `TreeMap` thay vì `HashMap`?
 *   Bắt đầu: cài đặt {@link #topSortedFrequencies(List)} trả về {@link NavigableMap} sắp xếp theo thứ tự từ điển tự nhiên.
 *   Tra cứu: Java 21 {@code TreeMap} và {@code Collections.unmodifiableNavigableMap} API.
 *   Hoàn thành khi: test q04_* xanh; chọn TreeMap khi cần thứ tự/range query, chọn HashMap khi chỉ cần tra cứu theo key.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao hash không chứng minh được hai input giống nhau?
 *   Bắt đầu: xét số lượng input có thể lớn hơn miền hash.
 *   Tra cứu: mục 3 tài liệu nguồn và nguyên lý pigeonhole.
 *   Hoàn thành khi: nêu được collision khiến hai input khác nhau có thể cùng hash.
 * <p>
 * B1 [CODE]: cài {@link #frequencies(List)} và giữ nguyên contract của {@link Key}; chạy test b01_*.
 */
class Ex01_HashTable {

    // Q2 — kịch bản: put(tag = new MutableTag("java"), "v1") vào HashMap,
    // sau đó tag.setName("kotlin"). Dự đoán liệu map.get(new MutableTag("java")) != null
    // HOẶC map.get(new MutableTag("kotlin")) != null có thành công không (true/false).
    static final Boolean Q2_MUTATED_KEY_LOOKUP_SUCCEEDS = false; // SOLUTION-VALUE

    /**
     * Key bất biến dùng cho {@link Map}; từ chối {@code value == null} bằng {@link NullPointerException}.
     */
    record Key(String value) {
        Key {
            Objects.requireNonNull(value, "value");
        }
    }

    /**
     * Key mutable minh họa rủi ro khi thay đổi field tham gia {@code equals}/{@code hashCode}
     * sau khi đã đưa vào {@link HashMap}.
     */
    static final class MutableTag {
        private String name;

        MutableTag(String name) {
            this.name = Objects.requireNonNull(name, "name");
        }

        void setName(String name) {
            this.name = Objects.requireNonNull(name, "name");
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof MutableTag other)) return false;
            return name.equals(other.name);
        }

        @Override
        public int hashCode() {
            return name.hashCode();
        }
    }

    /**
     * Đếm tần suất xuất hiện của từng phần tử trong {@code words} và trả về {@link NavigableMap}
     * bất biến được sắp xếp theo thứ tự từ điển tự nhiên (lexicographical) nhờ {@link TreeMap}.
     *
     * @throws NullPointerException nếu {@code words == null} hoặc có phần tử {@code null}
     */
    static NavigableMap<String, Integer> topSortedFrequencies(List<String> words) {
        // SOLUTION-BEGIN throw Q4
        Objects.requireNonNull(words, "words");
        TreeMap<String, Integer> counts = new TreeMap<>();
        for (String word : words) {
            counts.merge(Objects.requireNonNull(word, "element"), 1, Integer::sum);
        }
        return Collections.unmodifiableNavigableMap(counts);
        // SOLUTION-END
    }

    /**
     * Đếm tần suất xuất hiện của từng phần tử trong {@code items} và trả về {@link Map} bất biến
     * bằng {@link Map#copyOf(Map)}.
     *
     * @throws NullPointerException nếu {@code items == null} hoặc có phần tử {@code null}
     */
    static <T> Map<T, Integer> frequencies(List<T> items) {
        // SOLUTION-BEGIN throw B1
        Objects.requireNonNull(items, "items");
        Map<T, Integer> counts = new HashMap<>();
        for (T item : items) {
            counts.merge(Objects.requireNonNull(item, "element"), 1, Integer::sum);
        }
        return Map.copyOf(counts);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Nếu hai object bằng nhau theo equals, hashCode của chúng phải bằng nhau.
 * Hai object có cùng hashCode chưa đủ để kết luận equals true.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Nếu field ảnh hưởng equals/hashCode đổi sau khi put, key có thể được tra ở bucket khác bucket đã lưu.
 * Map vẫn giữ entry nhưng get/remove bằng key mới lẫn key cũ đều có thể không tìm thấy.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Collision không làm sai kết quả nếu cấu trúc dùng equals để phân biệt key và hợp đồng được tuân thủ.
 * Nhiều collision có thể làm giảm hiệu năng lookup.
 * SOLUTION-END
 */

/* ANSWER Q4:
 * SOLUTION-BEGIN
 * Chọn TreeMap khi cần key được sắp thứ tự, range query hoặc điều hướng theo predecessor/successor.
 * HashMap phù hợp khi cần tra cứu theo key mà không cần thứ tự.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Miền hash hữu hạn nhưng input có thể vô hạn, nên collision giữa input khác nhau là có thể.
 * Hash bằng nhau chỉ là dấu hiệu để tiếp tục so sánh, không chứng minh input giống nhau.
 * SOLUTION-END
 */
