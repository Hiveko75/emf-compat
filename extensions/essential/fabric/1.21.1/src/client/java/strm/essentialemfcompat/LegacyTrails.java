package strm.essentialemfcompat;

import dbrighthd.elytratrails.rendering.Emitter;
import dbrighthd.elytratrails.util.FrameCounterUtil;
import dbrighthd.elytratrails.util.ShaderChecksUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Match Contrails' first non-shadow draw per player and frame. No player is retained by its sample. */
public final class LegacyTrails {
    private static final Map<Player, Tips> SAMPLES = new WeakHashMap<>();

    private LegacyTrails() {}

    static boolean needsSample(Player player) {
        Tips tips = SAMPLES.get(player);
        return (tips == null || tips.frame != FrameCounterUtil.frameId) && !ShaderChecksUtil.isShadowPass();
    }

    static void remember(Player player, WingMeasurement sample) {
        SAMPLES.computeIfAbsent(player, ignored -> new Tips()).set(FrameCounterUtil.frameId, sample);
    }

    public static List<Emitter> replace(Player player, List<Emitter> found, Map<Integer, List<Emitter>> snap) {
        Tips tips = SAMPLES.get(player);
        if (tips == null || found == null || found.isEmpty()) return found;
        return tips.replace(FrameCounterUtil.frameId, player.getId(), found, snap);
    }

    static final class Tips {
        private int frame;
        private Vec3 left;
        private Vec3 right;
        private Vec3 lowerLeft;
        private Vec3 lowerRight;

        void set(int current, WingMeasurement sample) {
            frame = current;
            left = sample.left();
            right = sample.right();
            lowerLeft = sample.lowerLeft();
            lowerRight = sample.lowerRight();
        }

        List<Emitter> replace(int current, int id, List<Emitter> found, Map<Integer, List<Emitter>> snap) {
            if (frame != current) return found;
            return WingEmitters.replaceOrKeep(found, left, right, lowerLeft, lowerRight, snap, id);
        }
    }
}
