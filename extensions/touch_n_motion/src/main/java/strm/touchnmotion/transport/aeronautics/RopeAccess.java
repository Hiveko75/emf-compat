package strm.touchnmotion.transport.aeronautics;

import org.joml.Vector3d;
import org.slf4j.LoggerFactory;
import strm.touchnmotion.compat.ModBinding;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/** A single binding for Simulated. Look up the current manager and strand on each read. */
final class RopeAccess {
    private static final String BASE = "dev.simulated_team.simulated.content.blocks.rope.strand.client.";
    private final Method manager, strands, strand, points, bounds, uuid, render;

    private RopeAccess(ModBinding.Classes classes, Class<?> level) throws ReflectiveOperationException {
        Class<?> managers = classes.find(BASE + "ClientLevelRopeManager");
        Class<?> ropes = classes.find(BASE + "ClientRopeStrand");
        manager = managers.getMethod("getOrCreate", level);
        strands = managers.getMethod("getAllStrands");
        strand = managers.getMethod("getStrand", UUID.class);
        points = ropes.getMethod("getPoints");
        bounds = ropes.getMethod("getBounds");
        uuid = ropes.getMethod("getUuid");
        render = classes.find(BASE + "ClientRopePoint").getMethod("renderPos", float.class, Vector3d.class);
    }

    static RopeAccess load(ModBinding.Classes classes, Class<?> level) {
        try {
            return new RopeAccess(classes, level);
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException incompatible) {
            LoggerFactory.getLogger("EMFCompatTransport").warn("Aeronautics rope API unavailable", incompatible);
            return null;
        }
    }

    Iterable<?> strands(Object level) {
        Object all = call(strands, call(manager, null, level));
        return all instanceof Iterable<?> values ? values : List.of();
    }

    List<?> vertices(Object level, UUID id) {
        Object rope = call(strand, call(manager, null, level), id);
        return rope == null ? List.of() : points(rope);
    }

    List<?> points(Object rope) {
        Object result = call(points, rope);
        return result instanceof List<?> list ? list : List.of();
    }

    Object bounds(Object rope) {
        return call(bounds, rope);
    }

    UUID id(Object rope) {
        return (UUID) call(uuid, rope);
    }

    Vector3d position(Object point, float partialTick) {
        return (Vector3d) call(render, point, partialTick, new Vector3d());
    }

    private static Object call(Method method, Object receiver, Object... args) {
        try {
            return method.invoke(receiver, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Aeronautics rope " + method.getName(), e);
        }
    }
}
