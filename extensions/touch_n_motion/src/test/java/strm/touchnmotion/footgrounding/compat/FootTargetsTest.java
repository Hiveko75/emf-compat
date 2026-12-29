package strm.touchnmotion.footgrounding.compat;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.footgrounding.compat.FootGrounding.Reach;
import strm.touchnmotion.footgrounding.compat.FootGrounding.StepChoice;
import strm.touchnmotion.footgrounding.compat.FootGrounding.Stride;
import strm.touchnmotion.footgrounding.compat.FootGrounding.Targets;

import static org.junit.jupiter.api.Assertions.*;

class FootTargetsTest {
    @Test
    void loweringUsesReachableFloorAndIgnoresNegativeModelOffsets() {
        var flat = new Targets();
        assertEquals(9f, flat.ground(-2f, .4f, 0));
        assertEquals(0f, flat.lower);
        assertEquals(0f, flat.hipRight);
        assertTrue(flat.level());
        assertEquals("flat", flat.decided);
        var edge = new Targets();
        edge.ground(24, 4, 0);
        assertEquals(4f, edge.lower);
        assertFalse(edge.level());
        var drop = new Targets();
        drop.ground(14, 14, 0);
        assertFalse(drop.level());
        assertEquals(0f, drop.lower);
        var cap = new Targets();
        assertEquals(12.1f, cap.ground(12, 12, 12), 1e-5);
        assertEquals(12f, cap.lower);
        assertEquals("lowered", cap.decided);
    }

    @Test
    void walkingAndReachingRespectTheStepLimits() {
        var feet = new Targets();
        float limit = feet.ground(10, 10, 0);
        assertEquals(9f, feet.lower);
        feet.walking(new Stride(3, 5), 14, limit);
        assertEquals("stride", feet.decided);
        assertTrue(feet.striding);
        assertEquals(3f, feet.footRight);
        assertEquals(5f, feet.footLeft);
        assertEquals(9f, feet.lower);
        feet.raise(null);
        assertEquals("stride", feet.decided);
        feet.raise(new Reach(true, .4f, .1f, -4f, 5));
        assertArrayEquals(new float[]{.4f, .1f}, feet.reachRight);
        assertEquals(10f, feet.plantRight);
        assertEquals("reach-R", feet.decided);
        feet.raise(new Reach(false, .7f, -.1f, 4f, 5));
        assertArrayEquals(new float[]{.7f, -.1f}, feet.reachLeft);
        assertEquals(5f, feet.plantLeft);
        assertEquals("reach-L", feet.decided);
        feet.lid(0, 0);
        assertEquals("reach-L", feet.decided);
        feet.lid(4, 7);
        assertEquals(-4f, feet.lower);
        assertEquals(3f, feet.plantLeft);
        assertEquals(0f, feet.plantRight);
        assertArrayEquals(new float[2], feet.reachRight);
        assertArrayEquals(new float[2], feet.reachLeft);
        assertFalse(feet.striding);
        assertEquals("lid", feet.decided);
        feet.lid(0, 20);
        assertEquals(10f, feet.plantLeft);
    }

    @Test
    void deckFacingAndWorldYawCannotReuseEachOthersSamples() {
        var choice = new StepChoice();
        var north = new Vec3(0, 0, -1);
        assertFalse(choice.fresh(1, Vec3.ZERO, null, 0));
        choice.remember(1, Vec3.ZERO, null, 0, null);
        assertTrue(choice.fresh(2, Vec3.ZERO, null, 0));
        assertFalse(choice.fresh(2, Vec3.ZERO, null, 90));
        assertFalse(choice.fresh(2, Vec3.ZERO, north, 0));
        assertFalse(choice.fresh(2, north, null, 0));
        assertFalse(choice.fresh(250_000_001, Vec3.ZERO, null, 0));
        choice.remember(1, Vec3.ZERO, north, 0, null);
        assertTrue(choice.fresh(2, Vec3.ZERO, north, 90));
        assertFalse(choice.fresh(2, Vec3.ZERO, north.scale(-1), 0));
        assertFalse(choice.fresh(2, Vec3.ZERO, null, 0));
        choice.clear();
        assertFalse(choice.fresh(2, Vec3.ZERO, north, 0));
    }
}
