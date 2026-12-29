package strm.touchnmotion.gesture;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CuriosAccessTest {
    private final Map<String, List<String>> previous = new HashMap<>();
    private final Map<String, Integer> places = Map.of("neck", 4, "belt", 6);
    private Map<String, Items> worn = Map.of();

    public static Optional<CuriosAccessTest> getCuriosInventory(CuriosAccessTest player) {
        return Optional.ofNullable(player);
    }

    public Map<String, Items> getCurios() { return worn; }

    record Items(String... items) {
        public Items getStacks() { return this; }
        public int getSlots() { return items.length; }
        public String getStackInSlot(int i) { return items[i]; }
    }

    @Test
    void initialSynchronizationAndRemovingItemsDoNotQueueGestures() throws Exception {
        var api = new CuriosAccess(getClass(), getClass(), getClass(), Items.class);
        worn = Map.of("neck", new Items("stone", "-"));
        assertEquals(0, api.changes(null, previous, places, true, Object::toString));
        assertTrue(previous.isEmpty());
        assertEquals(0, api.changes(this, previous, places, false, Object::toString));
        assertEquals(List.of("stone", "-"), previous.get("neck"));
        worn = Map.of("neck", new Items("-", "-"), "other", new Items("ignored"));
        assertEquals(0, api.changes(this, previous, places, true, Object::toString));
        worn = Map.of("neck", new Items("-", "gem"), "belt", new Items("rope"));
        assertEquals(80, api.changes(this, previous, places, true, Object::toString));
        assertEquals(0, api.changes(this, previous, places, true, Object::toString));
    }

    record Deferred(CuriosAccessTest player) {
        public Optional<CuriosAccessTest> resolve() { return Optional.ofNullable(player); }
    }

    static class ForgeApi {
        public static Deferred getCuriosInventory(CuriosAccessTest player) { return new Deferred(player); }
    }

    @Test
    void resolvesForgeInventoryOnEveryObservation() throws Exception {
        var api = new CuriosAccess(getClass(), ForgeApi.class, getClass(), Items.class);
        assertEquals(0, api.changes(null, previous, places, true, Object::toString));
        worn = Map.of("belt", new Items("rope"));
        assertEquals(64, api.changes(this, previous, places, true, Object::toString));
        assertEquals(0, api.changes(this, previous, places, true, Object::toString));
    }

    @Test
    void missingCuriosIsReportedToTheOptionalIntegration() {
        assertThrows(ClassNotFoundException.class, () -> new CuriosAccess(String.class));
    }

    @Test
    void partialApiIsRejectedAtLookup() {
        assertThrows(NoSuchMethodException.class, () ->
                new CuriosAccess(getClass(), getClass(), getClass(), Object.class));
    }
}
