package strm.essentialemfcompat;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.lang.ref.WeakReference;

/**
 * Which corner of a wings model is the tip, one per side.
 *
 * <p>A cosmetic says nothing about where its tips are, so the outermost corner on each side of the player is taken.
 * Essential writes the corners of one model in the same order on every frame, so the corner is remembered by its
 * number and followed from then on: the trail moves with the animated wing and does not jump between corners.
 *
 * <p>The first frame can show folded wings. Another corner takes over when it once reaches clearly farther out than
 * the followed one ever did ({@link #CLEARLY}). The reach only grows, so this settles with the first full spread.
 */
final class WingTips {
    /** Blocks from the middle of the player. Closer than this is a back piece, not a wing (the body ends at 0.25). */
    static final float LEAST_REACH = 0.3f;
    /** Two pixels of the player model, in blocks. */
    static final float CLEARLY = 2 / 16f;
    /** Half a pixel of the player model. */
    static final float EQUAL = 1 / 32f;

    // The private draw is centred on the player. Essential can park hidden parts
    // thousands of blocks away. Leave room for oversized cosmetics.
    private static final float MAX_DISTANCE_SQUARED = 32 * 32;

    private WeakReference<Object> model = new WeakReference<>(null);
    private final Matrix4f back = new Matrix4f();
    private int corners = -1;
    /** Number of the followed corner, -1 for a side without a wing. */
    private int left = -1;
    private int right = -1;
    private float leftReach;
    private float rightReach;

    /**
     * Looks at one frame.
     *
     * @param shown     the model the corners belong to; another model starts the search again, as does another
     *                  number of corners (parts of the cosmetic were switched on or off)
     * @param xyz       the corners, three numbers each, as they are drawn
     * @param count     how many corners
     * @param playerBox from the player model's own space to the space of the corners
     */
    void look(Object shown, float[] xyz, int count, Matrix4fc playerBox) {
        if (model.get() != shown || corners != count) {
            model = new WeakReference<>(shown);
            corners = count;
            left = right = -1;
            leftReach = rightReach = 0;
        }
        // A hidden corner can still be the remembered tip at the same vertex count.
        if ((left >= 0 && !nearPlayer(xyz, left * 3)) || (right >= 0 && !nearPlayer(xyz, right * 3))) {
            left = right = -1;
            leftReach = rightReach = 0;
        }
        back.set(playerBox).invert();
        if (!back.isFinite()) {
            left = right = -1;
            leftReach = rightReach = 0;
            return;
        }
        int farLeft = -1;
        int farRight = -1;
        float most = 0;
        float least = 0;
        for (int i = 0, at = 0; i < count; i++, at += 3) {
            if (!nearPlayer(xyz, at)) continue;
            // Only the sideways part: in the game's player model, the left side is +x.
            float x = back.m00() * xyz[at] + back.m10() * xyz[at + 1] + back.m20() * xyz[at + 2] + back.m30();
            if (!Float.isFinite(x)) continue;
            if (x > 0 && farther(back, xyz, x, i, most, farLeft)) {
                most = Math.max(most, x);
                farLeft = i;
            } else if (x < 0 && farther(back, xyz, -x, i, -least, farRight)) {
                least = Math.min(least, x);
                farRight = i;
            }
        }
        // A beat can bring both tips to the same side. Do not steal the other wing's
        // corner or learn a new maximum from a folded pose. Reacquire together on spread.
        boolean spread = most >= LEAST_REACH && -least >= LEAST_REACH;
        if (!spread && (left >= 0 || right >= 0)) return;
        // Even a full crossing is possible. Model identity and vertex count reset the search.
        if (left >= 0 && right >= 0 && (sideways(back, xyz, left) <= 0 || sideways(back, xyz, right) >= 0)) return;
        if (spread && (left < 0 || right < 0)) {
            left = right = -1;
            leftReach = rightReach = 0;
        }
        if (farLeft != right && most >= LEAST_REACH && (left < 0 || most > leftReach + CLEARLY)) left = farLeft;
        if (farRight != left && -least >= LEAST_REACH && (right < 0 || -least > rightReach + CLEARLY)) right = farRight;
        // How far the followed corners themselves have been out, not the outermost corner of the frame.
        if (left >= 0) leftReach = Math.max(leftReach, sideways(back, xyz, left));
        if (right >= 0) rightReach = Math.max(rightReach, -sideways(back, xyz, right));
    }

    /** Up and down in the player model's space, up is negative. */
    static float height(Matrix4f back, float[] xyz, int corner) {
        int at = corner * 3;
        return back.m01() * xyz[at] + back.m11() * xyz[at + 1] + back.m21() * xyz[at + 2] + back.m31();
    }

    /**
     * Many wings are flat boxes whose outer edge is upright: two corners reach equally far. The upper one is taken, or
     * the two sides could end up with different ones.
     */
    static boolean farther(Matrix4f back, float[] xyz, float reach, int corner, float most, int far) {
        if (far < 0 || Math.abs(reach - most) > EQUAL) return reach > most;
        return height(back, xyz, corner) < height(back, xyz, far) - EQUAL;
    }

    static boolean nearPlayer(float[] xyz, int at) {
        float x = xyz[at], y = xyz[at + 1], z = xyz[at + 2];
        return x * x + y * y + z * z <= MAX_DISTANCE_SQUARED;
    }

    static float sideways(Matrix4f back, float[] xyz, int corner) {
        int at = corner * 3;
        return back.m00() * xyz[at] + back.m10() * xyz[at + 1] + back.m20() * xyz[at + 2] + back.m30();
    }

    int left() {
        return left;
    }

    int right() {
        return right;
    }
}
