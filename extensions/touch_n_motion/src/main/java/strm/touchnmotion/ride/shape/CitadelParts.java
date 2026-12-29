package strm.touchnmotion.ride.shape;

import strm.touchnmotion.compat.ModBinding;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Resolve the complete optional model layout before walking a mount's part tree. */
final class CitadelParts {
    private static final String PREFIX = "com.github.alexthe666.citadel.client.model.";
    private final Class<?> modelType;
    private final Method allParts;
    private final Field pivotX, pivotY, pivotZ, cubes, children;
    private final Field x1, y1, z1, x2, y2, z2;

    CitadelParts(ModBinding.Classes classes) throws ReflectiveOperationException {
        modelType = classes.find(PREFIX + "AdvancedEntityModel");
        allParts = modelType.getMethod("getAllParts");
        Class<?> part = classes.find(PREFIX + "basic.BasicModelPart");
        Class<?> box = classes.find(PREFIX + "AdvancedModelBox");
        Class<?> cube = classes.find(PREFIX + "TabulaModelRenderUtils$ModelBox");
        pivotX = part.getField("rotationPointX");
        pivotY = part.getField("rotationPointY");
        pivotZ = part.getField("rotationPointZ");
        cubes = box.getField("cubeList");
        children = box.getField("childModels");
        x1 = cube.getField("posX1");
        y1 = cube.getField("posY1");
        z1 = cube.getField("posZ1");
        x2 = cube.getField("posX2");
        y2 = cube.getField("posY2");
        z2 = cube.getField("posZ2");
    }

    /** Zero asks MountShapes to use another adapter. Shared children belong to their first parent. */
    float halfWidth(Object model) throws ReflectiveOperationException {
        if (!modelType.isInstance(model) || !(allParts.invoke(model) instanceof Iterable<?> parts)) return 0;
        List<Object> all = new ArrayList<>();
        Set<Object> held = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Object part : parts) {
            if (!(children.get(part) instanceof Iterable<?> kids)) return 0;
            all.add(part);
            for (Object child : kids) held.add(child);
        }
        Barrel barrel = new Barrel();
        for (Object part : all) {
            if (!held.contains(part)) collect(part, 0, 0, 0, barrel);
        }
        return barrel.halfWidth;
    }

    private static final class Barrel {
        final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        float volume;
        float halfWidth;

        void consider(float width, float height, float depth) {
            float size = width * height * depth;
            if (size > volume && Float.isFinite(size)) {
                volume = size;
                halfWidth = width / 2f;
            }
        }
    }

    private static float span(float origin, float a, float b) {
        return (origin + Math.max(a, b)) - (origin + Math.min(a, b));
    }

    private void collect(Object part, float ox, float oy, float oz, Barrel barrel) throws IllegalAccessException {
        if (!barrel.seen.add(part)) return;
        float x = ox + pivotX.getFloat(part);
        float y = oy + pivotY.getFloat(part);
        float z = oz + pivotZ.getFloat(part);
        if (cubes.get(part) instanceof Iterable<?> boxes) {
            for (Object box : boxes) {
                barrel.consider(span(x, x1.getFloat(box), x2.getFloat(box)),
                        span(y, y1.getFloat(box), y2.getFloat(box)), span(z, z1.getFloat(box), z2.getFloat(box)));
            }
        }
        if (children.get(part) instanceof Iterable<?> kids) {
            for (Object child : kids) {
                if (cubes.getDeclaringClass().isInstance(child)) collect(child, x, y, z, barrel);
            }
        }
    }
}
