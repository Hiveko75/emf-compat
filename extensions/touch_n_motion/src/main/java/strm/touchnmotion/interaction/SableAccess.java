package strm.touchnmotion.interaction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import strm.touchnmotion.compat.ModBinding;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

/** Sable methods shared across frames. No world, craft or pose is cached in this binding. */
final class SableAccess<V> {
    private static final String BASE = "dev.ryanhcode.sable.";
    private static final Logger LOGGER = LoggerFactory.getLogger("EMFCompatSubLevels");
    private final Object helper;
    private final Class<?> clientSub;
    private final Class<V> vector;
    private final Method containing, intersecting, renderPose, logicalPose, removed;
    private final Method toWorld, toLocal, normalToWorld, normalToLocal;
    private final Constructor<?> box;
    private final Class<?> trackingOwner;
    private final Method tracking;

    private SableAccess(ModBinding.Classes classes, Class<?> level, Class<?> position,
                        Class<?> bounds, Class<V> vector) throws ReflectiveOperationException {
        this.vector = vector;
        helper = classes.find(BASE + "Sable").getField("HELPER").get(null);
        Class<?> boxClass = classes.find(BASE + "companion.math.BoundingBox3d");
        Class<?> boxInterface = classes.find(BASE + "companion.math.BoundingBox3dc");
        Class<?> pose = classes.find(BASE + "companion.math.Pose3dc");
        containing = helper.getClass().getMethod("getContaining", level, position);
        intersecting = helper.getClass().getMethod("getAllIntersecting", level, boxInterface);
        box = boxClass.getConstructor(bounds);
        clientSub = classes.find(BASE + "sublevel.ClientSubLevel");
        renderPose = clientSub.getMethod("renderPose", float.class);
        Class<?> sub = classes.find(BASE + "sublevel.SubLevel");
        logicalPose = sub.getMethod("logicalPose");
        removed = sub.getMethod("isRemoved");
        toWorld = pose.getMethod("transformPosition", vector);
        toLocal = pose.getMethod("transformPositionInverse", vector);
        normalToWorld = pose.getMethod("transformNormal", vector);
        normalToLocal = pose.getMethod("transformNormalInverse", vector);
        Class<?> owner = null;
        Method method = null;
        try {
            owner = classes.find(BASE + "mixinterface.entity.entity_sublevel_collision.EntityMovementExtension");
            method = owner.getMethod("sable$getTrackingSubLevel");
        } catch (ReflectiveOperationException e) {
            LOGGER.info("[SubLevels] no tracking sub-level in this Sable. Finding support under the feet.");
        }
        trackingOwner = owner;
        tracking = method;
    }

    static <V> SableAccess<V> load(ModBinding.Classes classes, Class<?> level, Class<?> position,
                                   Class<?> bounds, Class<V> vector) {
        try {
            return new SableAccess<>(classes, level, position, bounds, vector);
        } catch (ClassNotFoundException missing) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOGGER.warn("[SubLevels] unexpected Sable API. Ignoring craft.", e);
            return null;
        }
    }

    Object containing(Object level, Object pos) {
        return call(containing, helper, level, pos);
    }

    Object tracking(Object entity) {
        if (tracking == null || !trackingOwner.isInstance(entity)) return null;
        Object sub = call(tracking, entity);
        return clientSub.isInstance(sub) ? sub : null;
    }

    Iterable<?> around(Object level, Object area) {
        try {
            Object result = call(intersecting, helper, level, box.newInstance(area));
            return result instanceof Iterable<?> values ? values : List.of();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Sable bounding box failed", e);
        }
    }

    boolean removed(Object sub) { return (boolean) call(removed, sub); }
    Object logicalPose(Object sub) { return call(logicalPose, sub); }
    Object renderPose(Object sub, float partial) { return call(renderPose, sub, partial); }
    V toWorld(Object pose, V local) { return vector.cast(call(toWorld, pose, local)); }
    V toLocal(Object pose, V world) { return vector.cast(call(toLocal, pose, world)); }
    V normalToWorld(Object pose, V local) { return vector.cast(call(normalToWorld, pose, local)); }
    V normalToLocal(Object pose, V world) { return vector.cast(call(normalToLocal, pose, world)); }

    private static Object call(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Sable " + method.getName() + " failed", e);
        }
    }
}
