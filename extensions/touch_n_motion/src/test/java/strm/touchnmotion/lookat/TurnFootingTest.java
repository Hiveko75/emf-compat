package strm.touchnmotion.lookat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TurnFootingTest {
    @Test
    void theMostDelayedFootStepsFirstAndBoundsChangeOnLanding() {
        var feet = new TurnFooting();
        assertTrue(feet.atRest(0, -1));
        assertFalse(feet.atRest(.3f, -1));
        assertFalse(feet.atRest(0, 0));
        assertEquals(0, feet.next(.3f, .4f, .1f));
        assertEquals(-.3f, feet.twist(1, .3f, 0, .5f));
        assertEquals(-.15f, feet.twist(0, .3f, 0, .5f), 1e-6);
        feet.land(0, .3f);
        assertFalse(feet.atRest(0, -1));
        assertEquals(1, feet.next(.3f, .4f, .1f));
        assertEquals(.3 - Math.toRadians(28), feet.lowerLimit(), 1e-6);
        assertEquals(Math.toRadians(28), feet.upperLimit(), 1e-6);
        feet.land(0, 0);
        feet.land(1, -.3f);
        assertFalse(feet.atRest(0, -1));
        feet.align(0);
        assertTrue(feet.atRest(0, -1));
    }

    @Test
    void aSettledTurnHasASmallerThresholdAndHomeResetsTinyOffsets() {
        var feet = new TurnFooting();
        assertEquals(-1, feet.next(.2f, .4f, .1f));
        assertEquals(0, feet.next(.2f, .2f, 0));
        assertEquals(-1, feet.next(.04f, .04f, 0));
        assertEquals(0, feet.next(.04f, 0, 0));
        assertEquals(-1, feet.next(.002f, 0, .08f));
        assertEquals(0f, feet.yaw(0));
        assertEquals(-1, feet.next(.002f, 0, 0));
        assertEquals(.002f, feet.yaw(0));
        assertEquals(.002f, feet.yaw(1));
    }
}
