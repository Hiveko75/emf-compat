package strm.touchnmotion.plantreach;

import java.util.function.UnaryOperator;

/** Debounce brief brushes and keep the last arm aim through short gaps in a row of plants. */
final class PlantGesture<T> {
    private static final double DWELL_SECONDS = 0.12;
    private static final double LINGER_SECONDS = 0.1;
    private T last;
    private double lasted;
    private double gone;
    private boolean out;

    T advance(T contact, double dt, UnaryOperator<T> withoutSupport) {
        if (contact != null) {
            lasted += dt;
            gone = 0;
            last = contact;
        } else {
            gone += dt;
            if (!out) lasted = 0;
        }
        if (!out && lasted >= DWELL_SECONDS) out = true;
        if (out && gone > LINGER_SECONDS) {
            out = false;
            lasted = 0;
            last = null;
        }
        if (!out) return null;
        return contact == null ? withoutSupport.apply(last) : contact;
    }

    static String sides(Object right, Object left) {
        return (right != null ? "R" : "-") + (left != null ? "L" : "-");
    }
}
