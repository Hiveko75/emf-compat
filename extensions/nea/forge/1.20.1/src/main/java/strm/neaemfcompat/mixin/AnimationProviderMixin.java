package strm.neaemfcompat.mixin;

import dev.tr7zw.notenoughanimations.logic.AnimationProvider;
import dev.tr7zw.notenoughanimations.api.BasicAnimation;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import strm.emfcompat.core.ActiveParts;
import strm.emfcompat.core.EMFCompatCore;
import strm.emfcompat.core.PoseManager;
import strm.neaemfcompat.compat.AnimationSelection;
import strm.neaemfcompat.NEAEMFCompat;

@Mixin(AnimationProvider.class)
public class AnimationProviderMixin {

    @Unique
    private BasicAnimation[] neaemfcompat$animationArray;

    @Inject(method = "applyAnimations", at = @At("HEAD"), remap = false)
    private void neaemfcompat$resetAnimationArray(AbstractClientPlayer entity, PlayerModel model, float delta, float swing, CallbackInfo ci) {
        this.neaemfcompat$animationArray = null;
    }

    @ModifyVariable(
            method = "applyAnimations",
            at = @At(value = "STORE"),
            ordinal = 0,
            remap = false
    )
    private BasicAnimation[] neaemfcompat$captureAnimationArray(BasicAnimation[] animation) {
        this.neaemfcompat$animationArray = animation;
        return animation;
    }

    @Inject(method = "applyAnimations", at = @At("RETURN"), remap = false)
    private void neaemfcompat$onApplyAnimationsReturn(AbstractClientPlayer entity, PlayerModel model, float delta, float swing, CallbackInfo ci) {
        if (!NEAEMFCompat.isEnabled()) {
            PoseManager.clearPoses(entity.getUUID());
            return;
        }

        BasicAnimation[] animation = this.neaemfcompat$animationArray;
        if (animation == null) {
            PoseManager.clearPoses(entity.getUUID());
            return;
        }

        if (EMFCompatCore.isLocalPlayerInFirstPerson(entity.getUUID())) {
            PoseManager.clearPoses(entity.getUUID());
            return;
        }

        ActiveParts parts = AnimationSelection.forPlayer(entity, animation, AbstractHorse.class);
        if (parts == null) {
            PoseManager.clearPoses(entity.getUUID());
        } else {
            PoseManager.setActiveParts(entity.getUUID(), parts, model);
        }
    }
}
