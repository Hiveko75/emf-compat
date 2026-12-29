package strm.emfcompat.parcool.compat;

import java.lang.reflect.Method;

/** Keep the two optional carrying APIs independent even when an installed version is incompatible. */
final class CarryAccess {
    private final Method carryData;
    private final Method carrying;
    private final Method grabbing;

    CarryAccess(Class<?> player, ActionAccess.Resolver<Class<?>> carry, ActionAccess.Resolver<Class<?>> grab) {
        Method data = null;
        Method active = null;
        try {
            data = carry.load().getMethod("getCarryData", player);
            active = data.getReturnType().getMethod("isCarrying");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException missing) {
            data = null;
        }
        carryData = data;
        carrying = active;
        Method held;
        try {
            held = grab.load().getMethod("isPlayerGrabbing", player);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException missing) {
            held = null;
        }
        grabbing = held;
    }

    boolean handsFull(Object player) {
        return player != null && (carried(player) || grabbed(player));
    }

    private boolean carried(Object player) {
        if (carryData == null) return false;
        try {
            Object data = carryData.invoke(null, player);
            return data != null && Boolean.TRUE.equals(carrying.invoke(data));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    private boolean grabbed(Object player) {
        if (grabbing == null) return false;
        try {
            return Boolean.TRUE.equals(grabbing.invoke(null, player));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
