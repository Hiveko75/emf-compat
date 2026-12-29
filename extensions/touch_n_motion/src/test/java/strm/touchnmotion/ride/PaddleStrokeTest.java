package strm.touchnmotion.ride;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaddleStrokeTest {
    @Test
    void restAndFirstSampleNeverCreateLoadFromAnOldPosition() {
        var stroke = new PaddleStroke();
        stroke.update(true, .1, -3, 0, 0, 0);
        assertEquals(-1f, stroke.out());
        assertEquals(0f, stroke.load());
        stroke.update(true, .1, 3, 0, -2, 0);
        assertEquals(1f, stroke.out());
        assertEquals(1 - Math.exp(-.2 / .22), stroke.rowing(), 1e-6);
        assertEquals(.625 * (1 - Math.exp(-.1 / .06)), stroke.load(), 1e-6);
        float previous = stroke.load();
        stroke.update(false, .1, 5, 0, 10, 0);
        assertEquals(.5f, stroke.out());
        assertTrue(stroke.load() < previous);
        stroke.clear();
        assertEquals(0f, stroke.rowing());
        assertEquals(0f, stroke.load());
        stroke.update(true, .1, 12, 0, 8, 0);
        assertEquals(0f, stroke.load());
    }

    @Test
    void onlyForwardTravelAgainstTheBladeAddsForce() {
        var shallow = new PaddleStroke();
        var deep = new PaddleStroke();
        for (var stroke : new PaddleStroke[]{shallow, deep}) {
            stroke.update(true, 0, 0, 0, 1, 0);
            stroke.update(true, .0001, 1, 0, 1, 0);
            stroke.update(true, .1, 0, 0, 1, 0);
            assertEquals(0f, stroke.load());
        }
        shallow.update(true, .05, 1, 0, 1, (float) (-Math.PI / 2));
        deep.update(true, .05, 1, 0, 1, (float) (Math.PI / 2));
        assertTrue(deep.load() > shallow.load());
        assertEquals(4 * shallow.load(), deep.load(), 1e-5);
    }
}
