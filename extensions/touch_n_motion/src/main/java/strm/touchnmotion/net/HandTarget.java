package strm.touchnmotion.net;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Target fields of a HandsState packet. Held controls take priority over the crosshair. */
record HandTarget(int flags, BlockPos block, int face, double x, double y, double z, int entity) {
    private static final HandTarget NONE = new HandTarget(0, null, 0, 0, 0, 0, -1);

    static BlockPos control(BlockPos typing, BlockPos throttle, BlockPos wheel) {
        if (typing != null) return typing;
        return throttle != null ? throttle : wheel;
    }

    static HandTarget capture(BlockPos held, HitResult hit) {
        if (held != null) {
            return new HandTarget(HandsState.HOLD | HandsState.BLOCK, held.immutable(), 1,
                    held.getX() + .5, held.getY() + .5, held.getZ() + .5, -1);
        }
        if (hit instanceof BlockHitResult target && hit.getType() == HitResult.Type.BLOCK) {
            Vec3 point = hit.getLocation();
            return new HandTarget(HandsState.BLOCK, target.getBlockPos().immutable(),
                    target.getDirection().get3DDataValue(), quantize(point.x), quantize(point.y), quantize(point.z), -1);
        }
        if (hit instanceof EntityHitResult target) {
            return new HandTarget(HandsState.ENTITY, null, 0, 0, 0, 0, target.getEntity().getId());
        }
        return NONE;
    }

    static BlockPos breaking(boolean destroying, HitResult hit) {
        return destroying && hit instanceof BlockHitResult target && target.getType() == HitResult.Type.BLOCK
                ? target.getBlockPos() : null;
    }

    // One sixteenth is finer than the hand can show and keeps a steady look from reading as a change.
    private static double quantize(double coordinate) {
        return Math.round(coordinate * 16) / 16.0;
    }
}
