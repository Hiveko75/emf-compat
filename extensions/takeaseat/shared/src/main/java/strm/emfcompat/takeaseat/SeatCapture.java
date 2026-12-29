package strm.emfcompat.takeaseat;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** One body pose per render thread. EMF keeps animating the head and hat. */
final class SeatCapture<P, S> {
    private final ThreadLocal<Map<P, S>> pending = new ThreadLocal<>();

    void discard() {
        pending.remove();
    }

    /** Publish only after every part was captured. Fabric also needs the same poses by name for armour. */
    void capture(Map<String, ? extends P> parts, Function<P, S> snapshot, Map<String, S> armour) {
        Map<P, S> body = new HashMap<>();
        for (var entry : parts.entrySet()) {
            String name = entry.getKey();
            if ("head".equals(name) || "hat".equals(name)) continue;
            P part = entry.getValue();
            S pose = snapshot.apply(part);
            body.put(part, pose);
            if (armour != null) armour.put(name, pose);
        }
        if (!body.isEmpty()) pending.set(body);
    }

    void restore(BiConsumer<P, S> apply) {
        Map<P, S> body = pending.get();
        pending.remove();
        if (body != null) body.forEach(apply);
    }
}
