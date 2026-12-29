package strm.emfcompat.parcool.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CarryAccessTest {
    record Data(boolean isCarrying) {}

    public static Data getCarryData(String player) {
        if ("broken".equals(player)) throw new IllegalStateException();
        return "absent".equals(player) ? null : new Data("block".equals(player));
    }

    public static boolean isPlayerGrabbing(String player) {
        if ("invalid".equals(player)) throw new IllegalStateException();
        return "broken".equals(player) || "structure".equals(player);
    }

    @Test
    void failuresAndMissingDataLeaveTheOtherApiUsable() {
        var access = new CarryAccess(String.class, this::getClass, this::getClass);
        assertFalse(access.handsFull(null));
        assertFalse(access.handsFull("empty"));
        assertTrue(access.handsFull("block"));
        assertTrue(access.handsFull("structure"));
        assertTrue(access.handsFull("broken"));
        assertFalse(access.handsFull("absent"));
        assertFalse(access.handsFull("invalid"));
    }

    @Test
    void eitherModMayBeMissing() {
        var carry = new CarryAccess(String.class, this::getClass, () -> { throw new NoClassDefFoundError(); });
        assertTrue(carry.handsFull("block"));
        assertFalse(carry.handsFull("structure"));
        var grab = new CarryAccess(String.class, () -> Object.class, this::getClass);
        assertTrue(grab.handsFull("structure"));
        assertFalse(grab.handsFull("block"));
    }
}
