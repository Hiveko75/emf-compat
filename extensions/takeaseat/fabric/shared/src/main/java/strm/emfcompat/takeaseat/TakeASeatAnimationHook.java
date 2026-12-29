package strm.emfcompat.takeaseat;

import com.takeaseat.client.TakeASeatClient;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import strm.emfcompat.core.PoseManager;
import strm.emfcompat.core.PoseSnapshot;
import strm.emfcompat.core.SavedPoses;
import traben.entity_model_features.EMFAnimationApi;
import traben.entity_model_features.models.animation.state.EMFEntityRenderState;
import traben.entity_model_features.models.parts.EMFModelPartRoot;
import traben.entity_model_features.models.parts.EMFModelPartVanilla;

import java.util.HashMap;
import java.util.Map;

/**
 * Holds the sitting pose against the resource pack while Take a Seat has the player seated.
 *
 * <p>The model is snapshotted before EMF animates and put back afterwards, so the pack's
 * animation is effectively skipped for the body — except for the head, which is deliberately
 * left to EMF so the player can still look around while seated. The same snapshots are published
 * to the core so the armour gets the sitting pose too.</p>
 *
 * <p>This used to be a pair of injections at the head and tail of
 * {@code EMFModelPartRoot#animate}; EMF 3.3 exposes the same two moments as hooks.</p>
 */
public final class TakeASeatAnimationHook extends EMFAnimationApi.EMFAnimationHook {

    private static final Logger LOGGER = LoggerFactory.getLogger("emf_compat");

    private static final String POSE_SOURCE = "takeaseat";

    private static final SeatCapture<EMFModelPartVanilla, PoseSnapshot> SNAPSHOTS = new SeatCapture<>();

    private TakeASeatAnimationHook() {
    }

    public static void register() {
        try {
            EMFAnimationApi.registerAnimationHook(new TakeASeatAnimationHook());
        } catch (Throwable t) {
            LOGGER.warn("[EMF Compat: Take a Seat] could not register the EMF animation hook", t);
        }
    }

    @Override
    public boolean onAnimationStart(AnimationContext context, boolean isCancelledByHook) {
        try {
            // Never cancels the animation: the head is supposed to keep playing it.
            SNAPSHOTS.discard();

            if (!FabricLoader.getInstance().isModLoaded("takeaseat")) return true;

            AbstractClientPlayer player = playerIn(context.activeState());
            if (player == null) return true;
            if (!TakeASeatEMFCompatClient.isEnabled()) {
                PoseManager.clearPoses(player.getUUID(), POSE_SOURCE);
                return true;
            }

            IAnimation layer;
            try {
                layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, TakeASeatClient.SIT_LAYER);
            } catch (Exception e) {
                return true;
            }
            if (layer == null || !layer.isActive()) {
                PoseManager.clearPoses(player.getUUID(), POSE_SOURCE);
                return true;
            }

            EMFModelPartRoot root = context.animatingModelRoot();
            if (!root.modelName.toString().startsWith("player")) return true;

            capture(root, player);
            return true;
        } catch (Throwable t) {
            // A throw out of an EMF hook makes EMF drop the model's animations until resources reload.
            SNAPSHOTS.discard();
            emfcompat$failed(t);
            return true;
        }
    }

    private static AbstractClientPlayer playerIn(EMFEntityRenderState state) {
        if (state == null || state.isFirstPersonHand()) return null;
        if (!(state.emfEntity() instanceof Entity entity)) return null;
        return entity instanceof AbstractClientPlayer player ? player : null;
    }

    private static void capture(EMFModelPartRoot root, AbstractClientPlayer player) {
        Map<String, PoseSnapshot> savedParts = new HashMap<>();
        SNAPSHOTS.capture(root.getAllVanillaPartsByNameEMF(), PoseSnapshot::new, savedParts);
        if (!savedParts.isEmpty()) {
            PoseManager.savePoses(
                    player.getUUID(),
                    POSE_SOURCE,
                    new SavedPoses(null, null, savedParts),
                    false
            );
        }
    }

    @Override
    public void onAnimationEnd(AnimationContext context, boolean wasCancelledByHook) {
        try {
            if (!TakeASeatEMFCompatClient.isEnabled()) {
                SNAPSHOTS.discard();
                return;
            }
            SNAPSHOTS.restore((part, snap) -> snap.apply(part));
        } catch (Throwable t) {
            SNAPSHOTS.discard();
            emfcompat$failed(t);
        }
    }

    private static final java.util.concurrent.atomic.AtomicBoolean FAILURE_LOGGED =
            new java.util.concurrent.atomic.AtomicBoolean();

    private static void emfcompat$failed(Throwable t) {
        if (!FAILURE_LOGGED.compareAndSet(false, true)) return;
        org.slf4j.LoggerFactory.getLogger("emf_compat").warn("[EMF Compat] {} failed; skipped so EMF keeps animating the model",
                TakeASeatAnimationHook.class.getSimpleName(), t);
    }
}
