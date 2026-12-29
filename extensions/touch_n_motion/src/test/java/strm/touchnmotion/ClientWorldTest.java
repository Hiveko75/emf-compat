package strm.touchnmotion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClientWorldTest {
    private int resets;

    @Test
    void changesUseIdentityAndLogoutStillClearsWithoutALevel() {
        var world = new ClientWorld(() -> resets++);
        Object first = new java.util.ArrayList<>();
        world.observe(null);
        assertEquals(0, resets);
        world.observe(first);
        world.observe(first);
        assertEquals(1, resets);
        world.observe(new java.util.ArrayList<>());
        assertEquals(2, resets);
        world.observe(null);
        assertEquals(3, resets);
        world.disconnect();
        world.observe(null);
        assertEquals(4, resets);
        world.observe(first);
        world.disconnect();
        world.observe(first);
        assertEquals(7, resets);
    }

    @Test
    void interruptedCleanupDoesNotMarkTheNewWorldAsReady() {
        var world = new ClientWorld(() -> {
            if (++resets == 1) throw new IllegalStateException();
        });
        Object level = new Object();
        assertThrows(IllegalStateException.class, () -> world.observe(level));
        world.observe(level);
        world.observe(level);
        assertEquals(2, resets);
    }
}
