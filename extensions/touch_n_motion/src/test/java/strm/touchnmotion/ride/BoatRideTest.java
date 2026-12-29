package strm.touchnmotion.ride;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoatRideTest {
    @Test
    void aimingFollowsTheBoatDuringReleaseAndDismountClearsThePose() {
        var state = new BoatRide.State();
        var origin = new Vec3(42, 60, -8);
        assertEquals(0f, state.aimAt(null, origin, 0, .1));
        var grips = new Vec3[]{origin.add(1, 2, 0), origin.add(-1, 2, 0)};
        float aiming = state.aimAt(grips, origin, 0, .5);
        assertTrue(aiming > .9f);
        float release = state.aimAt(null, origin, 1, .05);
        assertTrue(release > 0 && release < aiming);
        assertEquals(1, state.breech.right(0).x, 1e-6);
        assertEquals(-1, state.breech.left(0).x, 1e-6);
        state.riding = true;
        state.seated = 1;
        state.balance(new Vector3f(-5, 2, -8), new Vector3f(5, 2, -6), 1, 1);
        assertEquals(.22f, state.pitch.value, 1e-5);
        assertEquals(0f, state.roll.value, 1e-5);
        assertEquals(0f, state.yaw.value, 1e-5);
        state.clear();
        assertFalse(state.riding);
        assertFalse(state.breech.present());
        assertEquals(0f, state.aim);
        assertEquals(0f, state.seated);
        assertEquals(0f, state.pitch.value);
        assertEquals(0f, state.pitch.velocity);
    }

    @Test
    void aSinglePaddleReleasesTheOtherHandAndTurnsTheChest() {
        var state = new BoatRide.State();
        state.resting[0] = true;
        state.strokes[0].update(true, 1, -3, 0, 3, 0);
        state.strokes[0].update(true, .1, 3, 0, 3, 0);
        assertEquals(0f, state.restWeight(0));
        assertFalse(state.resting[0]);
        assertTrue(state.restWeight(1) > .99f);
        var right = new Vector3f(-5, 2, -6);
        var left = new Vector3f(5, 2, -6);
        state.balance(right, left, 0, .2);
        assertTrue(state.yaw.value < 0);
        assertTrue(state.roll.value > 0);
        assertEquals(right, state.handle[0]);
        assertEquals(left, state.handle[1]);
        state.clear();
        assertEquals(0f, state.strokes[0].rowing());
        assertEquals(0f, state.strokes[0].load());
        assertEquals(0f, state.restWeight(1));
    }

    @Test
    void missedReachAndAimTakePriorityOverThePaddles() {
        assertEquals("out-of-reach", BoatRide.action(false, 1, true));
        assertEquals("aim", BoatRide.action(true, .51f, true));
        assertEquals("row", BoatRide.action(true, .5f, true));
        assertEquals("hold", BoatRide.action(true, 0, false));
    }
}
