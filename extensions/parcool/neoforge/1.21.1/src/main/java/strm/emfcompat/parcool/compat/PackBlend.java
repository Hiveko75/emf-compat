package strm.emfcompat.parcool.compat;

import java.util.ArrayList;
import java.util.List;

/** Timing and ordering shared by the limb and torso passes in ParCool 4. */
public final class PackBlend {
    private static final long EASE_IN_NANOS = 200_000_000L;

    private PackBlend() {}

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
