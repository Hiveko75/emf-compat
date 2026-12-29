package strm.emfcompat.parcool.compat;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ActionAccessTest {
    public static final String HANG = "hang";

    static class Api {
        public static Api get(Integer player) { return player == null ? null : new Api(); }
        public String get(String entry) { return entry; }
    }

    record Property(int value) {
        public int get() { return value; }
    }

    static class Action {
        private Object direction;
        public float blend() { return 1f; }
        public float blend(float partial) { return partial; }
        public int getPositiveVec() { return 1; }
    }

    static class Other {
        private final Object direction = 2;
        public float blend() { return 2f; }
        public float blend(float partial) { return 2f * partial; }
    }

    @Test
    void incompleteApiCanRetryOnlyBeforePublication() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        var api = new ActionAccess.Lazy<>(() -> new ActionAccess.Registry(Api.class, Integer.class,
                calls.incrementAndGet() == 1 ? Double.class : String.class, getClass()));
        assertThrows(NoSuchMethodException.class, api::get);
        var registry = api.get();
        assertSame(registry, api.get());
        assertEquals(2, calls.get());
        assertEquals("hang", registry.action(1, "HANG"));
        assertThrows(IllegalStateException.class, () -> registry.action(null, "HANG"));
        assertThrows(NoSuchFieldException.class, () -> registry.action(1, "UNKNOWN"));
    }

    @Test
    void methodsAreKeyedByRuntimeTypeAndSignature() throws Exception {
        Action first = new Action();
        Other second = new Other();
        for (int i = 0; i < 2; i++) {
            assertEquals(1f, ActionAccess.read(first, "blend"));
            assertEquals(1, ActionAccess.read(first, "getPositiveVec"));
            assertEquals(2f, ActionAccess.readAs(Other.class, second, "blend"));
            assertEquals(.25f, ActionAccess.interpolate(first, "blend", .25f));
            assertEquals(.5f, ActionAccess.interpolate(second, "blend", .25f));
        }
        assertThrows(NoSuchMethodException.class, () -> ActionAccess.read(second, "getPositiveVec"));
        assertThrows(NoSuchMethodException.class, () -> ActionAccess.interpolate(first, "getPositiveVec", 0));
    }

    @Test
    void propertiesAreReadLiveAndMayBeAbsent() throws Exception {
        Action first = new Action();
        assertNull(ActionAccess.property(first, "direction"));
        first.direction = new Property(1);
        assertEquals(1, ActionAccess.property(first, "direction"));
        assertEquals(2, ActionAccess.field(new Other(), "direction"));
        first.direction = new Property(3);
        assertEquals(3, ActionAccess.property(first, "direction"));
        assertThrows(NoSuchFieldException.class, () -> ActionAccess.field(first, "missing"));
    }
}
