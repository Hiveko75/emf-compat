package strm.emfcompat.hackersandslashers.compat;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BodyBridgeTest {
    private static final UUID PLAYER = UUID.randomUUID();

    public static boolean offer(UUID id, float pitch, float yaw, float roll, boolean planted) {
        if (pitch < 0) throw new IllegalStateException();
        return PLAYER.equals(id) && pitch == .5f && yaw == -.25f && roll == .75f && planted;
    }

    @Test
    void passesEachRotationAndUsesTheCurrentPlantedState() {
        var offer = BodyBridge.resolve(name -> {
            assertEquals("strm.touchnmotion.compat.CombatBody", name);
            return BodyBridgeTest.class;
        });
        assertNotNull(offer);
        assertTrue(BodyBridge.invoke(offer, PLAYER, .5f, -.25f, .75f, true));
        assertFalse(BodyBridge.invoke(offer, PLAYER, .5f, -.25f, .75f, false));
        assertFalse(BodyBridge.invoke(offer, PLAYER, -1, 0, 0, true));
        assertTrue(BodyBridge.invoke(offer, PLAYER, .5f, -.25f, .75f, true));
    }

    @Test
    void withoutTheOptionalHookTheOriginalAnimationKeepsTheLegs() {
        assertNull(BodyBridge.resolve(name -> Object.class));
        assertNull(BodyBridge.resolve(name -> { throw new ClassNotFoundException(name); }));
        assertFalse(BodyBridge.offer(PLAYER, 0, 0, 0, true));
    }
}
