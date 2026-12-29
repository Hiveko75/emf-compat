package strm.touchnmotion.net;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HandInputTest {
    private record Sample(int flags, int entity, int key, int drive, int menu, int actions,
                          String block, String drivePos, String menuPos, String throttle, String typing,
                          String details, int face, double hitX, double hitY, double hitZ) implements HandInput {}

    private static Sample change(int field) {
        return new Sample(field == 0 ? 1 : 0, field == 1 ? 1 : 0, field == 2 ? 1 : 0,
                field == 3 ? 1 : 0, field == 4 ? 1 : 0, field == 5 ? 1 : 0,
                field == 6 ? "block" : null, field == 7 ? "drive" : null, field == 8 ? "menu" : null,
                field == 9 ? "throttle" : null, field == 10 ? "typing" : null, field == 11 ? "aim" : "rest",
                field == 12 ? 1 : 0, field == 13 ? .25 : 0, field == 14 ? .5 : 0, field == 15 ? .75 : 0);
    }

    @Test
    void everyControlAndTargetChangeIsImmediate() {
        var sent = change(-1);
        for (int i = 0; i < 12; i++) {
            var now = change(i);
            boolean changed = !HandInput.sameControls(now, sent);
            assertTrue(changed, "field " + i);
            assertFalse(HandInput.sameControls(sent, now));
            assertTrue(HandInput.due(changed, now, sent, 1, 3, 10));
        }
    }

    @Test
    void onlyHitChangesWaitAndUnchangedInputRefreshes() {
        var sent = change(-1);
        for (int i = 12; i < 16; i++) {
            var now = change(i);
            assertTrue(HandInput.sameControls(now, sent));
            assertFalse(HandInput.sameHit(now, sent));
            assertFalse(HandInput.due(false, now, sent, 2, 3, 10));
            assertTrue(HandInput.due(false, now, sent, 3, 3, 10));
        }
        assertFalse(HandInput.due(false, change(-1), sent, 9, 3, 10));
        assertTrue(HandInput.due(false, change(-1), sent, 10, 3, 10));
    }
}
