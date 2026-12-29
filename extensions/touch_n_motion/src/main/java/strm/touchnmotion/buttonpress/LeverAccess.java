package strm.touchnmotion.buttonpress;

import strm.touchnmotion.compat.ModBinding;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Class-scoped access to Create's client interpolation and the optional drag controller. */
final class LeverAccess {
    private static final ClassValue<LeverAccess> TYPES = ModBinding.perType(LeverAccess::new);
    private static final ClassValue<Method> VALUE = ModBinding.perType(type ->
            ModBinding.optional(() -> type.getMethod("getValue", float.class)));
    private final Field state;
    private final Field eased;

    private LeverAccess(Class<?> type) {
        state = find(type, "state");
        eased = find(type, "clientState");
    }

    private static Field find(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                if (field.trySetAccessible()) return field;
            } catch (NoSuchFieldException | SecurityException | LinkageError absent) {
                // A subclass can inherit the signal fields from the actual lever.
            }
        }
        return null;
    }

    static Integer signal(Object entity) {
        if (entity == null) return null;
        Field field = TYPES.get(entity.getClass()).state;
        if (field == null) return null;
        try {
            return field.getInt(entity);
        } catch (IllegalAccessException | IllegalArgumentException unavailable) {
            return null;
        }
    }

    static float drawn(Object entity, float partial) throws ReflectiveOperationException {
        if (entity == null) return 0f;
        LeverAccess access = TYPES.get(entity.getClass());
        Object lerped = access.eased == null ? null : access.eased.get(entity);
        if (lerped != null) {
            Method value = VALUE.get(lerped.getClass());
            if (value != null) return (Float) value.invoke(lerped, partial);
        }
        return access.state == null ? 0f : access.state.getInt(entity);
    }

    static final class Drag {
        private final Method active;
        private final Field position;

        Drag(Class<?> client) throws ReflectiveOperationException {
            active = client.getMethod("isActive");
            position = client.getDeclaredField("activePos");
            position.setAccessible(true);
        }

        Object current() {
            try {
                return Boolean.TRUE.equals(active.invoke(null)) ? position.get(null) : null;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
                return null;
            }
        }
    }
}
