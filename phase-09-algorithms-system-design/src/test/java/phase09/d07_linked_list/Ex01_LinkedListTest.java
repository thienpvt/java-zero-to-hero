package phase09.d07_linked_list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static phase09.support.Predictions.assertPrediction;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import phase09.d07_linked_list.Ex01_LinkedList.Node;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_LinkedListTest {

    @Test
    @DisplayName("Q2 dự đoán: điểm gặp nhau pha 1 và cycle entry pha 2 của Floyd")
    void q02_duDoan_viTriGapNhauVaCycleEntryFloyd() {
        Node[] nodes = {new Node(0), new Node(1), new Node(2), new Node(3)};
        nodes[0].next = nodes[1];
        nodes[1].next = nodes[2];
        nodes[2].next = nodes[3];
        nodes[3].next = nodes[1];

        Node slow = nodes[0], fast = nodes[0];
        do {
            slow = slow.next;
            fast = fast.next.next;
        } while (slow != fast);
        int meetingIndex = slow.value;

        Node fromHead = nodes[0];
        while (fromHead != slow) {
            fromHead = fromHead.next;
            slow = slow.next;
        }
        int entryIndex = fromHead.value;

        assertPrediction("Q2_FLOYD_MEETING_INDEX",
                meetingIndex, Ex01_LinkedList.Q2_FLOYD_MEETING_INDEX,
                "Bước 1: slow=1, fast=2; bước 2: slow=2, fast=1; bước 3: slow=3, fast=3.");
        assertPrediction("Q2_FLOYD_ENTRY_INDEX",
                entryIndex, Ex01_LinkedList.Q2_FLOYD_ENTRY_INDEX,
                "Sau khi gặp ở n3, fromHead từ n0 và slow từ n3 cùng đi 1 bước sẽ gặp ở n1.");
    }

    @Test
    @DisplayName("Q3 removeAllOccurrences dùng dummy node xóa đúng ở đầu/giữa/cuối và giữ identity")
    void q03_removeAllOccurrences_dungDummyNodeVaBaoToanIdentity() {
        Node a = new Node(7);
        Node b = new Node(7);
        Node c = new Node(1);
        Node d = new Node(7);
        a.next = b;
        b.next = c;
        c.next = d;

        Node result = Ex01_LinkedList.removeAllOccurrences(a, 7);
        assertSame(c, result);
        assertNull(result.next);

        Node x = new Node(7);
        Node y = new Node(7);
        x.next = y;
        assertNull(Ex01_LinkedList.removeAllOccurrences(x, 7));
        assertNull(Ex01_LinkedList.removeAllOccurrences(null, 7));

        Node k1 = new Node(1);
        Node k2 = new Node(2);
        k1.next = k2;
        Node unchanged = Ex01_LinkedList.removeAllOccurrences(k1, 9);
        assertSame(k1, unchanged);
        assertSame(k2, unchanged.next);
        assertEquals(1, unchanged.value);

        Node c1 = new Node(7);
        Node c2 = new Node(2);
        c1.next = c2;
        c2.next = c1;
        assertThrows(IllegalArgumentException.class, () -> Ex01_LinkedList.removeAllOccurrences(c1, 7));
        assertSame(c2, c1.next);
        assertSame(c1, c2.next);
    }

    @Test
    @DisplayName("B1 reverse bảo toàn identity của Node và thứ tự đảo ngược")
    void b01_reversePreservesIdentity() {
        Node first = new Node(4);
        Node second = new Node(4);
        Node third = new Node(7);
        first.next = second;
        second.next = third;

        Node reversed = Ex01_LinkedList.reverse(first);
        assertSame(third, reversed);
        assertSame(second, reversed.next);
        assertSame(first, reversed.next.next);
        assertNull(first.next);
        assertNull(Ex01_LinkedList.reverse(null));
    }

    @Test
    @DisplayName("B1 reverse từ chối cycle trước khi thay đổi liên kết")
    void b01_reverseRejectsCycleWithoutMutation() {
        Node ok = new Node(99);
        assertSame(ok, Ex01_LinkedList.reverse(ok));

        Node first = new Node(1);
        Node second = new Node(2);
        first.next = second;
        second.next = first;
        assertThrows(IllegalArgumentException.class, () -> Ex01_LinkedList.reverse(first));
        assertSame(second, first.next);
        assertSame(first, second.next);
    }

    @Test
    @DisplayName("B1 cycleEntry dùng identity cho cycle giữa danh sách")
    void b01_findsCycleEntryByIdentity() {
        Node first = new Node(5);
        Node second = new Node(5);
        Node entry = new Node(8);
        Node last = new Node(8);
        first.next = second;
        second.next = entry;
        entry.next = last;
        last.next = entry;

        assertSame(entry, Ex01_LinkedList.cycleEntry(first));
        Node selfCycle = firstWithSelfCycle();
        assertSame(selfCycle, Ex01_LinkedList.cycleEntry(selfCycle));
        assertNull(Ex01_LinkedList.cycleEntry(null));
        assertNull(Ex01_LinkedList.cycleEntry(new Node(1)));
    }

    @Test
    @DisplayName("B1 Floyd cycleEntry khớp oracle identity trên danh sách sinh có seed")
    void b01_cycleEntryMatchesOracle() {
        Random random = new Random(907);
        for (int trial = 0; trial < 200; trial++) {
            int size = 1 + random.nextInt(20);
            List<Node> nodes = new ArrayList<>(size);
            for (int i = 0; i < size; i++) nodes.add(new Node(random.nextInt(4)));
            for (int i = 0; i + 1 < size; i++) nodes.get(i).next = nodes.get(i + 1);
            int entryIndex = random.nextInt(size + 1);
            if (entryIndex < size) nodes.get(size - 1).next = nodes.get(entryIndex);

            Node expected = entryIndex == size ? null : nodes.get(entryIndex);
            assertSame(expected, Ex01_LinkedList.cycleEntry(nodes.get(0)));
        }
    }

    private Node firstWithSelfCycle() {
        Node node = new Node(1);
        node.next = node;
        return node;
    }
}
