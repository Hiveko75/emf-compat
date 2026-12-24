package strm.essentialemfcompat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dbrighthd.elytratrails.config.ModConfig;
import dbrighthd.elytratrails.config.pack.ResolvedSampleSettings;
import dbrighthd.elytratrails.rendering.Emitter;
import dbrighthd.elytratrails.rendering.WingTipSampler;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import strm.essentialemfcompat.EssentialEMFCompatClient;
import strm.essentialemfcompat.WingCapture;
import strm.essentialemfcompat.WingEmitters;

import java.util.List;
import java.util.Map;

/**
 * Elytra Contrails 1.6.x: on a player who wears Essential wings, the trails start at the tips of those wings.
 *
 * <p>The mod's own search runs as always and decides whether there is a trail on this frame. The two positions
 * it found on the elytra are exchanged, and wings with two pairs add two more. Where no wing tip was found, its own answer stays. The hook is inside the
 * search and not where it is called, so it goes together with Vanilla Finest Fixes, which hooks the call.
 */
@Pseudo
@Mixin(WingTipSampler.class)
public abstract class WingTipSamplerMixin {
    @Shadow public Map<Integer, List<Emitter>> gatheredTrailsThisFrame;
    @Shadow private ModConfig config;

    @WrapMethod(method = "getPlayerTrailEmitterPositions", require = 0)
    private WingTipSampler.PlayerEmitters essentialemfcompat$fromEssentialWings(Avatar player, float partialTick,
            Operation<WingTipSampler.PlayerEmitters> original) {
        boolean flying = player.isFallFlying();
        boolean trails = EssentialEMFCompatClient.trailsFromWings();
        if (!flying && trails) WingCapture.prepare();
        boolean measure = flying && trails;
        WingCapture.enter();
        if (measure) WingCapture.begin();
        try {
            WingTipSampler.PlayerEmitters found = original.call(player, partialTick);
            if (!measure || !found.valid() || !WingCapture.unfolded()) return found;
            List<Emitter> tips = WingEmitters.replace(found.emitters(), WingCapture.left(), WingCapture.right(),
                    WingCapture.lowerLeft(), WingCapture.lowerRight(),
                    config != null && config.alwaysSnapTrail ? gatheredTrailsThisFrame : null, player.getId());
            return tips == null ? found : new WingTipSampler.PlayerEmitters(true, tips);
        } finally {
            if (measure) WingCapture.finish();
            WingCapture.leave();
        }
    }

    /** The mod's search for trail bones in a pack's player model: another private draw, left as it is. */
    @WrapMethod(method = "getEntityTrailEmitterPositions", require = 0)
    private WingTipSampler.EntityEmitters essentialemfcompat$privateDraw(Entity entity, float partialTick,
            ResolvedSampleSettings settings, Operation<WingTipSampler.EntityEmitters> original) {
        WingCapture.enter();
        try {
            return original.call(entity, partialTick, settings);
        } finally {
            WingCapture.leave();
        }
    }
}
