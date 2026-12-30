package strm.touchnmotion.ride;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MountShapeTest {
    private static MountShape horse(float front) {
        return new MountShape(5, new float[][]{{-3, 8}, {3, 8}, {-3, front}, {3, front}}, 24, 1, "horse");
    }

    @Test
    void measurementsCompareHoofCoordinatesAndKeepTheirSigns() {
        var shape = horse(-10);
        var again = horse(-10);
        assertEquals(shape, again);
        assertEquals(shape.hashCode(), again.hashCode());
        assertNotEquals(shape, horse(-9));
        assertEquals(18f, shape.span());
        assertEquals(-1f, shape.middleZ());
        assertTrue(shape.toString().contains("[-3.0, -10.0]"));
        assertNotEquals(horse(-0f), horse(0f));
    }

    @Test
    void unknownHoovesAndDifferentMountsAreDistinct() {
        var shape = new MountShape(5, null, 24, 1, null);
        var again = new MountShape(5, null, 24, 1, null);
        assertEquals(shape, again);
        assertEquals(shape.hashCode(), again.hashCode());
        assertEquals(0f, shape.span());
        assertEquals(0f, shape.middleZ());
        assertTrue(shape.toString().contains("hooves=null"));
        assertNotEquals(shape, new MountShape(5, null, 24, 1, "horse"));
        assertNotEquals(shape, new MountShape(6, null, 24, 1, null));
        assertNotEquals(shape, new MountShape(5, null, 23, 1, null));
        assertNotEquals(shape, new MountShape(5, null, 24, 2, null));
    }
}
