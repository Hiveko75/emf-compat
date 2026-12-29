package strm.emfcompat.parcool.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/** Timing and ordering shared by the limb and torso passes in ParCool 4. */
public final class PackBlend {
    private static final long EASE_IN_NANOS = 200_000_000L;

    private PackBlend() {}

    @FunctionalInterface
    public interface Morph<T> {
        T blend(T from, T to, float weight);
    }

    public record Layers<T>(T limbs, T body) {}

    /**
     * ParCool reads the live animator list during each nested call. Put back the same entries
     * in their original order, including duplicates, even if a nested transformation fails.
     */
    public static <T> Layers<T> recompute(List<Object> animators, List<Object> lean, List<Object> turn,
                                         Supplier<T> transform, ToDoubleFunction<Object> factor, Morph<T> morph) {
        List<Object> all = new ArrayList<>(animators);
        try {
            animators.removeIf(entry -> lean.contains(entry) || turn.contains(entry));
            T limbs = animators.isEmpty() ? null : transform.get();
            if (turn.isEmpty()) return new Layers<>(limbs, limbs);

            animators.clear();
            animators.addAll(all);
            animators.removeIf(lean::contains);
            T body = animators.isEmpty() ? null : transform.get();
            float turnFactor = 0f;
            for (Object entry : all) {
                if (turn.contains(entry)) turnFactor = Math.max(turnFactor, (float) factor.applyAsDouble(entry));
            }
            List<Object> older = earlier(all, lean, turn);
            if (body != null && !older.isEmpty()) {
                animators.removeIf(older::contains);
                T newer = animators.isEmpty() ? null : transform.get();
                // Fade the previous roll faster so it cannot swing the torso around fixed hands.
                body = morph.blend(body, newer, Math.min(1f, turnFactor * 3f));
            }
            return new Layers<>(limbs, body);
        } finally {
            animators.clear();
            animators.addAll(all);
        }
    }

    /** Only removed animations newer than the last retained one can obscure it. */
    public static float keptUnder(List<Object> all, List<Object> removed, ToDoubleFunction<Object> factor) {
        int newest = -1;
        for (int i = 0; i < all.size(); i++) {
            if (!removed.contains(all.get(i))) newest = i;
        }
        if (newest < 0) return 1f;
        float kept = 1f;
        for (int i = newest + 1; i < all.size(); i++) {
            float amount = (float) factor.applyAsDouble(all.get(i));
            kept *= 1f - Math.max(0f, Math.min(1f, amount * 3f));
        }
        return kept;
    }

    public static long started(long since, boolean visible, long now) {
        if (!visible) return -1;
        return since < 0 ? now : since;
    }

    public static float ease(long since, long now) {
        float t = Math.min(1f, (now - since) / (float) EASE_IN_NANOS);
        return t * t * (3f - 2f * t);
    }

    /** Keep only the earlier animations that still contribute to the torso. */
    public static <T> List<T> earlier(List<T> all, List<T> lean, List<T> turn) {
        List<T> older = new ArrayList<>();
        for (T entry : all) {
            if (turn.contains(entry)) break;
            if (!lean.contains(entry)) older.add(entry);
        }
        return older;
    }
}
