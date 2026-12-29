package strm.emfcompat.parcool.compat;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ParCoolVariablesTest {
    @Test
    void exposesAllMoveGroupsAndMirroredLimbVariablesOnceWithoutReadingThePlayer() {
        Map<String, String> moves = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        ParCoolPackVariables.registerAll((name, move, help, reader) -> {
            assertTrue(name.startsWith("parcool_"));
            assertNull(moves.put(name, move), name);
            assertFalse(help.isBlank(), name);
            assertNotNull(reader, name);
            counts.merge(move, 1, Integer::sum);
        });
        assertEquals(Map.of("fast_run", 1, "crawl", 1, "fast_swim", 1, "pole", 1,
                "charge", 2, "vault", 2, "hang", 35, "bar", 16, "body", 1, "climb", 1), counts);
        assertEquals("charge", moves.get("parcool_charge_jump"));
        assertEquals("pole", moves.get("parcool_pole_climb"));
        for (String name : moves.keySet()) {
            if (name.startsWith("parcool_rarm_") || name.startsWith("parcool_rleg_")) {
                assertEquals(moves.get(name), moves.get(name.replace("parcool_r", "parcool_l")), name);
            }
        }
    }
}
