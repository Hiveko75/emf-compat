package strm.touchnmotion.ride;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CannonMotionTest {
    private final Vector3f direction = new Vector3f(0, 0, 4);

    public Vector3f getGlobalFacing(float partial) { return direction; }
    public float getGlobalPosition(float partial) { return partial; }

    @Test
    void samplesDoNotMutateTheModVector() throws Exception {
        var access = CannonMotion.Access.TYPES.get(getClass());
        assertEquals(new Vector3f(0, 0, 1), access.direction(this, 0.25f));
        assertEquals(new Vector3f(0, 0, 4), direction);
        assertEquals(0.25f, access.origin(this, 0.25f));
        assertThrows(IllegalStateException.class, () -> CannonMotion.Access.TYPES.get(Object.class));
    }

    @Test
    void turningWithTheBoatDoesNotTriggerHandsButTurningTheBarrelDoes() {
        var motion = new CannonMotion();
        var straight = new Vector3f(0, 0, 1);
        assertFalse(motion.sample(straight, 0, -3));
        assertFalse(motion.sample(new Vector3f(straight).rotateY(-1), 1, -2));
        assertFalse(motion.sample(new Vector3f(straight).rotateY(0.005f), 0, -1));
        var turned = new Vector3f(1, 0, 0);
        assertTrue(motion.sample(turned, 0, 0));
        assertTrue(motion.sample(turned, 0, 1_499_999_999L));
        assertFalse(motion.sample(turned, 0, 1_500_000_000L));
    }
}
