package strm.touchnmotion.buttonpress;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LeverAccessTest {
    private static final String activePos = "lever";
    private static boolean active = false;
    public static boolean isActive() { return active; }

    static class Lever {
        private final int state;
        private final Object clientState;
        Lever(int signal, Object animation) {
            state = signal;
            clientState = animation;
        }
    }

    static final class Child extends Lever {
        Child() { super(5, new Animation()); }
    }

    static class Animation {
        public float getValue(float fraction) { return 4 + fraction; }
    }

    static class Bad {
        private final String state = "unknown";
        public static boolean isActive() { throw new IllegalStateException(); }
        private static final String activePos = "unused";
    }

    @Test
    void inheritedInterpolatedAndRawValuesStayIndependent() throws Exception {
        Child lever = new Child();
        assertEquals(5, LeverAccess.signal(lever));
        assertEquals(4.5f, LeverAccess.drawn(lever, .5f));
        assertEquals(8, LeverAccess.signal(new Lever(8, null)));
        assertEquals(6f, LeverAccess.drawn(new Lever(6, null), .2f));
        assertEquals(7f, LeverAccess.drawn(new Lever(7, new Object()), .2f));
    }

    @Test
    void missingOrInvalidValuesCannotBecomeAValidSignal() throws Exception {
        assertNull(LeverAccess.signal(null));
        assertNull(LeverAccess.signal(new Object()));
        assertNull(LeverAccess.signal(new Bad()));
        assertEquals(0f, LeverAccess.drawn(null, .5f));
        assertEquals(0f, LeverAccess.drawn(new Object(), .5f));
    }

    @Test
    void onlyAnActiveControllerSuppliesAPosition() throws Exception {
        LeverAccess.Drag drag = new LeverAccess.Drag(getClass());
        assertNull(drag.current());
        active = true;
        try {
            assertEquals(activePos, drag.current());
        } finally {
            active = false;
        }
        assertNull(new LeverAccess.Drag(Bad.class).current());
        assertThrows(NoSuchMethodException.class, () -> new LeverAccess.Drag(Object.class));
    }
}
