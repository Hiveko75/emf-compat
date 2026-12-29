package strm.emfcompat.core;

import org.joml.Matrix4f;
import strm.emfcompat.core.CrouchNormalizer.Mode;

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
    private final Frame[] frames = new Frame[32];
    private final Matrix4f delta = new Matrix4f();
    private int depth;

    private CrouchCapture() {
    }

    public static void begin(Matrix4f pose, Mode mode) {
        LOCAL.get().push(pose, mode);
    }

    public static void finish(Matrix4f pose) {
        LOCAL.get().restore(pose);
    }

    private void push(Matrix4f pose, Mode mode) {
        if (depth == 0 && mode == Mode.NONE) return;
        if (depth == frames.length) {
            // Drop the oldest capture. A missing correction is safer than applying the wrong one.
            Frame oldest = frames[0];
            System.arraycopy(frames, 1, frames, 0, depth - 1);
            frames[--depth] = oldest;
        }
        Frame frame = frames[depth];
        if (frame == null) {
            frame = new Frame();
            frames[depth] = frame;
        }
        depth++;
        frame.target = pose;
        frame.mode = mode;
        if (mode != Mode.NONE) frame.before.set(pose);
    }

    private void restore(Matrix4f pose) {
        // If a nested render was cancelled, unwind it when its caller resumes.
        int index = depth - 1;
        while (index >= 0 && frames[index].target != pose) index--;
        if (index < 0) return;
        while (depth > index) frames[--depth].target = null;
        Frame frame = frames[index];
        correct(frame.before, pose, frame.mode);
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
