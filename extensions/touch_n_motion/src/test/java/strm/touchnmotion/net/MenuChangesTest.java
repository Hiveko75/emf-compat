package strm.touchnmotion.net;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MenuChangesTest {
    private final MenuChanges<int[]> menu = new MenuChanges<>();

    private void sample(List<int[]> slots) {
        menu.sample(slots, item -> item, java.util.Arrays::equals, int[]::clone);
    }

    @Test
    void mutableItemsAreCopiedAndEachSampleCountsOnce() {
        int[] first = {1};
        int[] second = {2};
        var slots = List.of(first, second);
        sample(List.of());
        sample(slots);
        assertEquals(0, menu.sequence());
        second[0]++;
        sample(slots);
        assertEquals(1, menu.sequence());
        menu.sample(slots, item -> item, java.util.Arrays::equals, item -> fail("unchanged inventory copied"));
        first[0]++;
        second[0]++;
        sample(slots);
        assertEquals(2, menu.sequence());
        sample(List.of(first));
        assertEquals(3, menu.sequence());
    }

    @Test
    void closingPreservesSequenceWhileDisconnectResetsIt() {
        sample(List.of(new int[]{1}));
        sample(List.of(new int[]{2}));
        menu.close();
        sample(List.of(new int[]{3}));
        assertEquals(1, menu.sequence());
        menu.reset();
        sample(List.of(new int[]{4}));
        assertEquals(0, menu.sequence());
    }

    @Test
    void wrapsAtTheWireFormatBoundary() {
        int[] item = {0};
        var slots = List.of(item);
        sample(slots);
        for (int i = 1; i <= 32768; i++) {
            item[0] = i;
            sample(slots);
        }
        assertEquals(0, menu.sequence());
    }
}
