package strm.touchnmotion.ride;

import org.joml.Vector3f;
import strm.touchnmotion.compat.ModBinding;

import java.lang.reflect.Method;

/** Tracks barrel motion relative to the boat. A turning boat alone does not count as aiming. */
final class CannonMotion {
    private static final long LINGER_NANOS = 1_500_000_000L;

    record Access(Method position, Method facing) {
        static final ClassValue<Access> TYPES = ModBinding.perType(type ->
                new Access(type.getMethod("getGlobalPosition", float.class), type.getMethod("getGlobalFacing", float.class)));

        Vector3f direction(Object cannon, float partial) throws ReflectiveOperationException {
            return new Vector3f((Vector3f) facing.invoke(cannon, partial)).normalize();
        }

        Object origin(Object cannon, float partial) throws ReflectiveOperationException {
            return position.invoke(cannon, partial);
        }
    }

    private final Vector3f last = new Vector3f();
    private boolean sampled;
    private boolean turned;
    private long turnTime;

    boolean sample(Vector3f facing, float yaw, long now) {
        Vector3f local = new Vector3f(facing).rotateY(yaw);
        if (!sampled) {
            last.set(local);
            sampled = true;
        } else if (last.distance(local) > 0.01f) {
            last.set(local);
            turnTime = now;
            turned = true;
        }
        return turned && now - turnTime < LINGER_NANOS;
    }
}
