package strm.touchnmotion.gesture;

import org.junit.jupiter.api.Test;
import strm.emfcompat.core.EMFCompatConfig;
import strm.touchnmotion.ClientFixture;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GestureClientTest extends ClientFixture {
    @Test
    void cancellingBeforeContactDoesNotReplayTheDeferredClick() {
        var play = new Gesture.Play();
        Gesture gesture = mock(Gesture.class, CALLS_REAL_METHODS);
        play.acted = true;
        play.deferred = () -> fail("cancelled click");
        when(gesture.lost(play)).thenReturn(true);
        gesture.spring(play, .1f);
        assertNull(play.deferred);
        assertFalse(play.acted);
        assertEquals(0f, play.level);
    }

    @Test
    void whenCancellationIsOffTheClickStillWaitsForTheHandAndRunsOnce() {
        settings.when(() -> EMFCompatConfig.getBoolean(Gesture.KEY_CALL_OFF, true)).thenReturn(false);
        var play = new Gesture.Play();
        var action = new AtomicInteger();
        Gesture gesture = mock(Gesture.class, CALLS_REAL_METHODS);
        play.poised = true;
        gesture.spring(play, .05f);
        assertTrue(play.level > 0);
        play.poised = false;
        play.acted = true;
        play.deferred = action::incrementAndGet;
        gesture.spring(play, .05f);
        assertEquals(0, action.get());
        for (int i = 0; i < 80; i++) gesture.spring(play, .05f);
        assertEquals(1, action.get());
        assertEquals(0f, play.level);
        verify(gesture, never()).lost(play);
    }
}
