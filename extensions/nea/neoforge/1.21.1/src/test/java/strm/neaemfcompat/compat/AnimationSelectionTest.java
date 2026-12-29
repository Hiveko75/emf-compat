package strm.neaemfcompat.compat;

import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ActiveParts;

import static org.junit.jupiter.api.Assertions.*;

class AnimationSelectionTest {
    @Test
    void horseLegsSurviveSprintingEvenWithoutActiveArms() {
        for (int mask = 0; mask < 4; mask++) {
            boolean left = (mask & 1) != 0;
            boolean right = (mask & 2) != 0;
            assertEquals(new ActiveParts(left, right, true, true),
                    AnimationSelection.select(left, right, true, true, new String[0], a -> fail()));
        }
    }

    @Test
    void walkingKeepsOnlyActiveArmsAndSkipsTheSprintScan() {
        for (int mask = 0; mask < 4; mask++) {
            boolean left = (mask & 1) != 0;
            boolean right = (mask & 2) != 0;
            assertEquals(mask == 0 ? null : new ActiveParts(left, right),
                    AnimationSelection.select(left, right, false, false, new String[]{"arm"}, a -> fail()));
        }
    }

    @Test
    void sprintChecksAllPartsUntilTheFirstException() {
        String[] parts = {null, "arm", "burning", "unvisited"};
        assertEquals(new ActiveParts(false, true),
                AnimationSelection.select(false, true, false, true, parts, a -> {
                    assertNotEquals("unvisited", a);
                    return "burning".equals(a);
                }));
        assertNull(AnimationSelection.select(true, true, false, true, parts, "missing"::equals));
        assertNull(AnimationSelection.select(false, false, false, true, parts, "burning"::equals));
    }
}
