package strm.touchnmotion.gesture;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.EMFCompatConfig;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.interaction.Candidate;
import strm.touchnmotion.interaction.Effector;
import strm.touchnmotion.interaction.InteractionContext;
import strm.touchnmotion.platform.Platform;
import strm.touchnmotion.pose.BodyPose;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GestureClientTest extends ClientFixture {
    private static final class Timed extends Gesture {
        private boolean sustain = true;
        private final boolean poise;

        private Timed(boolean poise) {
            this.poise = poise;
        }

        @Override public String id() { return "timed"; }
        @Override public boolean isEnabled() { return true; }
        @Override protected boolean poises() { return poise; }
        @Override protected boolean poised(InteractionContext context, Play play) { return poise; }
        @Override protected long waitNanos() { return 100_000_000L; }
        @Override protected float holdAt() { return .15f; }
        @Override protected boolean sustain(Play play) { return sustain; }
        @Override protected void pose(Play play, float phase, BodyPose out) {
            if (play.kind == 1) out.right = new float[]{phase, 0, 0, 0};
            out.letGo = .5f;
        }
    }

    @Test
    void waitsForReadinessThenHoldsAndReleasesWithoutSwingingTwice() {
        var gesture = new Timed(false);
        var context = mock(InteractionContext.class);
        when(context.player()).thenReturn(player);
        when(context.dt()).thenReturn(.2);
        var play = gesture.trigger(player, 1, Vec3.ZERO);
        var out = new ArrayList<Candidate>();
        when(context.now()).thenReturn(play.at, play.at + 100_000_000L, play.at + 120_000_000L);
        gesture.collect(context, out);
        verify(context).decide("wait");
        when(player.isSleeping()).thenReturn(true);
        gesture.collect(context, out);
        verify(context).decide("defer");
        assertTrue(play.pending);
        assertTrue(out.isEmpty());
        when(player.isSleeping()).thenReturn(false);
        gesture.collect(context, out);
        assertFalse(play.pending);
        assertEquals(0f, play.phase);
        assertEquals(Candidate.Swing.QUIET, out.getFirst().swing());
        assertTrue(out.getFirst().aims().containsKey(Effector.RIGHT_ARM));
        verify(context).claimArms();
        gesture.collect(context, out);
        assertEquals(.1f, play.phase);
        gesture.collect(context, out);
        gesture.collect(context, out);
        assertEquals(.15f, play.phase);
        assertEquals(.2f, play.held);
        gesture.sustain = false;
        for (int i = 0; i < 4; i++) gesture.collect(context, out);
        assertFalse(play.shows);
        verify(context).decide("let go");
        for (int i = 0; i < 5; i++) gesture.collect(context, out);
        assertFalse(play.playing);
        assertEquals(1f, play.phase);
    }

    @Test
    void staleGesturesExpireAndBodyOnlyPosesLeaveHandsFree() {
        var gesture = new Timed(false);
        var context = mock(InteractionContext.class);
        when(context.player()).thenReturn(player);
        var play = gesture.trigger(player, 2, Vec3.ZERO);
        when(context.now()).thenReturn(play.at + 3_000_000_000L);
        var out = new ArrayList<Candidate>();
        gesture.collect(context, out);
        verify(context).decide("dropped");
        assertFalse(play.pending);
        gesture.trigger(player, 2, Vec3.ZERO);
        when(context.now()).thenReturn(play.at + 100_000_000L);
        gesture.collect(context, out);
        verify(context).decide("body");
        assertTrue(play.shows);
        assertNull(play.primary);
        assertTrue(out.isEmpty());
        verify(context, never()).claimArms();
    }

    @Test
    void remoteSwingIsDetectedOnceAndAgainWhenTheSwingTimeRestarts() {
        var gesture = new Timed(true);
        client.player = null;
        var play = gesture.play(player);
        var context = mock(InteractionContext.class);
        when(context.player()).thenReturn(player);
        when(context.now()).thenReturn(System.nanoTime());
        when(context.dt()).thenReturn(.05);
        platform.when(() -> Platform.swinging(player)).thenReturn(true);
        platform.when(() -> Platform.swingTime(player)).thenReturn(2, 3, 0);
        var out = new ArrayList<Candidate>();
        gesture.collect(context, out);
        assertTrue(play.swingBegan);
        assertTrue(play.acted);
        gesture.collect(context, out);
        assertFalse(play.swingBegan);
        gesture.collect(context, out);
        assertTrue(play.swingBegan);
        settings.when(() -> EMFCompatConfig.getBoolean(Gesture.KEY_OTHERS, true)).thenReturn(false);
        platform.when(() -> Platform.swingTime(player)).thenReturn(5);
        gesture.collect(context, out);
        assertEquals(0, play.swingTime);
    }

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
