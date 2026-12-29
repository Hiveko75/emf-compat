package strm.touchnmotion.torso;

import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LowReachTest {
    private static ModelPart part(float x, float y) {
        ModelPart part = new ModelPart(List.of(), Map.of());
        part.setPos(x, y, 0);
        return part;
    }

    @Test
    void bothContactModesBlendBackToTheOriginalPose() {
        var state = new LowReach.State();
        assertFalse(state.active());
        state.followSeconds = 0;
        var hips = new Vector3f(0, 12, 0);
        var right = part(-5, 2);
        var left = part(5, 2);
        var target = new Vector3f(-8, 17, -11);
        state.update(hips, right, target, null, null, 1, .02);
        assertTrue(state.active());
        assertTrue(state.shift.length() <= 3.5001f);
        assertEquals(1f, state.turn.lengthSquared(), 1e-5);
        var other = new Vector3f(7, 16, -10);
        state.update(hips, right, target, left, other, .7f, .02);
        assertTrue(state.active());
        assertTrue(state.shift.isFinite());
        assertEquals(1f, state.turn.lengthSquared(), 1e-5);
        state.update(hips, right, target, null, null, 0, .02);
        assertFalse(state.active());
        assertEquals(new Vector3f(-8, 17, -11), target);
        assertEquals(new Vector3f(7, 16, -10), other);
    }

    @Test
    void aGroundedTurnMovesTheBodyWhilePreservingHeadAndHatRotations() {
        var state = new LowReach.State();
        var hips = new Vector3f(0, 12, 0);
        var right = part(-2, 12);
        var left = part(2, 12);
        var head = part(0, 0);
        var hat = part(0, 0);
        var body = part(0, 0);
        var parts = Map.of("body", body, "head", head, "hat", hat);
        head.setRotation(.2f, .3f, .4f);
        hat.setRotation(.1f, .2f, .3f);
        LowReach.carry(parts::get, state, hips, right, left);
        assertEquals(0f, body.xRot);
        state.turn.set(new Quaternionf().rotationX(.25f));
        assertTrue(state.active());
        LowReach.carry(parts::get, state, hips, right, left);
        assertNotEquals(0f, body.xRot);
        assertEquals(.2f, head.xRot);
        assertEquals(.2f, hat.yRot);
        assertEquals(body.z, head.z, 1e-6);
        assertEquals(head.z, hat.z, 1e-6);
        assertEquals(12f, right.y, 1e-5);
        assertEquals(12f, left.y, 1e-5);
    }
}
