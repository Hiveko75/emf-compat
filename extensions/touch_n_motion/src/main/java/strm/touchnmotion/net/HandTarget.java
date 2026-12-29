package strm.touchnmotion.net;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Target fields of a HandsState packet. Held controls take priority over the crosshair. */
record HandTarget(int flags, BlockPos block, int face, double x, double y, double z, int entity) {
    private static final HandTarget NONE = new HandTarget(0, null, 0, 0, 0, 0, -1);

    /** State supplied by the local client alongside the target. Each sample starts with no controls. */
    static final class Controls {
        private int buttons;
        private BlockPos throttle;
        private BlockPos typing;
        private int key = -1;
        private BlockPos drivePos;
        private int drive = -1;

        void buttons(boolean grounded, boolean use, boolean attack) {
            buttons = grounded ? HandsState.GROUND : 0;
            if (use) buttons |= HandsState.USE;
            if (attack) buttons |= HandsState.ATTACK;
        }

        void held(BlockPos lever, BlockPos typewriter, int pressedKey) {
            throttle = lever;
            typing = typewriter;
            key = typing == null ? -1 : pressedKey;
        }

        void driving(BlockPos controls, int train) {
            drivePos = controls;
            drive = train;
        }
    }

    HandsState packet(Controls input, boolean menu, int actions, BlockPos menuPos, HandsDetails details) {
        int combined = flags | input.buttons;
        if (input.throttle != null) combined |= HandsState.THROTTLE;
        if (input.typing != null) combined |= HandsState.TYPING;
        if (input.drivePos != null) combined |= HandsState.DRIVE;
        return new HandsState(0, combined, block, face, x, y, z, entity, input.throttle, input.typing,
                input.key, menu ? 1 : 0, actions, input.drive, input.drivePos, menu ? menuPos : null, details);
    }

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
