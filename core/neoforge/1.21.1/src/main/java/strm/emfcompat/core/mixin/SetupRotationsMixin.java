package strm.emfcompat.core.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import strm.emfcompat.core.CrouchCapture;
import strm.emfcompat.core.CrouchNormalizer;

/**
 * Corrects how far {@code setupRotations} moves the whole render of a crouching player. The
 * correction itself lives in {@link CrouchNormalizer}.
 *
 * <p>Animation libraries do not only pose the model's parts. Both of them — zigythebird's in
 * {@code PlayerRendererMixin.applyBodyTransforms}, kosmx's in its own renderer mixin — also
 * translate, rotate and scale the entire {@link PoseStack} from their {@code body} bone, inside
 * {@code setupRotations}. Hackers 'n Slashers' sneak poses move that bone by -4, which drops the
 * whole player a quarter of a block on top of vanilla's own crouch offset. None of it shows up on
 * the model's parts, which is why a part-level probe saw nothing move.</p>
 *
 * <p>Taken around the call rather than inside the method, so that everything injected into it is
 * counted whichever order the libraries' mixins were applied in. The delta is
 * {@code before⁻¹ · after}: the translation that remains is what the method added, in the frame
 * the entity was placed in, whatever rotation the camera had already put on the stack.</p>
 */
@Mixin(LivingEntityRenderer.class)
public abstract class SetupRotationsMixin {

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"
            )
    )
    private void emfcompat$beforeSetupRotations(LivingEntity entity, float yaw, float partialTicks,
                                                PoseStack poseStack, MultiBufferSource buffers,
                                                int light, CallbackInfo ci) {
        CrouchCapture.begin(poseStack.last().pose(), CrouchNormalizer.appliesTo(entity));
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
                    shift = At.Shift.AFTER
            )
    )
    private void emfcompat$afterSetupRotations(LivingEntity entity, float yaw, float partialTicks,
                                               PoseStack poseStack, MultiBufferSource buffers,
                                               int light, CallbackInfo ci) {
        CrouchCapture.finish(poseStack.last().pose());
    }
}
