package strm.touchnmotion.footgrounding.compat;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TerrainBalanceTest {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private final IKFrame frame = IKFrame.capture(new Matrix4f().scaling(1, -1, 1), new Vec3(0, 1.5, 0));
    private final TerrainBalance balance = new TerrainBalance();
    private final Set<Vec3> probes = new HashSet<>();

    private TerrainBalance.Floor floor(Vec3 foot) {
        assertTrue(probes.add(foot), "Repeated floor probe at " + foot);
        return new TerrainBalance.Floor(foot, UP, 0);
    }

    @Test
    void fullFloorStopsAfterTheInnerSquareAndLeavesThePoseAlone() {
        balance.scan(frame, Vec3.ZERO, 0, this::floor);
        float[] pose = {1.5f, 0, 0, -2, 0, 0};
        balance.balance(pose, null, 0, 0);
        assertEquals(81, probes.size());
        assertEquals(0, balance.narrow());
        assertFalse(balance.needsSoleContact());
        assertEquals(0, balance.contactDrop());
        assertArrayEquals(pose, balance.pose(pose, true));
        assertNull(balance.pose(null, false));
        assertEquals(new Vector3f(), balance.hip(new Vector3f(), false));
        assertArrayEquals(new float[4], balance.hint(0), 1e-6f);
    }

    @Test
    void aFenceAtTheEdgeExpandsOnceAndUsesTheVisibleTopForContact() {
        balance.scan(frame, Vec3.ZERO, 0, foot -> {
            floor(foot);
            if (foot.x < 0.35 || foot.x > 0.5) return null;
            return new TerrainBalance.Floor(foot.subtract(0, 0.5, 0), UP, 0);
        });
        float[] pose = {1.5f, 0, 0, -2, 0, 0};
        balance.balance(pose, null, 0, 0);
        assertEquals(289, probes.size());
        assertTrue(balance.narrow() > 0);
        assertTrue(balance.needsSoleContact());
        assertEquals(8 / 0.9375, balance.contactDrop(), 1e-5);
        assertTrue(balance.hip(new Vector3f(), true).x > 0);
        assertTrue(balance.pose(pose, true)[0] < pose[0]);
        assertEquals(1.5f, pose[0]);
        assertTrue(balance.hint(0)[3] > 0);
        assertTrue(balance.hint(1)[3] < 0);
        balance.reset();
        assertNull(balance.deck());
        assertFalse(balance.needsSoleContact());
        assertEquals(0, balance.contactDrop());
        assertEquals(0, balance.narrow());
        assertArrayEquals(pose, balance.pose(pose, false));
    }

    @Test
    void centredBeamDoesNotExpandAndWalkingLeavesTheStrideFree() {
        balance.scan(frame, Vec3.ZERO, 0, foot -> {
            floor(foot);
            return foot.x == 0 ? new TerrainBalance.Floor(foot, UP, 0) : null;
        });
        balance.balance(null, null, 1, 0);
        assertEquals(81, probes.size());
        assertEquals(1, balance.narrow());
        assertEquals(0, balance.hip(new Vector3f(), true).z, 1e-5);
        balance.balance(null, null, 0, 0.1);
        assertNotEquals(0f, balance.hip(new Vector3f(), true).z);
    }

    @Test
    void rampAndSteppedTreadsUseTheirNormalAndHeightsRespectively() {
        balance.scan(frame, Vec3.ZERO, 0, foot -> new TerrainBalance.Floor(foot, new Vec3(0, 1, 0.1), 0));
        balance.balance(null, null, 0, 0);
        assertEquals(-Math.atan(0.1), balance.hint(0)[0], 1e-5);
        balance.scan(frame, Vec3.ZERO, 0, foot -> {
            double y = foot.z > 0 ? 0.25 : 0;
            return new TerrainBalance.Floor(foot.add(0, y, 0), UP, y);
        });
        balance.balance(null, null, 0, 0);
        assertTrue(balance.hint(0)[0] > 0);
        balance.scan(frame, Vec3.ZERO, 0, foot -> new TerrainBalance.Floor(foot.add(0, -1, 0), UP, -1));
        balance.balance(null, null, 0, 0);
        assertArrayEquals(new float[4], balance.hint(0), 1e-6f);
    }
}
