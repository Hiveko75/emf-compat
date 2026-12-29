package strm.touchnmotion.plantreach;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PlantSurfaceTest {
    private static final AABB PLAYER = new AABB(-.2, 0, -.2, .2, 2, .2);
    private static final Vec3 FROM = new Vec3(0, 1, 0);
    private static final Vec3 SIDE = new Vec3(1, 0, 0);
    private static final Vec3 AHEAD = new Vec3(0, 0, 1);

    private static PlantReach.Surface nearest(Map<BlockPos, AABB> plants, Vec3 previous) {
        return PlantReach.nearest(PLAYER, plants, FROM, Vec3.ZERO, Vec3.ZERO, SIDE, AHEAD, 0, 1, previous);
    }

    private static Vec3 inside(AABB plant) {
        return PlantReach.nearestInField(PLAYER, Map.of(BlockPos.ZERO, plant),
                FROM, Vec3.ZERO, Vec3.ZERO, SIDE, AHEAD, 0, 1);
    }

    @Test
    void solvesTheArmInModelSpaceAndDropsSupportDuringBriefGaps() {
        var frame = IKFrame.capture(new Matrix4f().scaling(1.6f, -1.6f, -1.6f), FROM);
        var shoulder = new Vector3f();
        var plant = new AABB(.4, 0, -.2, 1, .7, .2);
        var plants = Map.of(BlockPos.ZERO, plant);
        var beside = new BlockPos(-1, 0, 0);
        var reach = PlantReach.reach(PLAYER, beside, plants, frame, shoulder, 1, null);
        assertNotNull(reach);
        assertSame(plant, reach.box());
        assertTrue(Float.isFinite(reach.pitch()));
        assertTrue(Float.isFinite(reach.yaw()));
        var lingering = reach.withoutSupport();
        assertNull(lingering.box());
        assertEquals(reach.point(), lingering.point());
        var inside = PlantReach.reach(PLAYER, BlockPos.ZERO, plants, frame, shoulder, 1, reach.point());
        assertNotNull(inside);
        assertNull(inside.box());
        assertNull(PlantReach.reach(PLAYER, beside, Map.of(), frame, shoulder, 1, null));
        assertNull(PlantReach.reach(PLAYER, beside, plants, frame, shoulder, 0, null));
    }

    @Test
    void equalCropTopsJoinAtTheSeamAndNeverBraceTheHand() {
        var north = new AABB(0, 0, -1, 1, 1, 0);
        var south = new AABB(0, 0, 0, 1, 1, 1);
        var plants = Map.of(BlockPos.ZERO, south, new BlockPos(0, 0, -1), north);
        assertNull(nearest(Map.of(BlockPos.ZERO, south), null));
        var target = nearest(plants, new Vec3(.4, 0, 0));
        assertNotNull(target);
        assertNull(target.box());
        assertEquals(Math.sin(Math.toRadians(32)), target.point().x, 1e-8);
        assertEquals(1, target.point().distanceTo(FROM), 1e-8);
        assertEquals(0, target.point().z);
        assertNull(nearest(Map.of(BlockPos.ZERO, south, new BlockPos(0, 0, -1),
                new AABB(0, 0, -1, 1, .7, 0)), null));
    }

    @Test
    void aSeparatePlantSuppliesItsExactSupportBox() {
        AABB plant = new AABB(.4, 0, -.2, 1, .8, .2);
        var target = nearest(Map.of(BlockPos.ZERO, plant), null);
        assertNotNull(target);
        assertSame(plant, target.box());
        assertEquals(.4, target.point().x, 1e-8);
        assertNull(nearest(Map.of(), null));
        assertNull(nearest(Map.of(BlockPos.ZERO, new AABB(.4, 0, 0, 1, .8, .2)
                .move(10, 0, 0)), null));
    }

    @Test
    void densePlantsMustExtendBeyondTheBodyOnTheCorrectSide() {
        Vec3 reached = inside(new AABB(-.1, 0, -.1, .8, .8, .1));
        assertNotNull(reached);
        assertTrue(reached.x >= .25 && reached.x < .28);
        assertEquals(.75, reached.y, 1e-8);
        assertNull(inside(new AABB(-.1, 0, -.1, .1, .8, .1)));
        assertNull(inside(new AABB(-.8, 0, -.1, -.4, .8, .1)));
        assertNull(inside(new AABB(.4, 0, -.7, .8, .8, -.3)));
        assertNull(inside(new AABB(.4, -2, -.1, .8, -.1, .1)));
        assertNull(inside(new AABB(.4, 1.1, -.1, .8, 1.8, .1)));
        assertNull(inside(new AABB(1.3, 0, -.1, 1.5, 1, .1)));
    }
}
