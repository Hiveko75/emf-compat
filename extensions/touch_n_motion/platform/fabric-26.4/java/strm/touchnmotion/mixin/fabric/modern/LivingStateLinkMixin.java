package strm.touchnmotion.mixin.fabric.modern;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import strm.touchnmotion.fabric.MotionStartup;

@Mixin(LivingEntityRenderState.class)
abstract class LivingStateLinkMixin implements MotionStartup.Link {
    @Unique private transient Object tnm$owner;
    @Unique private transient LivingEntity tnm$entity;

    @Override public void tnm$bind(LivingEntity from) {
        tnm$entity = from;
        tnm$owner = this;
    }

    @Override public LivingEntity tnm$lookup() {
        // A shallow copy for a private wing draw was never a key in DrawnEntities.
        return tnm$owner == this ? tnm$entity : null;
    }
}
