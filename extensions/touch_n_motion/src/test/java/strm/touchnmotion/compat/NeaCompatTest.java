package strm.touchnmotion.compat;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

class NeaCompatTest {
    static class Settings {
        public boolean row = true;
        public boolean horse = true;
        public boolean legs;
    }

    static class Incomplete {
        public boolean row = true;
    }

    static class WrongType extends Incomplete {
        public String horse = "on";
    }

    static class ReadOnly extends Incomplete {
        public final boolean horse = true;
    }

    private boolean riding = true;

    private NeaCompat.Switches switches() {
        Map<String, BooleanSupplier> controls = new LinkedHashMap<>();
        controls.put("row", () -> true);
        controls.put("horse", () -> riding);
        controls.put("legs", () -> riding);
        return new NeaCompat.Switches(controls);
    }

    @Test
    void updatesAllSettingsAndOnlyRestoresWhatItTurnedOff() throws ReflectiveOperationException {
        var settings = new Settings();
        var switches = switches();
        assertFalse(switches.apply(null, true));
        assertFalse(switches.apply(settings, false));
        assertTrue(switches.apply(settings, true));
        assertFalse(settings.row);
        assertFalse(settings.horse);
        assertFalse(switches.apply(settings, true));
        riding = false;
        assertTrue(switches.apply(settings, true));
        assertTrue(settings.horse);
        assertFalse(settings.row);
        assertFalse(settings.legs);
        assertTrue(switches.apply(settings, false));
        assertTrue(settings.row);
        assertFalse(settings.legs);
        assertFalse(switches.apply(settings, false));
    }

    @Test
    void incompatibleSettingsNeverLeaveRowingPartlyDisabled() throws ReflectiveOperationException {
        var switches = switches();
        var settings = new Settings();
        assertFalse(switches.apply(settings, false));
        for (var bad : new Incomplete[]{new Incomplete(), new WrongType(), new ReadOnly()}) {
            assertThrows(ReflectiveOperationException.class, () -> switches.apply(bad, true));
            assertTrue(bad.row);
        }
        assertTrue(switches.apply(settings, true));
        settings.row = true;
        settings.horse = true;
        assertFalse(switches.apply(settings, false));
        settings.row = false;
        assertFalse(switches.apply(settings, false));
        assertFalse(settings.row);
    }

    @Test
    void checksOnTheFirstTickAndEverySecondUntilAnApiFailure() {
        var switches = switches();
        assertTrue(switches.due());
        for (int i = 1; i < 20; i++) assertFalse(switches.due());
        assertTrue(switches.due());
        switches.stop();
        for (int i = 0; i < 40; i++) assertFalse(switches.due());
    }
}
