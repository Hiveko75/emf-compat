package strm.emfcompat.core;

import org.joml.Matrix4f;
import strm.emfcompat.core.CrouchNormalizer.Mode;

import java.util.ArrayDeque;

/**
 * Pairs the two rotation hooks even when a mod renders another entity in between.
 * The renderer owns the pose matrix for the duration of this part of the render.
 * Each thread reuses its own scratch space, without retaining any entity or level.
 */
public final class CrouchCapture {
    private static final ThreadLocal<CrouchCapture> LOCAL = ThreadLocal.withInitial(CrouchCapture::new);

    private static final class Frame {
        final Matrix4f before = new Matrix4f();
        Matrix4f target;
        Mode mode;
    }

    // Bound storage even if a third-party injection repeatedly cancels the second hook.
    private static final int CAPACITY = 32;
    private final ArrayDeque<Frame> pending = new ArrayDeque<>();
    private final ArrayDeque<Frame> free = new ArrayDeque<>();
    private final Matrix4f delta = new Matrix4f();

    private CrouchCapture() {
    }

    public static void begin(Matrix4f pose, Mode mode) {
        LOCAL.get().push(pose, mode);
    }

    public static void finish(Matrix4f pose) {
        LOCAL.get().restore(pose);
    }

    private void push(Matrix4f pose, Mode mode) {
        if (pending.isEmpty() && mode == Mode.NONE) return;
        Frame frame = pending.size() == CAPACITY ? pending.removeFirst() : free.pollLast();
        if (frame == null) frame = new Frame();
        frame.target = pose;
        frame.mode = mode;
        if (mode != Mode.NONE) frame.before.set(pose);
        pending.addLast(frame);
    }

    private void restore(Matrix4f pose) {
        // If a nested render was cancelled, unwind it when its caller resumes.
        Frame frame = pending.peekLast();
        if (frame == null) return;
        boolean interrupted = frame.target != pose;
        if (interrupted) {
            if (pending.stream().noneMatch(entry -> entry.target == pose)) return;
            while (pending.getLast().target != pose) pending.removeLast();
            frame = pending.getLast();
        }
        pending.removeLast();
        frame.target = null;
        correct(frame.before, pose, frame.mode);
        if (interrupted && pending.isEmpty()) LOCAL.remove();
        else free.addLast(frame);
    }

    static void normalise(Matrix4f before, Matrix4f pose, Mode mode) {
        LOCAL.get().correct(before, pose, mode);
    }

    private void correct(Matrix4f before, Matrix4f pose, Mode mode) {
        if (mode == Mode.NONE) return;
        delta.set(before).invert().mul(pose);
        float dy = delta.m31();
        if (!delta.isFinite() || dy == 0f || (mode == Mode.DOWNWARD_ONLY && dy > 0f)) return;
        delta.m31(0f);
        pose.set(before).mul(delta);
    }
}
