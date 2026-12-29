package strm.touchnmotion.pose;

import org.joml.Vector3f;
import strm.touchnmotion.interaction.Ease;

/** Select the leading hand and the contacts that should pull a grounded torso into reach. */
final class ReachTarget {
    private final Vector3f point = new Vector3f();
    private boolean right = true;
    private Vector3f other;

    boolean right() {
        return right;
    }

    Vector3f point() {
        return point;
    }

    Vector3f other() {
        return other;
    }

    float select(BodyPose pose, boolean fits, float shown) {
        other = fits && pose.fitAt != null ? pose.fitOther : null;
        if (!fits || pose.onBody) return 0;
        if (pose.fitAt != null) {
            right = pose.fitRight;
            point.set(pose.fitAt);
            return shown * Ease.unit(pose.fitWeight);
        }

        float r = pose.rightAt == null ? 0 : Math.min(1, pose.rightReach);
        float l = pose.leftAt == null ? 0 : Math.min(1, pose.leftReach);
        // Keep the current lead until the opposite hand is clearly further out.
        if (right ? l > r + .15f : r > l + .15f) right = !right;
        Vector3f lead = right ? pose.rightAt : pose.leftAt;
        if (lead == null) return 0;
        point.set(lead);
        if (Math.min(r, l) > .6f) other = right ? pose.leftAt : pose.rightAt;
        return shown * Ease.smooth((Math.max(r, l) - .5f) / .5f);
    }

    static boolean usesStance(BodyPose pose, boolean playing, boolean stanceOn) {
        return stanceOn && playing && pose.apart && pose.rightFoot != null && pose.leftFoot != null;
    }

    static float stanceWeight(boolean apart, boolean playing, boolean enabled, boolean resting, float shown) {
        if (!apart && playing && enabled && !resting) return 1f;
        return shown;
    }
}
