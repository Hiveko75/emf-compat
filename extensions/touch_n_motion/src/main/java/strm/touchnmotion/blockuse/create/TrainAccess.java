package strm.touchnmotion.blockuse.create;

import strm.touchnmotion.compat.ModBinding;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** Resolve one complete Create API, including its client controls, before using it. */
final class TrainAccess {
    private final Method controlling;
    private final Method toGlobal;
    private final Method passengerAt;
    private final Method contraption;
    private final Method blocks;
    private final Method actors;
    private final Method controlsPos;
    private final Method handlerContraption;

    TrainAccess(Class<?> entity, Class<?> handler, Class<?> vector, Class<?> rider) throws NoSuchMethodException {
        controlling = entity.getMethod("getControllingPlayer");
        toGlobal = entity.getMethod("toGlobalVector", vector, float.class);
        passengerAt = entity.getMethod("getPassengerPosition", rider, float.class);
        contraption = entity.getMethod("getContraption");
        blocks = contraption.getReturnType().getMethod("getBlocks");
        actors = contraption.getReturnType().getMethod("getActors");
        controlsPos = handler.getMethod("getControlsPos");
        handlerContraption = handler.getMethod("getContraption");
    }

    boolean drivenBy(Object entity, Object id) throws ReflectiveOperationException {
        return controlling.invoke(entity) instanceof Optional<?> by && by.isPresent() && by.get().equals(id);
    }

    Object global(Object entity, Object vector, float partial) throws ReflectiveOperationException {
        return toGlobal.invoke(entity, vector, partial);
    }

    Object passenger(Object entity, Object rider, float partial) throws ReflectiveOperationException {
        return passengerAt.invoke(entity, rider, partial);
    }

    Object contraption(Object entity) throws ReflectiveOperationException {
        return contraption.invoke(entity);
    }

    Map<?, ?> blocks(Object train) throws ReflectiveOperationException {
        return (Map<?, ?>) blocks.invoke(train);
    }

    Object ownEntity() throws ReflectiveOperationException {
        return handlerContraption.invoke(null);
    }

    Object ownControls() throws ReflectiveOperationException {
        return controlsPos.invoke(null);
    }

    private record Context(Field local, Field data) {
        static final ClassValue<Context> TYPES = ModBinding.perType(type ->
                new Context(type.getField("localPos"), type.getField("temporaryData")));
    }

    private record Levers(Field speed, Field steering, Field equip, Method lerp) {
        static final ClassValue<Levers> TYPES = ModBinding.perType(type -> {
            Field speed = field(type, "speed");
            return new Levers(speed, field(type, "steering"), field(type, "equipAnimation"),
                    speed.getType().getMethod("getValue", float.class));
        });

        private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }

        float[] sample(Object data, float partial) throws ReflectiveOperationException {
            return new float[]{(float) lerp.invoke(speed.get(data), partial),
                    (float) lerp.invoke(steering.get(data), partial),
                    (float) lerp.invoke(equip.get(data), partial)};
        }
    }

    /** Discard partial samples on failure, so an unavailable lever always appears fully at rest. */
    float[] angles(Object train, Object controls, float partial, Function<Object, Object> contextOf) {
        try {
            if (!(actors.invoke(train) instanceof List<?> entries)) return new float[]{0f, 0f, 1f};
            for (Object actor : entries) {
                Object context = contextOf.apply(actor);
                Context fields = Context.TYPES.get(context.getClass());
                if (!controls.equals(fields.local.get(context))) continue;
                Object data = fields.data.get(context);
                if (data == null || !data.getClass().getName().endsWith("LeverAngles")) break;
                return Levers.TYPES.get(data.getClass()).sample(data, partial);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            // Some Create versions do not expose the animation data.
        }
        return new float[]{0f, 0f, 1f};
    }
}
