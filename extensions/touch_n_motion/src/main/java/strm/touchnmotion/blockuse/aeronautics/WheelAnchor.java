package strm.touchnmotion.blockuse.aeronautics;

import net.minecraft.core.BlockPos;

import java.util.function.ToDoubleBiFunction;

/** The local player's held or last-seen wheel, shared by the tick and pose callbacks. */
final class WheelAnchor<T> {
    private static final double REACH = 3.0;
    private final ToDoubleBiFunction<T, BlockPos> distance;
    private Object level;
    private Object seat;
    private BlockPos wheel;

    WheelAnchor(ToDoubleBiFunction<T, BlockPos> distance) {
        this.distance = distance;
    }

    synchronized void clear() {
        level = null;
        seat = null;
        wheel = null;
    }

    private boolean reachable(T player, BlockPos position) {
        return distance.applyAsDouble(player, position) <= REACH;
    }

    synchronized BlockPos update(T player, Object world, Object vehicle, BlockPos candidate) {
        if (world == null || vehicle == null) {
            clear();
            return null;
        }
        if (level != world || seat != vehicle) {
            level = world;
            seat = vehicle;
            wheel = null;
        }
        if (candidate != null && reachable(player, candidate)) {
            wheel = candidate.immutable();
        } else if (wheel != null && (wheel.equals(candidate) || !reachable(player, wheel))) {
            // Looking away keeps the grip only while the remembered wheel is still reachable.
            wheel = null;
        }
        return wheel;
    }
}
