package strm.touchnmotion.motion;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** One player's inertia. Armour redraws share the same offsets without integrating a second time. */
final class InertiaFrame {
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final int HEAD = 0, TORSO = 1, RIGHT_ARM = 2, LEFT_ARM = 3;
    private static final double[] HALF_LIFE = {0.10, 0.12, 0.09, 0.09, 0.07, 0.07};
    private static final double MAX_FRAME = 0.1;
    private static final double CROUCH_SECONDS = 0.3;

    interface Model<P> {
        float[] channels(P part);
        void rotate(P part, PartInertia motion);
        void translate(P part, PartInertia motion);
    }

    private float frame = Float.NaN;
    private long at;
    private long crouchedAt;
    private boolean seen;
    private boolean crouching;
    private boolean advance;
    private boolean noCuts;
    private double dt;
    private final PartInertia[] motion = new PartInertia[PARTS.length];
    private final boolean[] held = new boolean[PARTS.length];

    InertiaFrame(PartInertia.Trace trace) {
        for (int i = 0; i < PARTS.length; i++) motion[i] = new PartInertia(i, HALF_LIFE[i], trace);
    }

    static String name(int index) {
        return PARTS[index];
    }

    boolean begin(float nextFrame, long now) {
        advance = nextFrame != frame;
        if (!advance) return false;
        dt = seen ? Math.min(MAX_FRAME, (now - at) / 1e9) : 0;
        frame = nextFrame;
        at = now;
        seen = true;
        return true;
    }

    void sample(boolean crouched, strm.emfcompat.core.SavedPoses poses) {
        sample(crouched, poses == null ? null : poses.parts(),
                poses != null && poses.rightArm() != null, poses != null && poses.leftArm() != null);
    }

    /** Crouch changes move the head and torso together. Smoothing them separately breaks the neck alignment. */
    void sample(boolean crouched, Map<String, ?> posed, boolean rightArm, boolean leftArm) {
        if (crouched != crouching) crouchedAt = at;
        crouching = crouched;
        noCuts = (at - crouchedAt) / 1e9 < CROUCH_SECONDS;
        for (int i = 0; i < PARTS.length; i++) {
            held[i] = posed != null && posed.containsKey(PARTS[i])
                    || i == RIGHT_ARM && rightArm || i == LEFT_ARM && leftArm;
        }
    }

    <P> void apply(UUID uuid, Function<String, P> parts, Model<P> model) {
        for (int i = 0; i < PARTS.length; i++) {
            P part = parts.apply(PARTS[i]);
            if (part == null) continue;
            if (advance) update(i, model.channels(part), uuid);
            if (held[i]) continue;
            model.rotate(part, motion[i]);
            if (i != HEAD) model.translate(part, motion[i]);
        }
        P head = parts.apply(PARTS[HEAD]);
        if (head != null && parts.apply(PARTS[TORSO]) != null) model.translate(head, motion[TORSO]);
    }

    private void update(int i, float[] channels, UUID uuid) {
        if (held[i]) motion[i].hold(channels);
        else motion[i].advance(channels, dt, uuid, noCuts, i == HEAD);
    }
}
