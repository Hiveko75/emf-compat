package strm.touchnmotion.interaction;

import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static strm.touchnmotion.interaction.Effector.LEFT_ARM;
import static strm.touchnmotion.interaction.Effector.RIGHT_ARM;

class InteractionRuntimeTest {
    private final InteractionRuntime.PlayerState state = new InteractionRuntime.PlayerState();
    private final InteractionRuntime.Slot right = state.slots.get(RIGHT_ARM);
    private final InteractionRuntime.Slot left = state.slots.get(LEFT_ARM);
    private final ModelPart arm = new ModelPart(List.of(), Map.of());
    private final ModelPart torso = new ModelPart(List.of(), Map.of());
    private final Map<String, ModelPart> parts = Map.of("body", torso, "right_arm", arm);
    private final Map<String, float[]> base = Map.of("body", new float[6], "right_arm", new float[6]);

    private static Candidate offer(String name, float pitch, double fade) {
        return Candidate.single(name, Category.USE, 0, .6f, new Candidate.Timing(0, fade, 0),
                RIGHT_ARM, new float[]{pitch, 0});
    }

    private enum Holder implements InteractionProvider {
        LEVER, DOOR, HANDLE, LIGHT;

        @Override public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        @Override public boolean holdsBody() { return this != LIGHT; }
        @Override public boolean isEnabled() { return true; }
        @Override public void collect(InteractionContext context, List<Candidate> out) {}

        static Holder named(String name) {
            return valueOf(name.toUpperCase(java.util.Locale.ROOT));
        }
    }

    private void support(float frame, boolean main, boolean blocked) {
        InteractionRuntime.finishSupport(state, parts::get, base, frame, main, blocked,
                Holder::named);
    }

    @Test
    void existingOwnerWinsATieButAnOccupiedArmReleasesImmediately() {
        var current = offer("lever", 1, .2);
        var other = offer("button", -1, .2);
        assertFalse(InteractionRuntime.take(right, current, RIGHT_ARM, .1));
        assertEquals(1f, right.weight);
        assertNotSame(right.aim, current.aims().get(RIGHT_ARM));
        var both = List.of(other, current);
        assertSame(current, InteractionRuntime.resolve(state, both, Set.of()).get(RIGHT_ARM));
        assertTrue(InteractionRuntime.resolve(state, both, Set.of(RIGHT_ARM)).isEmpty());
        assertFalse(InteractionRuntime.take(right, current, RIGHT_ARM, .1));
        InteractionRuntime.release(right, .01, true, false, false, Map.of());
        assertNull(right.owner);
        assertFalse(right.releasing);
        assertEquals("occupied", right.releaseReason);
        assertEquals(0f, right.weight);
    }

    @Test
    void clearanceDisableAndZeroFadeDropTheDrawnPose() {
        InteractionRuntime.release(right, .1, false, false, false, Map.of());
        assertNull(right.owner);
        for (int reason = 0; reason < 3; reason++) {
            var owner = offer("paddle", .5f, reason == 0 ? 0 : .3);
            InteractionRuntime.take(right, owner, RIGHT_ARM, .1);
            InteractionRuntime.finishHand(right, arm, new float[6], false, true);
            InteractionRuntime.release(right, .01, false, reason == 1, reason == 2, Map.of());
            assertEquals(reason == 2 ? "clearance" : "target-lost", right.releaseReason);
            assertNull(right.owner);
            assertNull(right.finalRotation);
            assertNull(right.drawnRotation);
            assertNull(right.finalDelta);
        }
    }

    @Test
    void withdrawalAndReacquisitionStartFromTheLastDrawnPosition() {
        var owner = offer("lever", 1, .3);
        InteractionRuntime.take(right, owner, RIGHT_ARM, .1);
        arm.xRot = 1;
        arm.y = 4;
        InteractionRuntime.finishHand(right, arm, new float[6], false, true);
        float[] moved = {.25f, 0, 0, 0, 1, 0};
        InteractionRuntime.release(right, .3, false, false, false, Map.of("lever", "gone"));
        assertTrue(right.releasing);
        assertEquals("gone", right.releaseReason);
        float k = right.release.remaining();
        assertTrue(k > 0 && k < 1);
        InteractionRuntime.finishHand(right, arm, moved, false, true);
        assertEquals(.25f + .75f * k, arm.xRot, 1e-5);
        assertEquals(1 + 4 * k, arm.y, 1e-5);
        assertEquals(1f, right.finalRotation[0]);
        float previous = arm.xRot;
        assertTrue(InteractionRuntime.take(right, owner, RIGHT_ARM, .02));
        assertEquals(previous, right.finalRotation[0]);
        assertFalse(right.releasing);
        arm.xRot = 0;
        InteractionRuntime.finishHand(right, arm, moved, false, true);
        assertTrue(arm.xRot < previous && arm.xRot > 0);
        float drawn = arm.xRot;
        arm.xRot = 2;
        InteractionRuntime.finishHand(right, arm, moved, false, false);
        assertEquals(drawn, arm.xRot, 1e-5);
        assertTrue(InteractionRuntime.take(right, owner.withTarget("other"), RIGHT_ARM, .02));
        InteractionRuntime.release(right, 1, false, false, false, Map.of());
        InteractionRuntime.release(right, 1, false, false, false, Map.of());
        assertNull(right.owner);
    }

    @Test
    void changingProvidersBlendsAnglesAndPausingKeepsTheAbsoluteRotation() {
        InteractionRuntime.take(right, offer("grip", 3, .2), RIGHT_ARM, .1);
        assertTrue(InteractionRuntime.take(right, offer("hold", -3, .2), RIGHT_ARM, .01));
        assertTrue(right.aim[0] > 3 && right.aim[0] < 3.3);
        arm.xRot = .65f;
        InteractionRuntime.finishHand(right, arm, new float[6], false, true);
        arm.xRot = -1;
        InteractionRuntime.finishHand(right, arm, new float[]{.2f, 0, 0, 0, 0, 0}, true, false);
        assertEquals(.65f, arm.xRot, 1e-5);
        right.finalRotation = null;
        InteractionRuntime.finishHand(right, arm, new float[]{.2f, 0, 0, 0, 0, 0}, true, false);
        assertEquals(.85f, arm.xRot, 1e-5);
    }

    @Test
    void supportReplaysOnceWithoutReplacingTheArmsRotation() {
        right.owner = "lever";
        left.owner = "door";
        torso.xRot = .4f;
        arm.xRot = 1;
        arm.x = 2;
        support(1, true, false);
        assertEquals("door", state.bodyOwner);
        torso.xRot = 0;
        support(1, true, false);
        support(2, false, false);
        assertEquals(1f, state.bodyFrame);
        state.paused = true;
        arm.xRot = -.5f;
        arm.x = 0;
        support(2, true, false);
        assertEquals(.4f, torso.xRot, 1e-5);
        assertEquals(-.5f, arm.xRot);
        assertEquals(2f, arm.x);
        state.paused = false;
        right.owner = "door";
        InteractionRuntime.release(right, .05, false, false, false, Map.of());
        InteractionRuntime.release(left, .02, false, false, false, Map.of());
        support(3, true, false);
        assertEquals(.4f * left.release.supportRemaining(), torso.xRot, 1e-5);
        support(4, false, true);
        assertEquals("door", state.bodyOwner);
        support(4, true, true);
        assertTrue(state.bodyDelta.isEmpty());
        assertNull(state.bodyOwner);
    }

    @Test
    void noPriorRotationIsNeededToReacquireAnUnrenderedHold() {
        var pickup = offer("hold", .2f, .4);
        InteractionRuntime.take(right, pickup, RIGHT_ARM, .1);
        InteractionRuntime.release(right, .01, false, false, false, Map.of());
        assertNull(right.finalDelta);
        assertTrue(InteractionRuntime.take(right, pickup, RIGHT_ARM, .02));
        assertFalse(right.releasing);
        right.weight = 0;
        InteractionRuntime.finishHand(right, arm, new float[6], false, true);
        assertNull(right.finalDelta);
        assertNotNull(right.drawnRotation);
        assertFalse(InteractionRuntime.take(right, pickup.withTarget(1), RIGHT_ARM, .1));
        assertEquals(1f, right.weight);
    }

    @Test
    void missingCopiesLeaveTheStoredPoseUntouched() {
        right.owner = "handle";
        torso.xRot = .2f;
        support(1, true, false);
        state.paused = true;
        InteractionRuntime.finishSupport(state, name -> null, Map.of("body", new float[6], "head", new float[6]),
                2, false, false, name -> null);
        assertEquals(1f, state.bodyFrame);
        assertEquals(.2f, state.bodyDelta.get("body")[0], 1e-5);
        state.paused = false;
        right.releasing = true;
        right.owner = "another";
        support(3, true, false);
        assertTrue(state.bodyDelta.isEmpty());
    }

    @Test
    void replacementModelsCannotInheritMissingParts() {
        right.owner = "lever";
        support(1, true, false);
        assertEquals(2, state.bodyDelta.size());
        InteractionRuntime.finishSupport(state, name -> null, Map.of("body", new float[6]), 2, true, false,
                Holder::named);
        assertTrue(state.bodyDelta.isEmpty());
        support(3, true, false);
        right.owner = "light";
        support(4, true, false);
        assertNull(state.bodyOwner);
        assertTrue(state.bodyDelta.isEmpty());
        right.owner = "lever";
        support(5, true, false);
        right.owner = null;
        support(6, true, false);
        assertNull(state.bodyOwner);
    }
}
