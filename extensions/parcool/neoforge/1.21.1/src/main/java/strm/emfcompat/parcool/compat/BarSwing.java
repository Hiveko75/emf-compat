package strm.emfcompat.parcool.compat;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One hand moving along a bar. At least one hand must keep its grip. */
final class BarSwing {
    private static final double RELEASE_AFTER = 0.45;
    private static final double SWING_OVER = 0.55;
    private static final double REGRIP_AHEAD = 0.4;
    private static final double BACK_TO_GRIP = 0.12;
    private static final float DROP_SECONDS = 0.25f;
    static final float HANGING_X = -0.15f;

    private Vec3 grip;
    private boolean released;
    private int way;
    private double releasedAt;
    private long releasedNanos;
    private float fromX;
    private float fromZ;
    private float forward;
    private float drop;

    Vec3 advance(Vec3 center, Vec3 axis, double along, @Nullable BarSwing other,
                 long now, float x, float z) {
        double base = center.dot(axis);
        Vec3 under = center.add(axis.scale(along - base));
        if (grip == null || Math.abs(grip.y - under.y) > 0.25) {
            grip = under;
            released = false;
        }
        if (!released && (other == null || !other.released)) {
            tryRelease(along, axis, now, x, z);
        }
        if (!released) return grip;

        double moved = (along - releasedAt) * way;
        if (moved < -BACK_TO_GRIP) {
            released = false;
            return grip;
        }
        Vec3 ahead = center.add(axis.scale(along - base + way * REGRIP_AHEAD));
        if (moved >= SWING_OVER) {
            grip = ahead;
            released = false;
            return grip;
        }
        forward = smoothStep((float) Math.max(0, Math.min(1, moved / SWING_OVER)));
        drop = smoothStep(Math.min(1f, (now - releasedNanos) / 1e9f / DROP_SECONDS));
        return ahead;
    }

    private void tryRelease(double along, Vec3 axis, long now, float x, float z) {
        double past = along - grip.dot(axis);
        if (Math.abs(past) <= RELEASE_AFTER) return;
        released = true;
        way = past > 0 ? 1 : -1;
        releasedAt = along;
        releasedNanos = now;
        fromX = x;
        fromZ = z;
    }

    boolean released() {
        return released;
    }

    float phase() {
        return released ? 0.3f + 0.7f * forward : 0f;
    }

    float angleX(float target) {
        float start = nearHanging(fromX);
        float hang = start + (HANGING_X - start) * drop;
        return hang + (nearHanging(target) - hang) * forward;
    }

    float angleZ(float target) {
        float hang = fromZ * (1f - drop);
        return hang + (target - hang) * forward;
    }

    private static float smoothStep(float value) {
        return value * value * (3f - 2f * value);
    }

    private static float nearHanging(float angle) {
        while (angle - HANGING_X > Math.PI) angle -= (float) (2 * Math.PI);
        while (angle - HANGING_X < -Math.PI) angle += (float) (2 * Math.PI);
        return angle;
    }
}
