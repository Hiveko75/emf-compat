package strm.touchnmotion.plantreach;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlantGestureTest {
    private final PlantGesture<String> arm = new PlantGesture<>();

    private String advance(String plant, double dt) {
        return arm.advance(plant, dt, last -> "aim only " + last);
    }

    @Test
    void shortBrushDoesNotAccumulateAcrossAGap() {
        assertNull(advance("first", .09));
        assertNull(advance(null, .01));
        assertNull(advance("next", .06));
        assertEquals("next", advance("next", .06));
    }

    @Test
    void shortGapsKeepAimWithoutSupportAndUseTheLatestPlant() {
        assertEquals("one", advance("one", .12));
        assertEquals("two", advance("two", .01));
        assertEquals("aim only two", advance(null, .1));
        assertEquals("three", advance("three", .01));
        assertNull(advance(null, .11));
        assertNull(advance("four", .06));
    }

    @Test
    void handsAreIndependent() {
        var other = new PlantGesture<String>();
        assertNull(other.advance("left", .05, last -> last));
        assertEquals("right", advance("right", .12));
        assertEquals("R-", PlantGesture.sides("one", null));
        assertEquals("-L", PlantGesture.sides(null, "two"));
        assertEquals("--", PlantGesture.sides(null, null));
        assertEquals("RL", PlantGesture.sides("one", "two"));
    }
}
