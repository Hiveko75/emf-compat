package strm.touchnmotion.seat;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import org.joml.Matrix3f;

/** Continuous upper-body reach correction for two fixed-length FA arms on two contacts: a craft's wheel and its controls, a train's levers. */
public final class CockpitContact {
    static Quaternionf fit(Vector3f right, Vector3f left, Vector3f rt, Vector3f lt) {
        return fit(new Quaternionf(), right, left, rt, lt);
    }
    static Quaternionf fit(Quaternionf previous, Vector3f right, Vector3f left, Vector3f rt, Vector3f lt) {
        return fit(previous, right, left, rt, lt, false);
    }
    public static Quaternionf fit(Quaternionf previous, Vector3f right, Vector3f left, Vector3f rt, Vector3f lt, boolean sideControl) {
        Vector3f prior = new Quaternionf(previous).getEulerAnglesZYX(new Vector3f());
        Fit fit = new Fit(right, left, rt, lt, prior, sideControl ? .15f : .6f, sideControl ? .4f : 4f);
        return fit.solve(sideControl);
    }

    private record Fit(Vector3f right, Vector3f left, Vector3f rt, Vector3f lt,
                       Vector3f prior, float rest, float continuity) {
        private static final float LIMIT = (float) Math.toRadians(30);

        Quaternionf solve(boolean sideControl) {
            Vector3f a = new Vector3f(prior);
            // Two distances leave a free rotation. Damping toward the previous pose and
            // rest prevents the torso jumping between equivalent bends on each regrip.
            for (int pass = 0; pass < 18; pass++) {
                float[] error = errors(a);
                Vector3f step = correction(a, error);
                if (!step.isFinite() || step.lengthSquared() < 1e-10f) break;
                if (step.length() > .12f) step.normalize(.12f);
                if (!improve(a, step, cost(a, error))) break;
            }
            // Only a low side keyboard needs a second search. Wheel steering stays local.
            if (sideControl && gap(rotation(a), right, left, rt, lt) > 2f) {
                recoverSidePose(a);
            }
            return rotation(a);
        }

        private Vector3f correction(Vector3f a, float[] error) {
            final float epsilon = .001f;
            Vector3f[] gradients = {new Vector3f(), new Vector3f()};
            for (int axis = 0; axis < 3; axis++) {
                Vector3f shifted = new Vector3f(a).setComponent(axis, a.get(axis) + epsilon);
                float[] changed = errors(shifted);
                for (int hand = 0; hand < 2; hand++) gradients[hand].setComponent(axis, (changed[hand] - error[hand]) / epsilon);
            }
            Matrix3f h = new Matrix3f().zero();
            Vector3f rhs = new Vector3f(a).mul(-rest).sub(new Vector3f(a).sub(prior).mul(continuity));
            for (int axis = 0; axis < 3; axis++) h.set(axis, axis, rest + continuity);
            for (int hand = 0; hand < 2; hand++) {
                rhs.sub(new Vector3f(gradients[hand]).mul(error[hand]));
                for (int col = 0; col < 3; col++) for (int row = 0; row < 3; row++)
                    h.set(col, row, h.get(col, row) + gradients[hand].get(col) * gradients[hand].get(row));
            }
            return h.invert().transform(rhs);
        }

        private boolean improve(Vector3f a, Vector3f step, float before) {
            for (float scale = 1; scale >= .0625f; scale *= .5f) {
                Vector3f candidate = new Vector3f(a).add(new Vector3f(step).mul(scale));
                if (candidate.length() > LIMIT) candidate.normalize(LIMIT);
                if (cost(candidate, errors(candidate)) < before) {
                    a.set(candidate);
                    return true;
                }
            }
            return false;
        }

        private void recoverSidePose(Vector3f a) {
            Vector3f best = new Vector3f(a);
            float bestCost = cost(a, errors(a));
            for (int axis = 0; axis < 3; axis++) {
                for (int sign : new int[]{-1, 1}) {
                    Vector3f trial = new Vector3f().setComponent(axis, sign * (float) Math.toRadians(18));
                    float value = refine(trial);
                    if (value < bestCost) {
                        bestCost = value;
                        best.set(trial);
                    }
                }
            }
            a.set(best);
        }

        private float refine(Vector3f a) {
            float best = cost(a, errors(a));
            for (float degree : new float[]{12, 6, 3, 1.5f, .75f}) {
                for (int pass = 0; pass < 3; pass++) {
                    for (int axis = 0; axis < 3; axis++) {
                        best = improveAxis(a, axis, degree, best);
                    }
                }
            }
            return best;
        }

        private float improveAxis(Vector3f a, int axis, float degree, float best) {
            Vector3f chosen = new Vector3f(a);
            for (int sign : new int[]{-1, 1}) {
                Vector3f trial = new Vector3f(a).setComponent(axis, a.get(axis) + sign * (float) Math.toRadians(degree));
                if (trial.length() > LIMIT) trial.normalize(LIMIT);
                float value = cost(trial, errors(trial));
                if (value < best) {
                    best = value;
                    chosen.set(trial);
                }
            }
            a.set(chosen);
            return best;
        }

        private static Quaternionf rotation(Vector3f a) {
            return new Quaternionf().rotationZYX(a.z, a.y, a.x);
        }

        private float[] errors(Vector3f a) {
            Quaternionf q = rotation(a);
            return new float[]{q.transform(new Vector3f(right)).distance(rt) - 11,
                    q.transform(new Vector3f(left)).distance(lt) - 11};
        }

        private float cost(Vector3f a, float[] e) {
            return e[0] * e[0] + e[1] * e[1] + rest * a.lengthSquared() + continuity * a.distanceSquared(prior);
        }
    }

    public static float gap(Quaternionf q, Vector3f right, Vector3f left, Vector3f rt, Vector3f lt) {
        return Math.max(Math.abs(q.transform(new Vector3f(right)).distance(rt) - 11),
                Math.abs(q.transform(new Vector3f(left)).distance(lt) - 11));
    }
    public static Quaternionf follow(Quaternionf current, Quaternionf wanted, float blend,
            Vector3f right, Vector3f left, Vector3f rt, Vector3f lt) {
        return new Quaternionf(current).slerp(wanted, blend);
    }
}
