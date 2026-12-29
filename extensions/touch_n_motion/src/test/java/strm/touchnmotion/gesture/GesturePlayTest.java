package strm.touchnmotion.gesture;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class GesturePlayTest {
    @Test
    void nestedClickAndFailureLeaveTheOuterReplayGuardIntact() {
        assertFalse(Gesture.replaying());
        Gesture.replay(() -> {
            assertTrue(Gesture.replaying());
            assertThrows(IllegalStateException.class, () -> Gesture.replay(() -> {
                throw new IllegalStateException("click failed");
            }));
            assertTrue(Gesture.replaying());
        });
        assertFalse(Gesture.replaying());
    }

    @Test
    void deferredActionWaitsForContactThenSettlesAfterItsWork() {
        var play = new Gesture.Play();
        var calls = new AtomicInteger();
        play.acted = true;
        play.playing = true;
        play.deferred = calls::incrementAndGet;
        play.advance(1, .02f);
        play.performWhenReady();
        assertEquals(0, calls.get());
        assertNotNull(play.deferred);
        play.advance(1, .4f);
        play.performWhenReady();
        assertEquals(1, calls.get());
        assertNull(play.deferred);
        play.workFor(.025f, 0);
        assertEquals(.5f, play.work, 1e-6);
        assertFalse(play.back);
        play.workFor(.25f, .5);
        assertTrue(play.back);
        play.advance(0, .05f);
        assertTrue(play.playing);
        play.advance(0, 1f);
        assertFalse(play.playing);
        assertFalse(play.acted);
        assertFalse(play.back);
        assertEquals(0f, play.level);
        assertEquals(0f, play.speed);
        assertEquals(0f, play.work);
    }

    @Test
    void movingAwayDropsTheActionBeforeItCanRun() {
        var play = new Gesture.Play();
        play.deferred = () -> fail("cancelled click");
        play.cancel();
        assertNull(play.deferred);
        assertTrue(play.back);
    }

    @Test
    void shortBrushesDoNotTriggerAndLandingOnlyTriggersOnce() {
        var exposure = new ShakeOff.Exposure();
        assertNull(exposure.advance(.1f, true, false, false, true));
        assertNull(exposure.advance(1, false, false, false, true));
        assertNull(exposure.advance(1.5f, true, false, false, true));
        assertNull(exposure.advance(.4f, false, false, false, true));
        assertNull(exposure.advance(.3f, false, false, false, false));
        assertEquals(ShakeOff.KEY_WATER, exposure.advance(.1f, false, false, false, true));
        assertNull(exposure.advance(1, false, false, false, true));
    }

    @Test
    void lastSurfaceWinsAndLongAirborneDelaysExpire() {
        var exposure = new ShakeOff.Exposure();
        assertNull(exposure.advance(1.5f, true, true, false, true));
        assertEquals(ShakeOff.KEY_SNOW, exposure.advance(.6f, false, false, false, true));
        assertNull(exposure.advance(1.5f, true, true, true, true));
        assertEquals(ShakeOff.KEY_MUD, exposure.advance(.6f, false, false, false, true));
        assertNull(exposure.advance(1.5f, false, false, true, true));
        assertNull(exposure.advance(6.1f, false, false, false, false));
        assertNull(exposure.advance(.1f, false, false, false, true));
    }
}
