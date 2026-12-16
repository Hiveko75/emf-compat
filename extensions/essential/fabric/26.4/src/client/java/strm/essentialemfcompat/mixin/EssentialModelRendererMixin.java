package strm.essentialemfcompat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import strm.essentialemfcompat.CosmeticPose;
import strm.essentialemfcompat.EssentialEMFCompatClient;

/**
 * Essential's cosmetics layer poses the player model again before it reads the part positions.
 * This keeps the EMF pose through that call, either by putting it back afterwards or, if the
 * player chose so, by leaving the call out. Essential is closed source and changes between
 * releases, so the injection is optional: if the call is not found, Essential keeps its own
 * behaviour and nothing else is affected.
 */
@Pseudo
@Mixin(targets = "gg.essential.cosmetics.EssentialModelRenderer")
public abstract class EssentialModelRendererMixin {

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/player/PlayerModel;setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V"
            ),
            require = 0
    )
    private void essentialemfcompat$keepEmfPose(PlayerModel model, AvatarRenderState state, Operation<Void> original) {
        if (CosmeticPose.shouldKeep(model, state)) {
            if (EssentialEMFCompatClient.skipSetup()) {
                // The model already holds this player's EMF pose; leave Essential's extra setup out.
                return;
            }
            CosmeticPose.runKeepingPose(model, () -> original.call(model, state));
        } else {
            original.call(model, state);
        }
    }
}
