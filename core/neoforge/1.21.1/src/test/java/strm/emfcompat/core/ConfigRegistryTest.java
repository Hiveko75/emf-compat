package strm.emfcompat.core;

import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConfigRegistryTest {
    @Test
    void masterAndChildKeepSeparateGatesRegardlessOfRegistrationOrder() {
        var section = ConfigRegistry.section("fixture", "Fixture");
        assertNull(section.master());
        section.addBoolean("fixture.parent", "Parent", false, "", "", "", "");
        var group = section.group("detail", "Detail");
        group.addChild("fixture.parent", "fixture.child", "Child", true, "", "", "", "");
        section.master("fixture.enabled", "Enabled", true, "", "", "", "");
        group.addChoice(null, "fixture.mode", "Mode", new double[]{1, 2}, new String[]{"A", "B"}, 2, "");
        assertSame(section, ConfigRegistry.get("fixture"));
        assertSame(section.master(), section.booleans.get(0));
        assertNull(ConfigRegistry.gateOf("fixture.enabled"));
        assertEquals("fixture.enabled", ConfigRegistry.gateOf("fixture.parent"));
        assertEquals("fixture.parent", ConfigRegistry.gateOf("fixture.child"));
        assertEquals("fixture.enabled", ConfigRegistry.gateOf("fixture.mode"));
        assertEquals(2.0, ConfigRegistry.numberDefaultOf("fixture.mode", 0));
        assertFalse(ConfigRegistry.defaultOf("fixture.parent", true));
        assertThrows(IllegalArgumentException.class, () ->
                group.addChild("same", "same", "", false, "", "", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                group.addChoice(null, "empty", "", new double[0], new String[0], 0, ""));
    }

    @Test
    void concurrentRegistrationKeepsOneGroupAndGatesEveryOption() throws Exception {
        var section = ConfigRegistry.section("parallel", "Parallel");
        var pool = Executors.newFixedThreadPool(4);
        var start = new CountDownLatch(1);
        var tasks = new ArrayList<Future<?>>();
        try {
            for (int i = 0; i < 32; i++) {
                String key = "parallel." + i;
                tasks.add(pool.submit(() -> {
                    start.await();
                    return section.group("common", "Common").addBoolean(key, key, true, "", "", "", "");
                }));
            }
            start.countDown();
            section.master("parallel.enabled", "Master", true, "", "", "", "");
            for (var task : tasks) assertSame(task.get(5, TimeUnit.SECONDS), section.groups.get(0));
            assertEquals(1, section.groups.size());
            assertEquals(33, section.booleans.size());
            for (int i = 0; i < 32; i++)
                assertEquals("parallel.enabled", ConfigRegistry.gateOf("parallel." + i));
        } finally {
            pool.shutdownNow();
        }
    }
}
