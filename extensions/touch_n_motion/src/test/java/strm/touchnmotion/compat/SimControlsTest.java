package strm.touchnmotion.compat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SimControlsTest {
    private static Object throttle;
    // The real API exposes a replaceable public field. Exercise a live manager swap.
    public static Object STEERING_WHEEL_MANAGER;
    private static WeakReference<String> TYPEWRITER;
    private static final int presetKeys = 7;
    private static String mode = "IDLE";

    public static boolean isActive(Object handler) { return handler instanceof Lever; }
    public static String getMode() { return mode; }
    public static List<Integer> getPressedKeys() { return List.of(1, 3); }

    static class Lever {
        public boolean isActive() { return true; }
        public String getInteractionPos() { return "cab"; }
        public boolean isBlockActive(String position) { return "cab".equals(position); }
    }

    static class OtherLever {
        public boolean isActive() { return true; }
        public String getInteractionPos() { return "deck"; }
    }

    @AfterEach
    void reset() {
        STEERING_WHEEL_MANAGER = null;
        throttle = null;
        TYPEWRITER = null;
        mode = "IDLE";
    }

    @Test
    void changingThrottleImplementationWhilePlaying() throws Exception {
        var field = getClass().getDeclaredField("throttle");
        assertTrue(field.trySetAccessible());
        assertNull(SimControls.throttle(null));
        assertNull(SimControls.throttle(field));
        throttle = new Object();
        assertNull(SimControls.throttle(field));
        throttle = new Lever();
        assertEquals("cab", SimControls.throttle(field));
        throttle = new Lever() {
            @Override public boolean isActive() { return false; }
        };
        assertNull(SimControls.throttle(field));
        throttle = new OtherLever();
        assertEquals("deck", SimControls.throttle(field));
    }

    @Test
    void heldWheelUsesTheLiveManagerAndSpecificPosition() throws Exception {
        var wheel = new SimControls.Wheel(getClass(), getClass(), Object.class, String.class);
        assertFalse(wheel.held(null));
        STEERING_WHEEL_MANAGER = new Lever();
        assertTrue(wheel.held(null));
        assertTrue(wheel.held("cab"));
        assertFalse(wheel.held("deck"));
        assertEquals("cab", wheel.position());
        STEERING_WHEEL_MANAGER = new OtherLever();
        assertFalse(wheel.held(null));
        assertNull(wheel.position());
    }

    @Test
    void typewriterOnlyFollowsAnActiveLiveReference() {
        var typing = new SimControls.Typing(getClass().getName());
        TYPEWRITER = new WeakReference<>("table");
        assertNull(typing.current());
        mode = "ACTIVE";
        assertEquals("table", typing.current());
        TYPEWRITER.clear();
        assertNull(typing.current());
        TYPEWRITER = null;
        assertNull(typing.current());
        assertEquals(List.of(1, 3), typing.pressed());
        assertEquals(presetKeys, typing.preset());
    }

    static class Incomplete {
        public static String getMode() { return "ACTIVE"; }
    }

    static class Broken {
        private static final WeakReference<String> TYPEWRITER = new WeakReference<>("table");
        public static String getMode() { throw new IllegalStateException(); }
    }

    @Test
    void missingOrBrokenSimulatedApisDoNotSupplyAControl() {
        assertNull(SimControls.throttle());
        assertThrows(ClassNotFoundException.class, () -> new SimControls.Wheel(String.class));
        assertNull(new SimControls.Typing(Incomplete.class).current());
        assertNull(new SimControls.Typing(Broken.class).current());
        assertEquals("table", Broken.TYPEWRITER.get());
    }

    static class KeysOnly {
        public static int getPressedKeys() { return 1; }
    }

    @Test
    void partialAndMissingHandlers() {
        var partial = new SimControls.Typing(KeysOnly.class);
        assertNull(partial.current());
        assertNull(partial.preset());
        assertEquals(1, partial.pressed());
        var missing = new SimControls.Typing("absent.Handler");
        assertNull(missing.current());
        assertNull(missing.pressed());
        assertNull(missing.preset());
    }
}
