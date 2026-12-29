package strm.touchnmotion.ride.shape;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MountGeometryTest {
    private static float[] barrel() {
        return new float[]{-5, -4, -10, 5, 14, 10};
    }

    private static float[] hoof(float x, float z, float sole) {
        return new float[]{x - 1, sole - 6, z - 1, x + 1, sole, z + 1};
    }

    @Test
    void emptyAndDegenerateModelsHaveNoMeasure() {
        assertNull(MountGeometry.measure(List.of(), () -> fail("empty model")));
        assertNull(MountGeometry.measure(List.of(new float[6]), () -> fail("degenerate model")));
    }

    @Test
    void largestBoxDefinesBarrelAndLowestSoleWinsEachQuarter() {
        var shape = MountGeometry.measure(List.of(
                hoof(-2, 6, 23), hoof(3, -9, 22.5f), barrel(), hoof(3, 8, 24),
                hoof(-3, 8, 24), hoof(-4, 9, 24), hoof(-3, -9, 24)), () -> 1.25);
        assertEquals(5f, shape.halfWidth());
        assertEquals(1.25f, shape.scale());
        assertEquals(24f, shape.ground());
        assertEquals("parts", shape.source());
        assertArrayEquals(new float[]{-3, 8}, shape.hooves()[0]);
        assertArrayEquals(new float[]{3, 8}, shape.hooves()[1]);
        assertArrayEquals(new float[]{-3, -9}, shape.hooves()[2]);
        assertArrayEquals(new float[]{3, -9}, shape.hooves()[3]);
        assertEquals(17f, shape.span());
        assertEquals(-.5f, shape.middleZ());
    }

    @Test
    void partialSetsAndDecorativeBoxesDoNotInventHooves() {
        var boxes = new ArrayList<float[]>();
        boxes.add(barrel());
        for (var leg : List.of(hoof(-3, 8, 24), hoof(3, 8, 24), hoof(-3, -9, 24))) {
            assertNull(MountGeometry.measure(boxes, () -> 1).hooves());
            boxes.add(leg);
        }
        boxes.add(hoof(.49f, -9, 24));
        boxes.add(hoof(3, -9, 22.49f));
        boxes.add(new float[]{1, 21, -9, 9, 24, -8});
        boxes.add(new float[]{1, 21, -9, 3, 24, -1});
        boxes.add(new float[]{1, 22, -9, 3, 24, -8});
        assertNull(MountGeometry.measure(boxes, () -> 1).hooves());
        boxes.add(new float[]{-3, 21, -9, 4, 24, -2});
        assertArrayEquals(new float[]{.5f, -5.5f}, MountGeometry.measure(boxes, () -> 1).hooves()[3]);
    }
}
