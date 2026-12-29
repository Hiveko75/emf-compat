package strm.touchnmotion.ride.shape;

import net.minecraft.world.entity.LivingEntity;
import strm.touchnmotion.ride.MountShape;

import strm.touchnmotion.compat.ModBinding;

/**
 * Mounts drawn by Citadel's models - Ice and Fire's dragons, hippogryphs and the like, Alex's Mobs - whose parts
 * are Citadel's {@code AdvancedModelBox}, not the game's model parts. Read by name (Citadel's names are its own,
 * not remapped): each part's pivot ({@code rotationPointX/Y/Z}), its boxes ({@code cubeList}, corners
 * {@code posX1..posZ2}) and its children ({@code childModels}), from the parts no other part holds.
 *
 * <p>Such mounts are drawn larger as they grow, by the renderer: the scale is the renderer's own
 * ({@code Platform.rendererScale}). No hooves - a dragon is not stood on its feet here.</p>
 */
public final class CitadelShape {

    private static final class Api {
        static final CitadelParts PARTS = ModBinding.optional(() -> new CitadelParts(Class::forName));
    }

    private CitadelShape() {}

    /** A {@code MountShapes} adapter: the measure of a Citadel model, {@code null} for any other. */
    public static MountShape measure(LivingEntity mount, Object model) {
        if (Api.PARTS == null) return null;
        try {
            float halfWidth = Api.PARTS.halfWidth(model);
            if (halfWidth == 0) return null;
            float scale = strm.touchnmotion.platform.Platform.rendererScale(mount);
            return new MountShape(halfWidth, null, 24f, scale, "citadel");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
