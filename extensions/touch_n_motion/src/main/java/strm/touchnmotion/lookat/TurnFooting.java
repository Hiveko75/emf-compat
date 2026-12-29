package strm.touchnmotion.lookat;

import strm.touchnmotion.interaction.Ease;

import java.util.Arrays;

/** The yaw, in radians, at which each foot last touched the ground during a stationary turn. */
final class TurnFooting {
    private static final float STEP_AT = (float) Math.toRadians(14);
    private static final float FEET_BEHIND = (float) Math.toRadians(28);
    private static final float STEP_LEAST = (float) Math.toRadians(5);
    private static final float STEP_HOME = (float) Math.toRadians(0.5);

    private final float[] planted = new float[2];

    void align(float turn) {
        Arrays.fill(planted, turn);
    }

    void land(int foot, float turn) {
        planted[foot] = turn;
    }

    float yaw(int foot) {
        return planted[foot];
    }

    float lowerLimit() {
        return Math.max(planted[0], planted[1]) - FEET_BEHIND;
    }

    float upperLimit() {
        return Math.min(planted[0], planted[1]) + FEET_BEHIND;
    }

    boolean atRest(float turn, int stepping) {
        return Math.abs(turn) < 1e-3f && stepping < 0
                && Math.abs(planted[0]) < 1e-3f && Math.abs(planted[1]) < 1e-3f;
    }

    /** Move the foot furthest behind. Allow small offsets until the body returns home. */
    int next(float turn, float target, double velocity) {
        boolean home = Math.abs(target) < 1e-3f;
        boolean settled = Math.abs(velocity) < 0.05f;
        int foot = Math.abs(turn - planted[0]) >= Math.abs(turn - planted[1]) ? 0 : 1;
        float off = Math.abs(turn - planted[foot]);
        if (off > STEP_AT || settled && off > (home ? STEP_HOME : STEP_LEAST)) return foot;
        if (home && settled && Math.abs(turn) < STEP_HOME) align(turn);
        return -1;
    }

    float twist(int foot, float turn, int stepping, float progress) {
        float off = turn - planted[foot];
        return -(foot == stepping ? off * (1f - Ease.smooth(progress)) : off);
    }
}
