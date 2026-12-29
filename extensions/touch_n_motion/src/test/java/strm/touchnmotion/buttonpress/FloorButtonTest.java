package strm.touchnmotion.buttonpress;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;

import static org.junit.jupiter.api.Assertions.*;

class FloorButtonTest {
    private final IKFrame frame = IKFrame.capture(new Matrix4f().scaling(1, -1, 1), new Vec3(23, 7, -6));

    private ButtonPress.Foot choose(float x, float z, Boolean last) {
        return ButtonPress.Foot.choose(frame, frame.jointWorld(new Vector3f(x, 23, z)), last);
    }

    @Test
    void tiesKeepThePreviousFootButNeverCrossTheOtherLeg() {
        assertTrue(choose(0, -2, null).right());
        assertFalse(choose(0, -2, false).right());
        assertTrue(choose(0, -2, true).right());
        assertTrue(choose(-2, -2, false).right());
        assertFalse(choose(2, -2, true).right());
        assertNull(choose(0, 2, null));
        assertNull(choose(0, -11, null));
    }

    @Test
    void higherClearanceLiftsTheSoleWithoutChangingTheHorizontalReach() {
        var button = choose(2, -2, null);
        assertEquals(11, button.top(), 1e-5);
        float[] low = button.leg(0);
        float[] high = button.leg(2);
        assertTrue(low[0] < 0);
        assertEquals(low[0], high[0]);
        assertEquals(low[2] + 2, high[2], 1e-5);
        assertEquals(low[3], high[3]);
        assertEquals(low[4], high[4]);
    }
}
