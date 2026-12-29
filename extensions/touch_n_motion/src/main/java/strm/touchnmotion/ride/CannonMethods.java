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

    /** Both sides reverse the blind arc. Only the server adjusts an obstructed barrel. */
    void turn(Object cannon, Object[] directions, boolean client) throws ReflectiveOperationException {
        Object own = restraintOf.invoke(cannon);
        float wanted = (Float) minYaw.invoke(own) + 180f;
        for (Object direction : directions) {
            Object about = rotated.invoke(own, direction);
            float difference = (Float) minYaw.invoke(about) - wanted;
            if (!(Math.abs(Math.IEEEremainder(difference, 360)) < 1f)) continue;
            setRestraint.invoke(cannon, about);
            if (!client) turnBarrel(cannon, about);
            return;
        }
    }

    private void turnBarrel(Object cannon, Object about) throws ReflectiveOperationException {
        Quaternionf looks = new Quaternionf((Quaternionf) orientationOf.invoke(cannon, 1f));
        Quaternionf kept = (Quaternionf) clamp.invoke(about, new Quaternionf(looks));
        if (kept.equals(looks, 1e-3f)) return;
        setOrientation.invoke(cannon, new Quaternionf().rotationY((float) Math.PI).mul(looks));
        snap.invoke(cannon);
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
