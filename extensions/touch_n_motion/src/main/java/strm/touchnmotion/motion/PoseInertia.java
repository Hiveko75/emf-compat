package strm.touchnmotion.motion;

import strm.touchnmotion.DebugLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import strm.touchnmotion.interaction.EntityStates;
import strm.emfcompat.core.ConfigRegistry;
import strm.emfcompat.core.EMFCompatConfig;
import strm.emfcompat.core.EMFCompatCore;

import java.util.UUID;
import java.util.function.Function;

/**
 * Inertia for the pack's own animation: when it cuts from one pose to another - a run into a
 * stand, one clip into the next - the limbs carry on from where they were and settle into the new
 * pose, instead of jumping.
 *
 * <p>Dead blending (after Daniel Holden): each part's pose is watched frame to frame. A change far
 * faster than any animation moves is a cut; the gap it opens is kept as an offset on top of the
 * new pose, with the speed the part had, and a critically damped spring takes the offset to
 * nothing. Out of a cut nothing is added, so the pack plays as it is. Works on whatever the pack
 * drew, before every other layer: the feet, the torso and the hands then correct the settled pose.</p>
 *
 * <p>Advances once per frame (EMF runs the hook for every draw of the player); every other draw
 * that frame, the armour's included, gets the same offsets.</p>
 */
public final class PoseInertia {

    public static final String KEY_ENABLED = "motion.inertia";
    private static final Logger LOGGER = LoggerFactory.getLogger("EMFCompatMotion");

    private static final EntityStates<InertiaFrame> STATES = new EntityStates<>(() -> new InertiaFrame(PoseInertia::traceCut));
    private static final InertiaFrame.Model<ModelPart> MODEL = new InertiaFrame.Model<>() {
        @Override
        public float[] channels(ModelPart part) {
            return new float[]{part.xRot, part.yRot, part.zRot, part.x, part.y, part.z};
        }

        @Override
        public void rotate(ModelPart part, PartInertia motion) {
            part.xRot += motion.offset(0);
            part.yRot += motion.offset(1);
            part.zRot += motion.offset(2);
        }

        @Override
        public void translate(ModelPart part, PartInertia motion) {
            part.x += motion.offset(3);
            part.y += motion.offset(4);
            part.z += motion.offset(5);
        }
    };

    private PoseInertia() {
    }

    public static void register(ConfigRegistry.Group config) {
        config.addBoolean(KEY_ENABLED, "Pose inertia", true,
                "On", "When the pack cuts from one pose to another, the limbs carry on and settle into it instead of jumping.",
                "Off", "Leave the pack's animation as it is.");
    }

    /** Called first after the pack has animated, on the model and on the armour. */
    public static void apply(UUID uuid, Function<String, ModelPart> parts, float frame) {
        if (!EMFCompatConfig.getBoolean(KEY_ENABLED, true) || !EMFCompatCore.isCompatEnabled()
                || EMFCompatCore.isLocalPlayerInFirstPerson(uuid)) return;
        long now = System.nanoTime();
        InertiaFrame state = STATES.seen(uuid, now).value;
        if (state.begin(frame, now)) {
            var level = Minecraft.getInstance().level;
            Player player = level == null ? null : level.getPlayerByUUID(uuid);
            state.sample(player != null && player.isCrouching(), strm.emfcompat.core.PoseManager.getSavedPoses(uuid));
        }
        state.apply(uuid, parts, MODEL);
    }

    private static void traceCut(UUID uuid, int part, int channel, float change) {
        if (DebugLog.trace()) {
            LOGGER.info("[Inertia] {} {}[{}] cut {}", uuid, InertiaFrame.name(part), channel, String.format("%.2f", change));
        }
    }
}
