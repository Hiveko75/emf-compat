package strm.touchnmotion.lookat;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;

import static org.junit.jupiter.api.Assertions.*;

class LookAtTest {
    @Test
    void coincidentEyesStayNeutralAndTargetsUseModelAxes() {
        var pivot = new Vec3(8, 41, -11);
        var frame = IKFrame.capture(new Matrix4f().scaling(1, -1, 1), pivot);
        assertArrayEquals(new float[2], LookAt.aim(frame, pivot));
        assertEquals(Math.PI / 4, LookAt.aim(frame, pivot.add(-1, 0, -1))[0], 1e-6);
        assertEquals(-Math.PI / 4, LookAt.aim(frame, pivot.add(0, 1, -1))[1], 1e-6);
    }

    @Test
    void neckClampsFirstAndTheBodyWaitsForFeet() {
        var state = new LookAt.State();
        float[] distant = {2, -2};
        LookAt.follow(state, distant, true, true, false, .1);
        assertEquals(LookAt.NECK_YAW, state.yaw.value, 1e-6);
        assertEquals(-LookAt.NECK_PITCH, state.pitch.value, 1e-6);
        assertTrue(state.turnTarget > 0);
        assertTrue(state.turn.value <= state.footing.upperLimit());
        assertTrue(state.weight.value > 0);
        LookAt.follow(state, new float[]{0, 0}, false, false, true, .1);
        assertEquals(0f, state.turnTarget);
        assertTrue(state.reading > 0);
        float reading = state.reading;
        LookAt.follow(state, null, false, true, false, .1);
        assertTrue(state.reading < reading);
    }
}
