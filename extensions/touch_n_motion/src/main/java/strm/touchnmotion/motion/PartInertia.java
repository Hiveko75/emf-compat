package strm.touchnmotion.motion;

import strm.emfcompat.core.ik.IKMath;

import java.util.UUID;

/** Motion history of one part, with rotation channels first and pivot channels last. */
final class PartInertia {
    private static final int CHANNELS = 6;
    private static final float CUT_TURN = 0.3f;
    private static final float CUT_TURN_SPEED = 15f;
    private static final float CUT_MOVE = 2f;
    private static final float CUT_MOVE_SPEED = 60f;
    private static final float MAX_CARRY_TURN = 6f;
    private static final float MAX_CARRY_MOVE = 20f;

    @FunctionalInterface
    interface Trace {
        void cut(UUID player, int part, int channel, float change);
    }

    private final float[] last = new float[CHANNELS];
    private final float[] speed = new float[CHANNELS];
    private final Spring[] offset = new Spring[CHANNELS];
    private final double halfLife;
    private final int index;
    private final Trace trace;
    private boolean seen;

    PartInertia(int index, double halfLife, Trace trace) {
        this.index = index;
        this.halfLife = halfLife;
        this.trace = trace;
        for (int c = 0; c < CHANNELS; c++) offset[c] = new Spring();
    }

    float offset(int channel) {
        return offset[channel].value;
    }

    /** Other mods own the pose while held. Release with no residual momentum. */
    void hold(float[] value) {
        for (int c = 0; c < CHANNELS; c++) {
            offset[c].value = 0f;
            offset[c].velocity = 0f;
            speed[c] = 0f;
        }
        remember(value);
    }

    private void remember(float[] value) {
        System.arraycopy(value, 0, last, 0, CHANNELS);
        seen = true;
    }

    void advance(float[] value, double dt, UUID uuid, boolean noCuts, boolean head) {
        if (!seen || dt <= 0) {
            remember(value);
            return;
        }
        for (int c = 0; c < CHANNELS; c++) {
            // Pitch and yaw follow the camera. The head's pivot follows the torso.
            if (head && c < 2) continue;
            if (!(head && c >= 3)) step(c, value[c], dt, uuid, noCuts);
            last[c] = value[c];
        }
    }

    private void step(int c, float value, double dt, UUID uuid, boolean noCuts) {
        boolean turn = c < 3;
        float change = turn ? IKMath.wrap(value - last[c]) : value - last[c];
        float rate = (float) (change / dt);
        // Fast, continuous movement (such as sprinting) follows the previous velocity.
        float miss = Math.abs(change - (float) (speed[c] * dt));
        boolean cut = turn
                ? miss > CUT_TURN && Math.abs(rate) > CUT_TURN_SPEED
                : miss > CUT_MOVE && Math.abs(rate) > CUT_MOVE_SPEED;
        Spring spring = offset[c];
        if (cut && !noCuts) {
            float max = turn ? MAX_CARRY_TURN : MAX_CARRY_MOVE;
            spring.value -= change;
            spring.velocity = Math.max(-max, Math.min(max, spring.velocity + speed[c]));
            trace.cut(uuid, index, c, change);
        } else {
            speed[c] = rate;
        }
        spring.update(0f, halfLife, dt);
    }
}
