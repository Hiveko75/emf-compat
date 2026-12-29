package strm.touchnmotion.blockuse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WheelReadingTest {
    interface Wheel {
        default double angle(float partial) { return 3 * partial; }
    }

    static class Good implements Wheel {}

    static class Bad {
        private int calls;
        public float angle(float partial) {
            calls++;
            throw new IllegalStateException();
        }
    }

    static class Changed {
        public String angle(float partial) { return "unknown"; }
    }

    @Test
    void failureIsLimitedToOneClassAndNonfiniteValuesAreNeverDrawn() {
        var reader = new WheelReading("angle");
        assertNull(reader.read(null, .5f));
        assertNull(reader.read(new Object(), .5f));
        assertNull(reader.read(new Changed(), .5f));
        var broken = new Bad();
        assertNull(reader.read(broken, .5f));
        assertNull(reader.read(broken, .25f));
        assertEquals(1, broken.calls);
        var wheel = new Good();
        assertNull(reader.read(wheel, Float.NaN));
        assertNull(reader.read(wheel, Float.POSITIVE_INFINITY));
        assertEquals(1.5f, reader.read(wheel, .5f));
    }
}
