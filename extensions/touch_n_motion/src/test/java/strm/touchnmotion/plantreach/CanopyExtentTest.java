package strm.touchnmotion.plantreach;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CanopyExtentTest {
    @Test
    void fieldStopsThreeBlocksFromEverySideOfTheSeed() {
        var result = CanopyExtent.around(-12, 9, (x, z) -> {
            assertTrue(Math.abs(x + 12) <= 3 && Math.abs(z - 9) <= 3);
            return true;
        });
        assertEquals(new CanopyExtent(-15, 6, -8, 13), result);
    }

    @Test
    void aMissingCropStopsTheWholeStrip() {
        assertEquals(new CanopyExtent(0, 0, 1, 1), CanopyExtent.around(0, 0, (x, z) -> false));
        var result = CanopyExtent.around(0, 0, (x, z) ->
                z >= -2 && z <= 1 && x >= -1 && x <= 2 && !(x == 1 && z == 1));
        assertEquals(new CanopyExtent(-1, -2, 1, 2), result);
    }

    @Test
    void narrowTopsStayIndividualEvenAtNegativeCoordinates() {
        assertTrue(CanopyExtent.fills(-1, 2, -.9995, 2.0005, -.0005, 2.9995));
        assertFalse(CanopyExtent.fills(-1, 2, -.9, 2, 0, 3));
        assertFalse(CanopyExtent.fills(-1, 2, -1, 2, -.1, 3));
        assertFalse(CanopyExtent.fills(-1, 2, -1, 2.1, 0, 3));
        assertFalse(CanopyExtent.fills(-1, 2, -1, 2, 0, 2.8));
    }
}
