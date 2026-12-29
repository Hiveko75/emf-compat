package strm.emfcompat.parcool.compat;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Look straight ahead first, then around either side of a corner. Distances are in blocks. */
final class LedgeSearch {
    private static final double[] SEARCH_TURNS = {0, 45, -45, 90, -90};
    private static final double ONTO_TOP = 0.22;
    private static final double HOLD_REACH = 1.0;

    private LedgeSearch() {}

    @FunctionalInterface
    interface Ray<T> {
        BlockHitResult clip(T player, Vec3 from, Vec3 to);
    }

    @Nullable
    static <T> BlockHitResult top(T player, Vec3 shoulder, Vec3 wall, Ray<T> ray) {
        for (double turn : SEARCH_TURNS) {
            Vec3 dir = wall.yRot((float) Math.toRadians(turn));
            BlockHitResult face = ray.clip(player, shoulder, shoulder.add(dir.scale(1.2)));
            if (face.getType() == HitResult.Type.MISS) {
                // A shoulder can already be above the edge.
                Vec3 lower = shoulder.add(0, -0.4, 0);
                face = ray.clip(player, lower, lower.add(dir.scale(1.2)));
            }
            if (face.getType() == HitResult.Type.MISS) continue;
            double depth = face.getLocation().subtract(shoulder).dot(dir);
            Vec3 above = shoulder.add(dir.scale(depth + ONTO_TOP)).add(0, 1.0, 0);
            BlockHitResult found = ray.clip(player, above, above.add(0, -1.8, 0));
            if (found.getType() != HitResult.Type.MISS && found.getDirection() == Direction.UP) {
                return found;
            }
        }
        return null;
    }

    @Nullable
    static Vec3 retained(@Nullable Vec3 grip, Vec3 shoulder) {
        if (grip == null || grip.distanceTo(shoulder) > HOLD_REACH) return null;
        return grip;
    }
}
