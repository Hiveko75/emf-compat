package strm.touchnmotion.ride;

import org.joml.Quaternionf;
import java.lang.reflect.Method;
import java.util.Map;

/** Resolve all of a cannon's optional methods before exposing any of them to either game thread. */
record CannonMethods(Method restraintOf, Method setRestraint, Method rotated, Method minYaw,
                     Method clamp, Method orientationOf, Method setOrientation, Method snap) {
    static final ClassValue<Method> CANNON = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            try {
                return type.getMethod("getInternalCannon");
            } catch (NoSuchMethodException missing) {
                throw new IllegalStateException(missing);
            }
        }
    };

    static <T> Object claim(T boat, Map<T, Boolean> turned) throws ReflectiveOperationException {
        if (turned.containsKey(boat)) return null;
        Object cannon = CANNON.get(boat.getClass()).invoke(boat);
        if (cannon == null || turned.putIfAbsent(boat, Boolean.TRUE) != null) return null;
        return cannon;
    }

    static ClassValue<CannonMethods> forDirection(Class<?> direction) {
        return new ClassValue<>() {
            @Override
            protected CannonMethods computeValue(Class<?> tile) {
                try {
                    Method getter = tile.getMethod("getOrientationRestraints");
                    Class<?> restraint = getter.getReturnType();
                    return new CannonMethods(getter, tile.getMethod("setRestraint", restraint),
                            restraint.getMethod("rotated", direction), restraint.getMethod("minYawDeg"),
                            restraint.getMethod("clamp", Quaternionf.class), tile.getMethod("getLocalOrientation", float.class),
                            tile.getMethod("setLocalOrientation", Quaternionf.class), tile.getMethod("snapToWantedRotationInstantly"));
                } catch (NoSuchMethodException missing) {
                    throw new IllegalStateException(missing);
                }
            }
        };
    }
}
