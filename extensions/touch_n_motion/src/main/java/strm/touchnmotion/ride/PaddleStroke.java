package strm.touchnmotion.ride;

import net.minecraft.util.Mth;
import strm.touchnmotion.interaction.Smoothing;

/** One paddle, indexed by the hand holding it. Forward in model space is -z. */
final class PaddleStroke {
    private static final float FULL_PULL = 28f;
    private static final double ACTIVE_SECONDS = 0.22;
    private static final double LOAD_SECONDS = 0.06;

    private float rowing;
    private float out;
    private float load;
    private float previous;
    private boolean seen;

    void clear() {
        rowing = 0;
        load = 0;
        seen = false;
    }

    void update(boolean active, double dt, float position, float middle, float far, float time) {
        rowing += ((active ? 1f : 0f) - rowing) * Smoothing.follow(dt, ACTIVE_SECONDS);
        float span = Math.max(1f, Math.abs(far - middle));
        out = Mth.clamp((position - middle) / span, -1f, 1f);

        // A deeper blade makes pushing the handle away from the body harder.
        float speed = seen && dt > 1e-4 ? (float) ((position - previous) / dt) : 0f;
        previous = position;
        seen = true;
        float deep = 1f - (Mth.sin(-time) + 1f) / 2f;
        float force = active ? Mth.clamp(speed / FULL_PULL, 0f, 1f) * (0.25f + 0.75f * deep) : 0f;
        load += (force - load) * Smoothing.follow(dt, LOAD_SECONDS);
    }

    float rowing() {
        return rowing;
    }

    float out() {
        return out;
    }

    float load() {
        return load;
    }
}
