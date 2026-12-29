package strm.touchnmotion.blockuse;

import org.junit.jupiter.api.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class ModAccessTest {
    interface Base {}
    interface Marker extends Base {}
    static class Parent implements Marker {
        private final String label;
        Parent(String label) { this.label = label; }
        private int size() { return label.length(); }
        private String prefix(int length) { return label.substring(0, length); }
    }
    static final class Child extends Parent {
        Child() { super("child"); }
    }
    static final class Alternate {
        private String label() { return "other"; }
    }

    @Test
    void fieldAndMethodResolutionIsPerClass() {
        var name = new ModAccess("label");
        assertNull(name.read(null));
        assertNull(name.read(new Object()));
        assertEquals("child", name.read(new Child()));
        assertEquals("other", name.read(new Alternate()));
        assertEquals("parent", name.read(new Parent("parent")));
        assertEquals(5, new ModAccess("size").read(new Child()));
        assertNull(new ModAccess("label", int.class).call(new Child(), 1));
        assertFalse(ModAccess.is(Alternate.class, Base.class.getName()));
        assertTrue(ModAccess.is(Child.class, Base.class.getName()));
        assertTrue(ModAccess.is(Child.class, Parent.class.getName()));
        assertFalse(ModAccess.is(Child.class, "missing.Type"));
    }

    @Test
    void mutationOfParameterArrayCannotChangeADeferredLookup() {
        Class<?>[] params = {int.class};
        var access = new ModAccess("prefix", params);
        params[0] = String.class;
        assertEquals("ch", access.call(new Child(), 2));
        assertEquals("par", access.call(new Parent("parent"), 3));
    }

    static class Broken {
        int calls;
        public String label() {
            calls++;
            throw new IllegalStateException("missing optional data");
        }
    }

    static class Table {
        private final Controller controller = new Controller();
        public Controller getAnimationController() { return controller; }
    }

    static class Controller {
        public float currentAngle = 90f;
    }

    @Test
    void failureDisablesOnlyTheFailingClass() {
        var access = new ModAccess("label");
        var broken = new Broken();
        assertNull(access.read(broken));
        assertNull(access.read(broken));
        assertEquals(1, broken.calls);
        assertEquals("child", access.read(new Child()));
    }

    @Test
    void workbenchReaderFollowsChangesToTheAnimatedGrid() {
        var controller = new ModAccess("getAnimationController");
        var angle = new ModAccess("currentAngle");
        var table = new Table();
        assertEquals(90f, angle.read(controller.read(table)));
        table.controller.currentAngle = 45f;
        assertEquals(45f, angle.read(controller.read(table)));
        assertNull(angle.read(controller.read(new Object())));
    }

    @Test
    void independentThreadsShareLookupWithoutSharingTargets() throws Exception {
        var access = new ModAccess("label");
        var gate = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var a = pool.submit(() -> { gate.await(); return access.read(new Parent("first")); });
            var b = pool.submit(() -> { gate.await(); return access.read(new Parent("second")); });
            gate.countDown();
            assertEquals("first", a.get(5, TimeUnit.SECONDS));
            assertEquals("second", b.get(5, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }
}
