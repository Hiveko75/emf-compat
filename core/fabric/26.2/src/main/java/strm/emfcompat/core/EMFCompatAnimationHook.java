package strm.emfcompat.core;

import net.minecraft.client.model.HumanoidModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import traben.entity_model_features.EMFAnimationApi;
import traben.entity_model_features.models.animation.state.EMFBipedPose;
import traben.entity_model_features.models.animation.state.EMFEntityRenderState;
import traben.entity_model_features.models.animation.state.EMFState;
import traben.entity_model_features.models.parts.EMFModelPartRoot;
import traben.entity_model_features.models.parts.EMFModelPartVanilla;

import java.util.Map;
import java.util.UUID;

/**
 * Restores captured poses onto the EMF model, through EMF's own animation hooks.
 *
 * <p>This replaces the mixins the core used to put on {@code EMFModelPartRoot} and
 * {@code EMFBipedPose}. EMF calls {@code onAnimationEnd} once per entity render, right after the
 * resource-pack animation has been applied and before anything is drawn — the exact point the
 * mixins were reaching for, but as a contract rather than an injection into internals.</p>
 *
 * <p>{@code onAnimationEnd} puts the captured poses back. {@code onAnimationStart} is used only to
 * repair the crouch pose the pack reads; it never cancels the animation, which would defeat the
 * point — the parts an addon does not claim are supposed to keep playing the pack's animation.</p>
 */
public final class EMFCompatAnimationHook extends EMFAnimationApi.EMFAnimationHook {

    private static final Logger LOGGER = LoggerFactory.getLogger("emf_compat");

    private EMFCompatAnimationHook() {
    }

    /** Called once from each loader's client init. */
    public static void register() {
        try {
            EMFAnimationApi.registerAnimationHook(new EMFCompatAnimationHook());
        } catch (Throwable t) {
            // Nothing restores poses without the hook, but the game itself is still fine.
            LOGGER.warn("[EMF Compat] could not register the EMF animation hook", t);
        }
    }

    // What vanilla puts on the model while crouching (HumanoidModel#setupAnim): the rotation is
    // absolute, the two heights are added to the part's initial pose. Packs read these back to
    // detect the crouch, so the exact values matter.
    private static final float CROUCH_BODY_X_ROT = 0.5f;
    private static final float CROUCH_BODY_Y = 3.2f;
    private static final float CROUCH_HEAD_Y = 4.2f;

    /**
     * Puts vanilla's crouch pose back on the body and head before the pack's animation is worked
     * out. Never cancels: the return value is only ever {@code true}.
     *
     * <p>Packs cannot ask "is this player crouching" and trust the answer — the entity flag is set
     * in states where the model is not in the crouch pose at all — so they read the model instead.
     * Fresh Animations' player pack tests it exactly:</p>
     *
     * <pre>var.sneak2 = if( !is_gliding &amp;&amp; body.rx==0.5 &amp;&amp; body.ty==3.2 &amp;&amp; head.ty==4.2, 1, 0)</pre>
     *
     * <p>Those are vanilla's own numbers. Any mod that poses the body while the player crouches —
     * Better Combat mid-attack, a Hackers 'n Slashers stance, a TACZ aim — overwrites them, the
     * test fails, and every term built on it switches off at once: the pack drops {@code sneak2}
     * out of the body, both legs and both arms, and the whole model shifts about two pixels. It
     * reads as the character sinking into the ground for the length of the animation.</p>
     *
     * <p>So the fix is on the way in, not the way out. These three values are consumed by the
     * pack's own detection and then overwritten by its own output, so writing them changes what the
     * pack concludes, not what it draws.</p>
     */
    @Override
    public boolean onAnimationStart(AnimationContext context, boolean isCancelledByHook) {
        try {
            emfcompat$repairCrouchPose(context.activeState(), context.animatingModelRoot());
        } catch (Throwable t) {
            // EMF answers a throw out of animation with disabling every animation on the model for
            // the rest of the session. Nothing here is worth that.
        }
        return true;
    }

    private static void emfcompat$repairCrouchPose(EMFEntityRenderState state, EMFModelPartRoot root) {
        if (state == null || !state.isSneaking() || state.isFirstPersonHand()) return;
        // The player's own model only: a copy of its pose (a pack's armour model) already has the pack's
        // crouch in it, and vanilla's numbers written over that stay there and move the armour.
        if (!root.isMainModel) return;
        // Shares its switch with CrouchNormalizer, which fixes the other half of the same crouch.
        if (!CrouchNormalizer.isEnabled()) return;

        Map<String, EMFModelPartVanilla> byName = root.getAllVanillaPartsByNameEMF();
        EMFModelPartVanilla body = byName.get("body");
        EMFModelPartVanilla head = byName.get("head");
        // Both parts, or this is not a model the crouch pose means anything on.
        if (body == null || head == null) return;

        body.xRot = CROUCH_BODY_X_ROT;
        body.y = body.getInitialPose().y() + CROUCH_BODY_Y;
        head.y = head.getInitialPose().y() + CROUCH_HEAD_Y;
    }

    @Override
    public void onAnimationEnd(AnimationContext context, boolean wasCancelledByHook) {
        try {
            emfcompat$restore(context.activeState(), context.animatingModelRoot());
        } catch (Throwable t) {
            PoseRestoration.reportFailure(LOGGER, "restore a pose", t);
        }
    }

    /**
     * Re-applies the captured pose to the armour model. EMF copies the animated biped pose onto
     * humanoid models that the render pipeline detaches (armour, and the repeated player-model
     * calls made by cosmetics mods), so without this the body moves and the armour does not.
     */
    @Override
    public void onBipedPoseCopyEnd(EMFBipedPose pose, HumanoidModel<?> model, boolean wasCancelledByHook) {
        try {
            emfcompat$copyPose(model);
        } catch (Throwable t) {
            PoseRestoration.reportFailure(LOGGER, "put the pose on the armour", t);
        }
    }

    private static void emfcompat$copyPose(HumanoidModel<?> model) {
        // The biped hook carries no state of its own; this copy always belongs to the entity
        // being rendered right now.
        EMFEntityRenderState state = EMFState.state();
        if (state == null) return;

        UUID uuid = state.uuid();
        if (uuid == null) return;
        if (EMFCompatCore.isLocalPlayerInFirstPerson(uuid)) return;

        SavedPoses savedPoses = PoseManager.getSavedPoses(uuid);
        boolean fading = PoseInterpolator.isActive(uuid);
        if (savedPoses == null && !fading) return;

        PoseRestoration.copyArmour(uuid, model, savedPoses, fading);
    }

    private static void emfcompat$restore(EMFEntityRenderState state, EMFModelPartRoot root) {
        PoseManager.cleanupIfNeeded();

        if (state == null) return;
        UUID uuid = state.uuid();
        if (uuid == null) return;
        if (EMFCompatCore.isLocalPlayerInFirstPerson(uuid)) return;

        SavedPoses savedPoses = PoseManager.getSavedPoses(uuid);
        // A player with no pose left may still have one fading back out, and that fade needs this
        // frame — it is the one where the parts would otherwise snap into the pack's animation.
        if (savedPoses == null && !PoseInterpolator.isActive(uuid)) return;
        boolean smooth = PoseInterpolator.claim(uuid);
        if (smooth) PoseInterpolator.beginFrame(EMFState.getFrameCounter());

        // Packs can animate the root itself, which moves every part — arms included — while each
        // part's own coordinates stay put. Publish it so hand-attached objects can follow.
        PoseManager.setRootPose(uuid, new PoseSnapshot(root));

        PoseRestoration.restore(uuid, root.getAllVanillaPartsByNameEMF(), savedPoses, smooth);
    }
}
