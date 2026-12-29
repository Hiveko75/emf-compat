package strm.touchnmotion.motion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PartInertiaTest {
    private final UUID player = UUID.randomUUID();
    private final List<Integer> cuts = new ArrayList<>();
    private final PartInertia part = new PartInertia(2, 0.1, (id, index, channel, change) -> {
        assertEquals(player, id);
        assertEquals(2, index);
        assertTrue(Math.abs(change) > .3);
        cuts.add(channel);
    });

    @Test
    void cutsCarryRotationsAndPivotsUntilHeld() {
        float[] value = new float[6];
        part.advance(value, .02, player, false, false);
        value[0] = 1;
        value[4] = -4;
        part.advance(value, .02, player, false, false);
        assertEquals(List.of(0, 4), cuts);
        assertTrue(part.offset(0) < 0);
        assertTrue(part.offset(4) > 0);
        part.hold(value);
        part.advance(value, .02, player, false, false);
        for (int c = 0; c < 6; c++) assertEquals(0f, part.offset(c));
        assertEquals(2, cuts.size());
    }

    @Test
    void headOnlyCarriesRoll() {
        part.advance(new float[6], 0, player, false, true);
        part.advance(new float[]{1, 1, 1, 4, 4, 4}, .02, player, false, true);
        assertEquals(List.of(2), cuts);
        assertTrue(part.offset(2) < 0);
        for (int c : new int[]{0, 1, 3, 4, 5}) assertEquals(0f, part.offset(c));
    }

    @Test
    void noCutDuringCrouchOrAcrossAngleWrap() {
        float[] value = new float[6];
        part.hold(value);
        value[1] = 3.13f;
        part.advance(value, 0, player, false, false);
        value[1] = -3.13f;
        part.advance(value, .02, player, false, false);
        value[0] = 1;
        value[5] = 5;
        part.advance(value, .02, player, true, false);
        assertTrue(cuts.isEmpty());
    }

    @Test
    void slowTravelAndPredictableFastTravelAreNotCuts() {
        float[] value = new float[6];
        part.hold(value);
        value[0] = .5f;
        value[3] = 3f;
        part.advance(value, .1, player, false, false);
        value[0] = 1f;
        value[3] = 6f;
        part.advance(value, .02, player, true, false);
        value[0] = 1.5f;
        value[3] = 9f;
        part.advance(value, .02, player, false, false);
        assertTrue(cuts.isEmpty());
    }
}
