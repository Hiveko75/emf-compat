package strm.essentialemfcompat;

import dbrighthd.elytratrails.rendering.Emitter;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LegacyTrailsTest {
    @Test
    void replacesOnlyTheCurrentFramesMatchingSnapPair() {
        var sample = new WingMeasurement();
        for (int x : new int[]{2, -2, 1, -1}) sample.corners.addVertex(x, 0, 0);
        sample.locate(10, 20, 30, 0, 1, 2, 3);
        var tips = new LegacyTrails.Tips();
        tips.set(17, sample);
        sample.clear();
        var original = List.of(new Emitter(Vec3.ZERO, true, "elytra", "left_wing", true),
                new Emitter(Vec3.ZERO, false, "elytra", "right_wing", true));
        var snap = new HashMap<Integer, List<Emitter>>();
        snap.put(6, original);
        assertSame(original, tips.replace(18, 6, original, snap));
        assertSame(original, tips.replace(17, 7, original, snap));
        assertSame(original, snap.get(6));
        var four = tips.replace(17, 6, original, snap);
        assertEquals(4, four.size());
        assertEquals(new Vec3(12, 20, 30), four.get(0).position());
        assertEquals(new Vec3(9, 20, 30), four.get(3).position());
        assertEquals(four, snap.get(6));
    }
}
