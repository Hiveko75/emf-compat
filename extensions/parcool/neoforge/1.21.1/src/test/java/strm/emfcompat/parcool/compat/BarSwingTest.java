package strm.emfcompat.parcool.compat;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BarSwingTest {
    private static final Vec3 AXIS = new Vec3(1, 0, 0);
    private static final Vec3 CENTER = new Vec3(4, 2, 1);

    @Test
    void otherHandWaitsUntilTheMovingHandHasGrippedAgain() {
        var right = new BarSwing();
        var left = new BarSwing();
        right.advance(CENTER, AXIS, 4, null, 0, 0, 0);
        left.advance(CENTER, AXIS, 4, right, 0, 0, 0);
        var ahead = right.advance(CENTER, AXIS, 4.5, left, 1, 1, .5f);
        assertEquals(4.9, ahead.x, 1e-6);
        assertTrue(right.released());
        assertEquals(.3f, right.phase());
        assertEquals(CENTER, left.advance(CENTER, AXIS, 4.5, right, 1, 0, 0));
        assertFalse(left.released());
        assertEquals(1f, right.angleX(.8f), 1e-6f);
        assertEquals(.5f, right.angleZ(-1), 1e-6f);

        right.advance(CENTER, AXIS, 4.775, left, 250_000_001, 0, 0);
        assertEquals(.65f, right.phase(), 1e-6f);
        assertEquals((BarSwing.HANGING_X + .8f) / 2, right.angleX(.8f), 1e-6f);
        assertEquals(-.5f, right.angleZ(-1), 1e-6f);
        assertEquals(5.5, right.advance(CENTER, AXIS, 5.1, left, 300_000_000, 0, 0).x, 1e-6);
        assertEquals(0f, right.phase());
        left.advance(CENTER, AXIS, 5.1, right, 300_000_000, 0, 0);
        assertTrue(left.released());
    }

    @Test
    void reversingOrChangingBarHeightEndsTheSwing() {
        var hand = new BarSwing();
        hand.advance(CENTER, AXIS, 4, null, 0, 0, 0);
        assertEquals(3.1, hand.advance(CENTER, AXIS, 3.5, null, 1, 6.4f, 0).x, 1e-6);
        assertEquals(6.4f - (float) (2 * Math.PI), hand.angleX(-6.4f), 1e-6f);
        assertEquals(CENTER, hand.advance(CENTER, AXIS, 3.7, null, 2, 0, 0));
        assertFalse(hand.released());
        hand.advance(CENTER, AXIS, 3.5, null, 3, 0, 0);
        var higher = CENTER.add(0, .3, 0);
        assertEquals(higher, hand.advance(higher, AXIS, 4, null, 4, 0, 0));
        assertFalse(hand.released());
    }
}
