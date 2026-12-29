package strm.touchnmotion.fright;

import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.interaction.Effector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FrightStateTest {
    private final Fright.State state = new Fright.State();

    private static ModelPart part() {
        return new ModelPart(List.of(), Map.of());
    }

    @Test
    void stanceFollowsFeetAndWaitsForArmAndChestMotionToSettle() {
        long late = 30_000_000_000L;
        assertFalse(Fright.advance(state, 0, true, true));
        state.level = FrightMotion.STRONG;
        assertTrue(Fright.advance(state, 100_000_000L, true, true));
        assertTrue(state.wary);
        state.feet.place(new Vector3f(1, 0, 1), new Vector3f(-1, 0, 1));
        Fright.orient(state, new Vector3f(-10, 0, 0), true, .1);
        assertEquals(-1f, state.sx);
        assertEquals(1.25f, state.yaw);
        assertTrue(state.stand > 0);
        assertTrue(Fright.advance(state, late, true, true));
        assertFalse(state.wary);
        state.feet.place(new Vector3f(), new Vector3f());
        assertTrue(Fright.advance(state, late, true, true));
        state.stand = 0;
        state.chestBehindZ = .09f;
        assertTrue(Fright.advance(state, late, true, true));
        state.chestBehindZ = 0;
        state.arms[2] = .7f;
        assertTrue(Fright.advance(state, late, true, true));
        state.arms[2] = 0;
        assertFalse(Fright.advance(state, late, true, true));
        assertSame(FrightMotion.Pose.NONE, state.pose);
        assertEquals(0, state.level);
    }

    @Test
    void anAirborneStartUsesTheClockAndAnIncompatiblePoseEndsIt() {
        state.level = FrightMotion.MEDIUM;
        assertTrue(Fright.advance(state, 150_000_000L, true, false));
        assertFalse(state.wary);
        Fright.orient(state, new Vector3f(1, 3, 0), false, .1);
        assertEquals(0f, state.yaw);
        assertEquals(-1f, state.sz);
        assertTrue(state.stand > 0);
        Fright.follow(state, 1, 2, 0);
        assertEquals(0, state.chestBehindX);
        Fright.follow(state, 1, 2, .02);
        assertTrue(state.chestBehindX > 0);
        assertTrue(state.armsBehindZ > 0);
        assertFalse(Fright.advance(state, 200_000_000L, false, false));
        assertArrayEquals(new float[4], state.chest);
        assertArrayEquals(new float[4], state.arms);
        assertEquals(0, state.armsBehindZ);
    }

    @Test
    void missingSupportPreventsTheHopAndAnApprovedLandingEndsOnTime() {
        var foot = new Vector3f();
        state.wary = true;
        state.grounded = true;
        assertFalse(Fright.willLeap(state, 0, .1f, name -> null, foot, foot));
        assertNull(state.leaps);
        assertFalse(Fright.willLeap(state, .2f, .1f, name -> null, foot, foot));
        assertEquals(Boolean.FALSE, state.leaps);
        state.leaps = true;
        assertTrue(Fright.willLeap(state, .2f, .1f, name -> fail(), foot, foot));
        state.in = .31f;
        assertFalse(Fright.willLeap(state, .2f, .1f, name -> fail(), foot, foot));
        state.wary = false;
        assertFalse(Fright.willLeap(state, .2f, .1f, name -> fail(), foot, foot));
    }

    @Test
    void aBusyArmKeepsItsAimAndOnlyGroundedPlayersLift() {
        Map<String, ModelPart> parts = new HashMap<>();
        for (String name : List.of("head", "hat", "body", "right_arm", "left_arm", "left_leg")) {
            parts.put(name, part());
        }
        state.pose = new FrightMotion.Pose(.2f, .1f, 0, .3f, .2f, .1f, 0, .12f, .5f, 1, .2f);
        state.grounded = true;
        Fright.poseParts(state, parts::get, arm -> arm == Effector.RIGHT_ARM);
        assertEquals(0f, parts.get("right_arm").xRot);
        assertEquals(-.4f, parts.get("left_arm").xRot, 1e-6);
        assertEquals(.2f, parts.get("body").yRot);
        assertEquals(.12f, parts.get("hat").yRot, 1e-6);
        assertEquals(-.8f, parts.get("head").y, 1e-6);
        assertEquals(-1f, parts.get("left_leg").y);
        state.grounded = false;
        Fright.poseParts(state, parts::get, arm -> arm == Effector.HEAD);
        assertEquals(.12f, parts.get("head").yRot, 1e-6);
        assertEquals(-1f, parts.get("left_leg").y);
        state.grounded = true;
        state.pose = FrightMotion.Pose.NONE;
        Fright.poseParts(state, name -> null, arm -> false);
        assertDoesNotThrow(() -> Fright.poseParts(state, parts::get, arm -> false));
    }
}
