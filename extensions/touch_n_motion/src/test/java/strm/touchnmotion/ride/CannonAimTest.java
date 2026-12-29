package strm.touchnmotion.ride;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CannonAimTest {
    private static void grips(Vec3 origin, Vector3f facing, Vec3 right, Vec3 left) {
        Vec3[] hands = CannonAim.breechGrips(origin, facing, (float) Math.PI / 2);
        assertEquals(2, hands.length);
        assertEquals(0, hands[0].distanceTo(right), 1e-6);
        assertEquals(0, hands[1].distanceTo(left), 1e-6);
    }

    @Test
    void horizontalBarrelUsesTheCannonHeadingAndTheMovingOrigin() {
        grips(new Vec3(3, 5, 7), new Vector3f(0, 0, 1),
                new Vec3(2.8, 5.12, 6.58), new Vec3(3.2, 5.12, 6.58));
    }

    @Test
    void verticalBarrelUsesTheBoatHeading() {
        grips(Vec3.ZERO, new Vector3f(0, 1, 0), new Vec3(0, -.3, -.2), new Vec3(0, -.3, .2));
    }
}
