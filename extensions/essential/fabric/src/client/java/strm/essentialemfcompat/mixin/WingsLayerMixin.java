package strm.essentialemfcompat.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import strm.essentialemfcompat.EssentialEMFCompatClient;
import strm.essentialemfcompat.EssentialWings;
import strm.essentialemfcompat.WingCapture;

/** Leaves the elytra out on a player who wears Essential wings, so the two pairs of wings are not drawn together. */
@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void essentialemfcompat$leaveOutElytra(PoseStack matrices, SubmitNodeCollector collector, int light,
                                                   HumanoidRenderState state, float yaw, float pitch, CallbackInfo ci) {
        if (state.chestEquipment.isEmpty() || WingCapture.inPrivateDraw()
                || !EssentialEMFCompatClient.wingsReplaceElytra()) return;
        if (EssentialWings.shownOn(state)) ci.cancel();
    }
}
