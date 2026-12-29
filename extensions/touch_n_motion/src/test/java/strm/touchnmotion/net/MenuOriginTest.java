package strm.touchnmotion.net;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MenuOriginTest {
    private final MenuOrigin<String> origin = new MenuOrigin<>();

    @Test
    void acceptedClickBelongsToOnlyOneOpening() {
        origin.used("chest", 10);
        assertFalse(origin.watch(-1, 11));
        assertTrue(origin.watch(1, 12));
        assertEquals("chest", origin.current());
        assertFalse(origin.watch(1, 40));
        assertEquals("chest", origin.current());
        assertFalse(origin.watch(-1, 41));
        assertNull(origin.current());
        assertTrue(origin.watch(2, 42));
        assertNull(origin.current());
    }

    @Test
    void replacementMenuCannotReusePendingClickInsideTheWindow() {
        origin.used("chest", 100);
        origin.watch(1, 100);
        assertTrue(origin.watch(2, 101));
        assertNull(origin.current());
        origin.used("barrel", 102);
        origin.watch(3, 122);
        assertEquals("barrel", origin.current());
    }

    @Test
    void invalidTimeAndDisconnectClearAssociations() {
        for (long tick : new long[]{9, 31}) {
            origin.used("chest", 10);
            assertTrue(origin.watch(1, tick));
            assertNull(origin.current());
            origin.reset();
        }
        origin.used("chest", 10);
        origin.reset();
        origin.watch(1, 10);
        assertNull(origin.current());
    }
}
