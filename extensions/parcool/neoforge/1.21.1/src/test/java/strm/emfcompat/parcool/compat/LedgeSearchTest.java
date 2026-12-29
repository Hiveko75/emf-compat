package strm.emfcompat.parcool.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKResult;

import java.util.ArrayDeque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LedgeSearchTest {
    private static final Vec3 WALL = new Vec3(0, 0, 1);
    private static final BlockHitResult MISS = BlockHitResult.miss(Vec3.ZERO, Direction.UP, BlockPos.ZERO);
    private static final BlockHitResult FACE = new BlockHitResult(WALL, Direction.NORTH, BlockPos.ZERO, false);
    private static final BlockHitResult TOP = new BlockHitResult(WALL, Direction.UP, BlockPos.ZERO, false);

    @Test
    void lowerRayFindsAnEdgeAndTheNextProbePointsDownFromAboveTheShoulder() {
        var hits = new ArrayDeque<>(List.of(MISS, FACE, TOP));
        assertSame(TOP, LedgeSearch.top(hits, Vec3.ZERO, WALL, (queue, from, to) -> {
            switch (queue.size()) {
                case 3 -> assertEquals(1.2, to.z, 1e-6);
                case 2 -> assertEquals(-.4, from.y, 1e-6);
                case 1 -> {
                    assertEquals(1.22, from.z, 1e-6);
                    assertEquals(1, from.y, 1e-6);
                    assertEquals(-.8, to.y, 1e-6);
                }
                default -> fail();
            }
            return queue.removeFirst();
        }));
        assertTrue(hits.isEmpty());
    }

    @Test
    void cornerSearchRejectsSideFacesAndMisses() {
        var hits = new ArrayDeque<>(List.of(FACE, FACE, MISS, MISS, FACE, MISS, FACE, TOP));
        assertSame(TOP, LedgeSearch.top(hits, Vec3.ZERO, WALL, (queue, from, to) -> queue.removeFirst()));
        assertTrue(hits.isEmpty());
        assertNull(LedgeSearch.top(null, Vec3.ZERO, WALL, (ignored, from, to) -> MISS));
    }

    @Test
    void onlyAnExistingGripWithinReachIsRetained() {
        assertNull(LedgeSearch.retained(null, Vec3.ZERO));
        assertSame(WALL, LedgeSearch.retained(WALL, Vec3.ZERO));
        assertNull(LedgeSearch.retained(WALL.scale(1.001), Vec3.ZERO));
    }

    @Test
    void eachMissingArmClearsOnlyItsOwnSolution() {
        var right = new IKResult(1, 2, 3, 4, 5);
        var left = new IKResult(6, 7, 8, 9, 10);
        assertEquals(new ParCoolHandIK.Arms(true, 1, 2, 3, 4, false, 0, 0, 0, 0, 3, 5),
                ParCoolHandIK.combine(right, null, 3, 5));
        assertEquals(new ParCoolHandIK.Arms(false, 0, 0, 0, 0, true, 6, 7, 8, 9, -1, 10),
                ParCoolHandIK.combine(null, left, -1, 10));
    }
}
