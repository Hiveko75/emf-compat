package strm.touchnmotion.plantreach;

import strm.touchnmotion.plantreach.CanopySearch.Bounds;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CanopySearchTest {
    private static final Vector3d FROM = new Vector3d(0, 1, 0);
    private static final Bounds BODY = new Bounds(-.25, 0, -.25, .25, 2, .25);

    private static CanopySearch search(Vector3d previous) {
        return new CanopySearch(FROM, new Vector3d(), new Vector3d(), new Vector3d(1, 0, 0),
                new Vector3d(0, 0, 1), previous, BODY);
    }

    @Test
    void footprintIncludesLowerEdgesAndExcludesUpperEdges() {
        assertTrue(BODY.contains(-.25, -.25));
        assertFalse(BODY.contains(-.26, 0));
        assertFalse(BODY.contains(0, -.26));
        assertFalse(BODY.contains(.25, 0));
        assertFalse(BODY.contains(0, .25));
        assertFalse(new Bounds(-1, 0, -1, 1, 0, 1).contains(0, 0));
    }

    @Test
    void fieldStopsAtEveryBoundaryAndNeverBraces() {
        var search = search(null);
        for (Bounds miss : new Bounds[]{
                new Bounds(.7, 0, -1, 1, 1, 1), new Bounds(0, 0, -1, .2, 1, 1),
                new Bounds(0, 0, 0, 1, 1, 1), new Bounds(0, 0, -1, 1, 1, 0),
                new Bounds(0, -2, -1, 1, -1, 1), new Bounds(0, 2, -1, 1, 3, 1)}) {
            search.consider(miss, true, -2, 1, .05);
            assertNull(search.best());
        }
        var crop = new Bounds(0, 0, -1, 1, 1, 1);
        search.consider(crop, true, 1, 2, .05);
        assertNull(search.best());
        search.consider(crop, true, 0, 1, .05);
        assertNull(search.best().box());
        assertEquals(1, search.best().point().distance(FROM), 1e-8);
        assertEquals(Math.sin(Math.toRadians(32)), search.best().point().x, 1e-8);
    }

    @Test
    void validRimPrecedesTopAndNearestPlantWins() {
        var search = search(new Vector3d(.4, 0, 0));
        var near = new Bounds(.4, 0, -.2, 1, .8, .2);
        var far = new Bounds(.7, 0, -.2, 1, .8, .2);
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
            var box = new Bounds(min, 0, -.2, 1, .45, .2);
            var first = search(null);
            first.consider(box, false, 0, 1, .05);
            var point = first.best().point();
            assertSame(box, first.best().box());
            assertEquals(1, point.distance(FROM), 1e-8);
            assertEquals(.4, point.y, 1e-8);
            assertTrue(box.contains(point.x, point.z));
            assertFalse(BODY.contains(point.x, point.z));
            assertTrue(point.x >= .05 && point.z >= -.1);

            var search = search(new Vector3d(.8, .4, 0));
            search.consider(box, false, 0, 1, .05);
            assertSame(box, search.best().box());
            assertEquals(.8, search.best().point().x, 1e-8);
            assertEquals(.4, search.best().point().y, 1e-8);
            assertEquals(0, search.best().point().z, 1e-8);
        }
        var search = search(null);
        search.consider(new Bounds(-1, 0, -.2, -.4, .45, .2), false, 0, 1, .05);
        assertNull(search.best());
    }
}
