package strm.touchnmotion.interaction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.transport.aeronautics.AeronauticRopes;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SubLevelsTest {
    @Test
    void ordinaryWorldUsesIdentityTransformsWithoutSable() {
        Vec3 point = new Vec3(12345678.25, 30, -7890.125);
        SubLevels.Space world = SubLevels.at(null, BlockPos.ZERO);
        assertSame(SubLevels.WORLD, world);
        assertSame(world, SubLevels.tracking(null));
        assertEquals(List.of(world), SubLevels.around(null, new AABB(1, 2, 3, 5, 6, 7)));
        assertSame(point, SubLevels.toWorld(null, BlockPos.ZERO, point));
        assertSame(world, world.refresh());
        assertTrue(world.same(world));
        assertFalse(world.same(null));
        assertTrue(world.isWorld());
        assertTrue(world.valid());
        assertSame(point, world.tickToWorld(point));
        assertSame(point, world.tickToLocal(point));
        assertSame(point, world.tickDirectionToWorld(point));
        assertSame(point, world.toWorld(point));
        assertSame(point, world.toLocal(point));
        assertSame(point, world.directionToWorld(point));
        assertSame(point, world.directionToLocal(point));
    }

    @Test
    void stretchedRayIsRejectedBeforeTouchingTheLevel() {
        Vec3 end = new Vec3(10000000, 20, 40);
        var miss = SubLevels.WORLD.clipLocal(null, Vec3.ZERO, end, 2, null, null);
        assertEquals(HitResult.Type.MISS, miss.getType());
        assertEquals(end, SubLevels.hitInWorld(null, miss));
        assertEquals(BlockPos.containing(end), miss.getBlockPos());
    }

    @Test
    void withoutSimulatedNoPlayerOrFrameIsNeededForARopeSearch() {
        assertNull(AeronauticRopes.find(null, null, List.of(SubLevels.WORLD), true));
        assertNull(AeronauticRopes.find(null, null, List.of(SubLevels.WORLD), false, .5));
    }
}
