package strm.emfcompat.parcool.compat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PackBlendTest {
    @Test
    void limbsCanRestartWhileTheTorsoKeepsItsOwnClock() {
        long first = 5_000_000_000L;
        long torso = PackBlend.started(-1, true, first);
        assertEquals(0f, PackBlend.ease(torso, first));
        assertEquals(.5f, PackBlend.ease(torso, first + 100_000_000));
        long later = first + 300_000_000;
        assertEquals(torso, PackBlend.started(torso, true, later));
        long hidden = PackBlend.started(torso, false, later);
        assertEquals(-1, hidden);
        assertEquals(1f, PackBlend.ease(torso, later));
        long restarted = PackBlend.started(hidden, true, later);
        assertEquals(0f, PackBlend.ease(restarted, later));
        assertEquals(1f, PackBlend.ease(restarted, later + 200_000_000));
    }

    @Test
    void onlyOlderNonLeanAnimationsAreRemovedInTheSecondTorsoPass() {
        var all = new ArrayList<>(List.of("roll", "lean", "slide", "turn", "vault", "pole"));
        var before = List.copyOf(all);
        assertEquals(List.of("roll", "slide"), PackBlend.earlier(all, List.of("lean"), List.of("turn", "pole")));
        assertTrue(PackBlend.earlier(all, List.of(), List.of("roll")).isEmpty());
        assertEquals(before, PackBlend.earlier(all, List.of(), List.of()));
        assertEquals(before, all);
    }
}
