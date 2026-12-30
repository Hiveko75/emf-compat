package strm.essentialemfcompat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PrivateDrawTest {
    private final Object model = new Object();
    private final Object bone = new Object();

    @Test
    void orderedSubmissionsKeepTheMeasuringCollector() {
        var collector = WingCapture.nowhere();
        assertSame(collector, collector.order(0));
        assertSame(collector, collector.order(3));
    }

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
}
