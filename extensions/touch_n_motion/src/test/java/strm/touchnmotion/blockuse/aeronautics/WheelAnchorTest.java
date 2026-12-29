package strm.touchnmotion.blockuse.aeronautics;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WheelAnchorTest {
    private final Object level = new BlockPos(0, 0, 0);
    private final Object seat = new BlockPos(1, 0, 0);
    private final BlockPos rim = new BlockPos(2, 1, 0);
    private final BlockPos other = new BlockPos(3, 1, 0);
    private final Map<BlockPos, Double> distances = new HashMap<>();
    private int probes;
    private final WheelAnchor<Map<BlockPos, Double>> anchor = new WheelAnchor<>((world, pos) -> {
        probes++;
        return world.getOrDefault(pos, Double.POSITIVE_INFINITY);
    });

    private BlockPos update(BlockPos candidate) {
        return anchor.update(distances, level, seat, candidate);
    }

    @Test
    void keepsAnImmutableAnchorWhenLookingAwayButDropsARemovedWheel() {
        var mutable = rim.mutable();
        distances.put(rim, 3.0);
        assertEquals(rim, update(mutable));
        assertEquals(1, probes);
        mutable.move(1, 0, 0);
        assertEquals(rim, update(null));
        assertEquals(rim, update(other));
        distances.remove(rim);
        assertNull(update(null));
    }

    @Test
    void onlyReachableWheelsCanReplaceTheGrip() {
        distances.put(rim, 2.0);
        distances.put(other, Math.nextUp(3.0));
        assertEquals(rim, update(rim));
        assertEquals(rim, update(other));
        distances.put(other, .5);
        assertEquals(other, update(other));
        distances.put(other, Double.NaN);
        assertNull(update(null));
        distances.put(rim, 1.0);
        assertEquals(rim, update(rim));
        distances.put(rim, 3.1);
        int before = probes;
        assertNull(update(rim));
        assertEquals(before + 1, probes);
    }

    @Test
    void sameCoordinatesDoNotTransferBetweenSeatsOrLevels() {
        distances.put(rim, 2.0);
        assertEquals(rim, update(rim));
        assertNull(anchor.update(distances, level, new BlockPos(1, 0, 0), null));
        assertEquals(rim, update(rim));
        assertNull(anchor.update(distances, new BlockPos(0, 0, 0), seat, null));
        assertEquals(rim, update(rim));
        assertNull(anchor.update(distances, level, null, rim));
        assertNull(update(null));
        assertNull(anchor.update(distances, null, seat, rim));
        assertEquals(rim, update(rim));
        anchor.clear();
        assertNull(update(null));
    }
}
