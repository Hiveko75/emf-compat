package strm.touchnmotion.ride;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BreechTargetsTest {
    @Test
    void fadeTracksTheBoatWithoutAccumulatingRotation() {
        var hands = new BreechTargets();
        assertFalse(hands.present());
        float quarter = (float) Math.PI / 2;
        hands.capture(quarter, 1, 0.3, 0, -1, 0.4, 0);
        assertTrue(hands.present());
        assertEquals(1, hands.right(quarter).x, 1e-6);
        assertEquals(-1, hands.left(quarter).x, 1e-6);
        for (int frame = 0; frame < 5; frame++) {
            assertEquals(-1, hands.right(0).z, 1e-6);
            assertEquals(1, hands.left(0).z, 1e-6);
            assertEquals(0.3, hands.right(0).y, 1e-6);
        }
        hands.clear();
        assertFalse(hands.present());
    }
}
