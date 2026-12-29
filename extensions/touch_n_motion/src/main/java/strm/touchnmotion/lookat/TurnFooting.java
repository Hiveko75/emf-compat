package strm.touchnmotion.lookat;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import strm.touchnmotion.interaction.Ease;
import strm.touchnmotion.torso.Stride;

import java.util.Arrays;

/** The yaw, in radians, at which each foot last touched the ground during a stationary turn. */
final class TurnFooting {
    private static final float STEP_SECONDS = 0.26f;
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

    void advance(Stride stride, ModelPart[] legs, boolean grounded, float turn, float target, double velocity, double dt) {
        if (!grounded) {
            // Walking gives control back to the pack's stride.
            stride.settle(dt, .1);
            align(turn);
            return;
        }
        if (stride.stepping < 0) {
            int foot = next(turn, target, velocity);
            if (foot >= 0) stride.begin(foot, new Vector3f());
        }
        for (int i = 0; i < 2; i++) {
            if (i != stride.stepping) stride.feet[i].set(stood(legs[i], turn - yaw(i)));
        }
        if (stride.stepping >= 0) {
            int foot = stride.stepping;
            stride.advance(dt, STEP_SECONDS);
            if (stride.stepping < 0) land(foot, turn);
        }
    }

    /** Where a sole put down {@code off} radians of the body's turn ago stands now, model pixels from under its hip. */
    private static Vector3f stood(ModelPart leg, float off) {
        // The model went round to the right by off; what stands on the ground went round to the left in it.
        float c = Mth.cos(off), s = Mth.sin(off);
        return new Vector3f(leg.x * c - leg.z * s - leg.x, 0f, leg.x * s + leg.z * c - leg.z);
    }

    float twist(int foot, float turn, int stepping, float progress) {
        float off = turn - planted[foot];
        return -(foot == stepping ? off * (1f - Ease.smooth(progress)) : off);
    }
}
