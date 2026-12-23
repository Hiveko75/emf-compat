package strm.essentialemfcompat;

import dbrighthd.elytratrails.rendering.Emitter;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Move an elytra pair and the matching snap entries as one operation. */
public final class WingEmitters {
    private WingEmitters() {}

    static void prepare() { /* Resolve the optional Contrails helper during the grounded probe. */ }

    /** Null leaves both the sample and the snap map alone. */
    public static List<Emitter> replace(List<Emitter> original, Vec3 left, Vec3 right,
            Map<Integer, List<Emitter>> snap, int id) {
        if (original.size() != 2 || !pair(left, right)) return null;
        Emitter a = original.get(0);
        Emitter b = original.get(1);
        // Contrails resolves the side from the final bone, even when both tips share a root in FA+ Player.
        if (!visibleElytra(a) || !visibleElytra(b) || a.isLeftWing() == b.isLeftWing()) return null;
        List<Emitter> tips = new ArrayList<>(2);
        tips.add(move(a, left, right));
        tips.add(move(b, left, right));
        if (snap != null) {
            List<Emitter> kept = snap.get(id);
            if (kept == null || kept.size() < 2) return null;
            int prefix = kept.size() - 2;
            if (kept.get(prefix) != a || kept.get(prefix + 1) != b) return null;
            List<Emitter> now = new ArrayList<>(prefix + tips.size());
            for (int i = 0; i < prefix; i++) now.add(kept.get(i));
            now.addAll(tips);
            snap.put(id, now);
        }
        return tips;
    }

    private static boolean visibleElytra(Emitter e) {
        // EMF appends the variant number to the model name and supplies full bone paths.
        return e.visible() && e.modelName() != null && e.modelName().startsWith("elytra");
    }

    private static Emitter move(Emitter e, Vec3 left, Vec3 right) {
        return new Emitter(e.isLeftWing() ? left : right, e.isLeftWing(), e.modelName(), e.boneName(), e.visible());
    }

    private static boolean pair(Vec3 a, Vec3 b) {
        return finite(a) && finite(b) && (a.x != b.x || a.y != b.y || a.z != b.z);
    }

    private static boolean finite(Vec3 p) {
        return p != null && Double.isFinite(p.x) && Double.isFinite(p.y) && Double.isFinite(p.z);
    }
}
