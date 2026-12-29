package strm.touchnmotion.footgrounding.compat;

import org.junit.jupiter.api.Test;
import strm.touchnmotion.footgrounding.compat.FootGrounding.Reach;
import strm.touchnmotion.footgrounding.compat.FootGrounding.StepChoice;

import static org.junit.jupiter.api.Assertions.*;

class StepChoiceTest {
    private static final Reach RIGHT = new Reach(true, .1f, 0, 3, 5);
    private static final Reach LEFT = new Reach(false, .2f, .1f, 2, 3);
    private static final long HOLD = 1_500_000_000L;

    @Test
    void shortLossNeverRaisesTheOtherFootImmediately() {
        var choice = new StepChoice();
        assertNull(choice.keep(null, null, 0));
        assertSame(RIGHT, choice.keep(RIGHT, null, 0));
        assertNull(choice.keep(null, LEFT, 1));
        assertSame(RIGHT, choice.keep(RIGHT, LEFT, HOLD - 1));
        assertSame(LEFT, choice.keep(RIGHT, LEFT, HOLD));
        assertNull(choice.keep(RIGHT, null, HOLD + 1));
        assertSame(RIGHT, choice.keep(RIGHT, null, HOLD * 2));
        assertSame(RIGHT, choice.keep(RIGHT, null, HOLD * 3));
        assertNull(choice.keep(null, null, HOLD * 4));
        assertSame(LEFT, choice.keep(null, LEFT, HOLD * 4 + 1));
        choice.clear();
        assertSame(RIGHT, choice.keep(RIGHT, null, HOLD * 4 + 2));
    }

    @Test
    void closestWinsInitiallyButMustBeatTheMarginForAHandoff() {
        var choice = new StepChoice();
        assertSame(LEFT, choice.keep(RIGHT, LEFT, 0));
        var tied = new Reach(true, 0, 0, 3, 3);
        assertSame(tied, new StepChoice().keep(tied, LEFT, 0));
        var near = new Reach(true, 0, 0, 3, 1.5f);
        assertSame(LEFT, choice.keep(near, LEFT, HOLD));
        var nearer = new Reach(true, 0, 0, 3, 1.49f);
        assertSame(nearer, choice.keep(nearer, LEFT, HOLD + 1));
    }
}
