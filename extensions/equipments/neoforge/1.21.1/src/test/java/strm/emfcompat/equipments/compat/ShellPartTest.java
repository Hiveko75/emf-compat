package strm.emfcompat.equipments.compat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShellPartTest {
    static final class Model {
        public final Object tortoiseShell;

        Model(Object shell) {
            tortoiseShell = shell;
        }
    }

    static final class OtherModel {
        public final String tortoiseShell = "working";
    }

    @Test
    void readsFromTheCurrentInstanceAndIsolatesIncompatibleClasses() {
        List<Throwable> warnings = new ArrayList<>();
        var parts = new ShellPart<>(String.class, warnings::add);
        assertNull(parts.read(new Object()));
        assertNull(parts.read(new Object()));
        assertEquals(1, warnings.size());
        assertInstanceOf(NoSuchFieldException.class, warnings.get(0));
        assertNull(parts.read(new Model(null)));
        assertEquals("first", parts.read(new Model("first")));
        assertEquals("second", parts.read(new Model("second")));
        assertNull(parts.read(new Model(7)));
        assertNull(parts.read(new Model(8)));
        assertEquals(2, warnings.size());
        assertInstanceOf(ClassCastException.class, warnings.get(1));
        assertEquals("working", parts.read(new OtherModel()));
    }
}
