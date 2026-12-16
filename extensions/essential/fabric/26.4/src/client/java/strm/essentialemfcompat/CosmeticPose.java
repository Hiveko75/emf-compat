package strm.essentialemfcompat;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import traben.entity_model_features.EMFAnimationApi;

import java.util.List;

/**
 * Keeps the EMF pose on the player model while Essential lays out its cosmetics.
 *
 * <p>In 26.3 and 26.4 the player body is posed in {@code LivingEntityRenderer.submit}: vanilla
 * {@code setupAnim} runs first and EMF animates the model right after it. Essential's cosmetics
 * layer then calls {@code setupAnim} once more before it reads the pose of the head, body, arms,
 * legs and the model root, which puts every part back to the vanilla pose. Cosmetics are
 * therefore placed on a body that is not the one drawn on screen.</p>
 *
 * <p>The fix is narrow: around that one extra {@code setupAnim} call, every part of the model is
 * saved and put back afterwards, so Essential reads exactly the pose the body is drawn with. This
 * only happens while the same render state is being submitted by the living entity renderer and
 * the model is animated by EMF; first-person arms, Essential's menus and models without EMF
 * animations are left as they are.</p>
 */
public final class CosmeticPose {

    private CosmeticPose() {
    }

    /** The render state {@code LivingEntityRenderer.submit} is working on, or null outside it. */
    private static LivingEntityRenderState submitting;

    public static LivingEntityRenderState enterSubmit(LivingEntityRenderState state) {
        LivingEntityRenderState previous = submitting;
        submitting = state;
        return previous;
    }

    public static void leaveSubmit(LivingEntityRenderState previous) {
        submitting = previous;
    }

    public static boolean shouldKeep(PlayerModel model, AvatarRenderState state) {
        return state != null
                && state == submitting
                && EssentialEMFCompatClient.cosmeticsFollowEmf()
                && EMFAnimationApi.isModelAnimatedByEMF(model);
    }

    /** Runs {@code setupAnim} and then restores every part to the pose it had before. */
    public static void runKeepingPose(PlayerModel model, Runnable setupAnim) {
        List<ModelPart> parts = model.root().getAllParts();
        int count = parts.size();
        float[] values = new float[count * 9];
        boolean[] flags = new boolean[count * 2];
        for (int i = 0; i < count; i++) {
            ModelPart part = parts.get(i);
            int v = i * 9;
            values[v] = part.x;
            values[v + 1] = part.y;
            values[v + 2] = part.z;
            values[v + 3] = part.xRot;
            values[v + 4] = part.yRot;
            values[v + 5] = part.zRot;
            values[v + 6] = part.xScale;
            values[v + 7] = part.yScale;
            values[v + 8] = part.zScale;
            flags[i * 2] = part.visible;
            flags[i * 2 + 1] = part.skipDraw;
        }

        setupAnim.run();

        // setupAnim does not add or remove parts, but a different list would mean the
        // snapshot no longer lines up, so the model is left as setupAnim made it.
        List<ModelPart> after = model.root().getAllParts();
        if (after.size() != count) {
            return;
        }
        for (int i = 0; i < count; i++) {
            ModelPart part = after.get(i);
            int v = i * 9;
            part.x = values[v];
            part.y = values[v + 1];
            part.z = values[v + 2];
            part.xRot = values[v + 3];
            part.yRot = values[v + 4];
            part.zRot = values[v + 5];
            part.xScale = values[v + 6];
            part.yScale = values[v + 7];
            part.zScale = values[v + 8];
            part.visible = flags[i * 2];
            part.skipDraw = flags[i * 2 + 1];
        }
    }
}
