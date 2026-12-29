package strm.emfcompat.parcool.compat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PackBlendTest {
    @Test
    void nestedPassesKeepTurnOnTheTorsoAndRestoreTheLiveList() {
        List<Object> live = new ArrayList<>(List.of("roll", "lean", "hang", "hand", "pole", "hand"));
        var saved = List.copyOf(live);
        var result = PackBlend.recompute(live, List.of("lean"), List.of("hang", "pole"), live::toString,
                entry -> entry.equals("hang") ? .1 : .2, (from, to, weight) -> {
                    assertEquals("[roll, hang, hand, pole, hand]", from);
                    assertEquals("[hang, hand, pole, hand]", to);
                    assertEquals(.6f, weight, 1e-6);
                    return "blended";
                });
        assertEquals("[roll, hand, hand]", result.limbs());
        assertEquals("blended", result.body());
        assertEquals(saved, live);
    }

    @Test
    void aFailedSecondPassRestoresOrderAndDuplicates() {
        List<Object> live = new ArrayList<>(List.of("vault", "lean", "hang", "vault"));
        var saved = List.copyOf(live);
        assertThrows(IllegalStateException.class, () -> PackBlend.recompute(live,
                List.of("lean"), List.of("hang"), () -> {
                    if (live.contains("hang")) throw new IllegalStateException();
                    return "first";
                }, entry -> 1, (a, b, weight) -> fail()));
        assertEquals(saved, live);
    }

    @Test
    void absentLayersAndAnUnobscuredTurnDoNotInvokeTheMorph() {
        List<Object> live = new ArrayList<>(List.of("lean"));
        var none = PackBlend.recompute(live, List.of("lean"), List.of(), () -> fail(),
                entry -> fail(), (a, b, weight) -> fail());
        assertNull(none.limbs());
        assertNull(none.body());
        live.add("hang");
        var solo = PackBlend.recompute(live, List.of("lean"), List.of("hang"), live::toString,
                entry -> 1, (a, b, weight) -> fail());
        assertNull(solo.limbs());
        assertEquals("[hang]", solo.body());
        live.add(0, "older");
        var missing = PackBlend.recompute(live, List.of("lean"), List.of("hang"), () -> null,
                entry -> 1, (a, b, weight) -> fail());
        assertNull(missing.body());
    }

    @Test
    void onlyNewerRemovedMovesReduceTheRemainingWeight() {
        List<Object> all = List.of("lean", "slide", "turn", "hang");
        assertEquals(1f, PackBlend.keptUnder(all, all, entry -> fail()));
        assertEquals(1f, PackBlend.keptUnder(all, List.of("lean"), entry -> fail()));
        assertEquals(.28f, PackBlend.keptUnder(all, List.of("lean", "turn", "hang"),
                entry -> entry.equals("turn") ? .1 : .2), 1e-6);
        assertEquals(0f, PackBlend.keptUnder(all, List.of("hang"), entry -> .8));
        assertEquals(1f, PackBlend.keptUnder(all, List.of("hang"), entry -> -.5));
    }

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
