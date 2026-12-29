package strm.touchnmotion.plantreach;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CanopySearchTest {
    private static final Vec3 FROM = new Vec3(0, 1, 0);
    private static final AABB BODY = new AABB(-.25, 0, -.25, .25, 2, .25);

    private static CanopySearch search(Vec3 previous) {
        return new CanopySearch(FROM, Vec3.ZERO, Vec3.ZERO, new Vec3(1, 0, 0),
                new Vec3(0, 0, 1), previous, BODY);
    }

    @Test
    void fieldStopsAtEveryBoundaryAndNeverBraces() {
        var search = search(null);
        for (AABB miss : new AABB[]{
                new AABB(.7, 0, -1, 1, 1, 1), new AABB(0, 0, -1, .2, 1, 1),
                new AABB(0, 0, 0, 1, 1, 1), new AABB(0, 0, -1, 1, 1, 0),
                new AABB(0, -2, -1, 1, -1, 1), new AABB(0, 2, -1, 1, 3, 1)}) {
            search.consider(miss, true, -2, 1, .05);
            assertNull(search.best());
        }
        var crop = new AABB(0, 0, -1, 1, 1, 1);
        search.consider(crop, true, 1, 2, .05);
        assertNull(search.best());
        search.consider(crop, true, 0, 1, .05);
        assertNull(search.best().box());
        assertEquals(1, search.best().point().distanceTo(FROM), 1e-8);
        assertEquals(Math.sin(Math.toRadians(32)), search.best().point().x, 1e-8);
    }

    @Test
    void validRimPrecedesTopAndNearestPlantWins() {
        var search = search(new Vec3(.4, 0, 0));
        var near = new AABB(.4, 0, -.2, 1, .8, .2);
        var far = new AABB(.7, 0, -.2, 1, .8, .2);
        search.consider(far, false, 0, 1, .05);
        assertSame(far, search.best().box());
        search.consider(near, false, 0, 1, .05);
        search.consider(far, false, 0, 1, .05);
        assertSame(near, search.best().box());
        assertEquals(.4, search.best().point().x, 1e-8);
    }

    @Test
    void blockedOrAbsentRimFallsBackToReachableTopOnly() {
        for (double min : new double[]{.1, -.1}) {
            var search = search(null);
            var box = new AABB(min, 0, -.2, 1, .45, .2);
            search.consider(box, false, 0, 1, .05);
            assertSame(box, search.best().box());
            assertEquals(.8, search.best().point().x, 1e-8);
            assertEquals(.4, search.best().point().y, 1e-8);
        }
        var search = search(null);
        search.consider(new AABB(-1, 0, -.2, -.4, .45, .2), false, 0, 1, .05);
        assertNull(search.best());
    }
}
