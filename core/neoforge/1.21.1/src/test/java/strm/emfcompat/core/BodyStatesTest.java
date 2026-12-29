package strm.emfcompat.core;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class BodyStatesTest {
    @Test
    void publicSnapshotCannotChangeRegistration() {
        var names = BodyStates.variableNames();
        assertEquals(16, names.size());
        assertEquals(List.of(BodyStates.VARIABLES), names);
        assertThrows(UnsupportedOperationException.class, () -> names.set(0, "bad"));
        String saved = BodyStates.VARIABLES[0];
        try {
            BodyStates.VARIABLES[0] = "bad";
            assertEquals(BodyStates.CARRYING, BodyStates.variableNames().get(0));
        } finally {
            BodyStates.VARIABLES[0] = saved;
        }
    }

    @Test
    void clearingOnePlayerLeavesTheOthersAlone() {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        BodyStates.set(null, "test", 1f);
        BodyStates.clear(null, "test");
        assertEquals(0f, BodyStates.value(null, "test"));
        assertFalse(BodyStates.holds(null, BodyStates.Part.HEAD));
        assertEquals(0f, BodyStates.value(first, "test"));
        try {
            BodyStates.set(first, "test", 1f, BodyStates.Part.ARMS, BodyStates.Part.TORSO);
            BodyStates.set(second, "test", -.5f);
            assertTrue(BodyStates.holds(first, BodyStates.Part.ARMS));
            assertFalse(BodyStates.holds(first, BodyStates.Part.HEAD));
            assertFalse(BodyStates.holds(first, BodyStates.Part.TORSO, name -> !name.equals("test")));
            assertFalse(BodyStates.holds(second, BodyStates.Part.ARMS));
            BodyStates.clear(first, "test");
            assertEquals(0f, BodyStates.value(first, "test"));
            assertEquals(-.5f, BodyStates.value(second, "test"));
        } finally {
            BodyStates.clear(first, "test");
            BodyStates.clear(second, "test");
        }
    }
}
