package strm.essentialemfcompat;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class WingMeasurementTest {
    private final WingMeasurement sample = new WingMeasurement();
    private final Object model = new ArrayList<>();
    private final Object bone = new Object();

    @Test
    void repeatedGroundedProbesDoNotStartAPrivateDrawOrReplaceTheCollector() {
        WingCapture.prepare();
        WingCapture.prepare();
        assertFalse(WingCapture.inPrivateDraw());
        assertNull(WingCapture.left());
        assertNull(WingCapture.right());
        WingCapture.begin();
        try {
            assertNull(WingCapture.collector(null, null, null));
            assertFalse(WingCapture.unfolded());
        } finally {
            WingCapture.finish();
        }
    }

    @Test
    void nestedPrivateDrawsWithoutWingsLeaveTheOriginalTrailSampleAvailable() {
        assertFalse(WingCapture.inPrivateDraw());
        WingCapture.enter();
        WingCapture.begin();
        try {
            WingCapture.enter();
            try {
                assertTrue(WingCapture.inPrivateDraw());
                WingCapture.modelBegins(model);
                WingCapture.boneBegins(bone);
                WingCapture.boneEnds(bone);
                WingCapture.modelEnds(model);
            } finally {
                WingCapture.leave();
            }
            assertTrue(WingCapture.inPrivateDraw());
            assertFalse(WingCapture.unfolded());
            assertNull(WingCapture.left());
            assertNull(WingCapture.right());
            assertNull(WingCapture.lowerLeft());
            assertNull(WingCapture.lowerRight());
        } finally {
            WingCapture.finish();
            WingCapture.leave();
        }
        assertFalse(WingCapture.inPrivateDraw());
        assertSame(WingCapture.nowhere(), WingCapture.collector(WingCapture.nowhere(), null, null));
    }

    @Test
    void onlyTheMatchingModelCompletesTheDraw() {
        sample.boneBegins(bone);
        sample.boneEnds(bone);
        assertEquals(0, sample.parts.count);
        assertFalse(sample.end(null));
        sample.begin(model);
        sample.boneBegins(bone);
        sample.corners.addVertex(1, 2, 3);
        sample.boneEnds(bone);
        assertFalse(sample.end(new ArrayList<>()));
        assertTrue(sample.recording());
        assertTrue(sample.end(model));
        assertEquals(1, sample.parts.limit[sample.parts.find(bone)]);
        assertFalse(sample.recording());
        assertFalse(sample.end(model));
        sample.begin(model);
        assertFalse(sample.end(model));
        assertEquals(-1, sample.parts.find(bone));
    }

    @Test
    void twoTipsReplaceAllFourWithoutCarryingOverLowerTrails() {
        sample.begin(model);
        sample.corners.addVertex(1, 2, 3);
        sample.corners.addVertex(-1, 2, 3);
        sample.corners.addVertex(.5f, 0, 1);
        sample.corners.addVertex(-.5f, 0, 1);
        assertTrue(sample.end(model));
        sample.locate(10, -5, 200, 0, 1, 2, 3);
        assertEquals(new Vec3(11, -3, 203), sample.left());
        assertEquals(new Vec3(9, -3, 203), sample.right());
        assertEquals(new Vec3(10.5, -5, 201), sample.lowerLeft());
        assertEquals(new Vec3(9.5, -5, 201), sample.lowerRight());

        sample.begin(model);
        sample.corners.addVertex(2, 3, 4);
        sample.corners.addVertex(-2, 3, 4);
        assertTrue(sample.end(model));
        sample.locate(0, 0, 0, 1, 0, -1, -1);
        assertEquals(new Vec3(-2, 3, 4), sample.left());
        assertEquals(new Vec3(2, 3, 4), sample.right());
        assertNull(sample.lowerLeft());
        assertNull(sample.lowerRight());
        sample.locate(0, 0, 0, 2, -1, -1, -1);
        assertNull(sample.left());
        assertNull(sample.right());
    }

    @Test
    void cleanupAlsoReleasesAnInterruptedCapture() {
        sample.begin(model);
        sample.boneBegins(bone);
        sample.corners.addVertex(1, 1, 1);
        sample.locate(0, 0, 0, 0, 0, 0, 0);
        sample.clear();
        assertFalse(sample.recording());
        assertNull(sample.parts.bones[0]);
        assertEquals(0, sample.corners.count);
        assertNull(sample.left());
        assertNull(sample.right());
        assertNull(sample.lowerLeft());
        assertNull(sample.lowerRight());
    }
}
