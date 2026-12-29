package strm.touchnmotion.lookat;

import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.torso.Stride;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TurnFootingTest {
    @Test
    void aStepTracksTheTurningBodyUntilLandingAndWalkingCancelsTheNextOne() {
        var feet = new TurnFooting();
        var stride = new Stride();
        ModelPart[] legs = {new ModelPart(List.of(), Map.of()), new ModelPart(List.of(), Map.of())};
        legs[0].x = -2;
        legs[1].x = 2;
        feet.advance(stride, legs, true, 0, 0, 0, .1);
        assertEquals(-1, stride.stepping);
        feet.advance(stride, legs, true, .3f, .4f, .1, .1);
        assertEquals(0, stride.stepping);
        assertTrue(stride.feet[1].length() > 0);
        assertEquals(0f, feet.yaw(0));
        feet.advance(stride, legs, true, .4f, .4f, 0, .18);
        assertEquals(-1, stride.stepping);
        assertEquals(.4f, feet.yaw(0));
        feet.advance(stride, legs, true, .4f, .4f, 0, .03);
        assertEquals(1, stride.stepping);
        feet.advance(stride, legs, false, .2f, .1f, 0, .05);
        assertEquals(-1, stride.stepping);
        assertEquals(.2f, feet.yaw(0));
        assertEquals(.2f, feet.yaw(1));
    }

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
