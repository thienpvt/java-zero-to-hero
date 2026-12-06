package phase09.d03_hash_table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static phase09.support.Predictions.assertPrediction;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d03_hash_table.Ex01_HashTable.Key;
import phase09.d03_hash_table.Ex01_HashTable.MutableTag;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_HashTableTest {

    @Test
    @DisplayName("Q2 dự đoán: đổi field của mutable key sau khi put làm lookup bằng cả giá trị cũ và mới đều trượt")
    void q02_duDoan_mutableKeySauKhiPutLamHongLookup() {
        Map<MutableTag, String> map = new HashMap<>();
        MutableTag tag = new MutableTag("java");
        map.put(tag, "v1");
        tag.setName("kotlin");

        boolean found = map.get(new MutableTag("java")) != null || map.get(new MutableTag("kotlin")) != null;
        assertPrediction("Q2_MUTATED_KEY_LOOKUP_SUCCEEDS",
                found, Ex01_HashTable.Q2_MUTATED_KEY_LOOKUP_SUCCEEDS,
                "Entry đang nằm ở bucket của \"java\" nhưng giờ giữ giá trị \"kotlin\"; tra \"java\" trượt equals, tra \"kotlin\" trượt bucket.");
    }

    @Test
    @DisplayName("Q4 topSortedFrequencies trả về NavigableMap sắp thứ tự từ điển và bất biến")
    void q04_topSortedFrequencies_giuThuTuTuDienVaBatBien() {
        NavigableMap<String, Integer> sorted = Ex01_HashTable.topSortedFrequencies(
                List.of("chi", "an", "binh", "an", "chi"));
        assertEquals(List.of("an", "binh", "chi"), List.copyOf(sorted.keySet()));
        assertEquals(2, sorted.get("an"));
        assertEquals(1, sorted.get("binh"));
        assertEquals("an", sorted.firstKey());
        assertEquals("chi", sorted.lastKey());
        assertTrue(Ex01_HashTable.topSortedFrequencies(List.of()).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> sorted.put("dung", 1));
        assertThrows(NullPointerException.class, () -> Ex01_HashTable.topSortedFrequencies(null));
        assertThrows(NullPointerException.class, () -> Ex01_HashTable.topSortedFrequencies(Arrays.asList("a", null)));
    }

    @Test
    @DisplayName("B1 đếm tần suất bằng Key/String và trả map bất biến")
    void b01_countsDuplicatesAndReturnsImmutableMap() {
        var frequencies = Ex01_HashTable.frequencies(List.of("xoài", "táo", "xoài"));
        assertEquals(2, frequencies.get("xoài"));
        assertEquals(1, frequencies.get("táo"));
        assertEquals(Map.of(new Key("a"), 2), Ex01_HashTable.frequencies(List.of(new Key("a"), new Key("a"))));
        assertTrue(Ex01_HashTable.frequencies(List.of()).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> frequencies.put("mận", 1));
        assertEquals("key", new Key("key").value());
    }

    @Test
    @DisplayName("B1 từ chối list null và phần tử null")
    void b01_rejectsNullBoundaries() {
        assertEquals(Map.of("ok", 1), Ex01_HashTable.frequencies(List.of("ok")));
        assertThrows(NullPointerException.class, () -> Ex01_HashTable.frequencies(null));
        assertThrows(NullPointerException.class, () -> Ex01_HashTable.frequencies(Arrays.asList("a", null)));
        assertThrows(NullPointerException.class, () -> new Key(null));
    }
}
