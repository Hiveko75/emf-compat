package strm.touchnmotion.compat;

import java.lang.ref.Reference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Live Simulated controls. The client can replace a manager or clear the current block. */
public final class SimControls {
    private static final String INTERACTIONS = "dev.simulated_team.simulated.index.SimClickInteractions";
    private static final String HOLD = "dev.simulated_team.simulated.util.hold_interaction.";
    private static final ClassValue<Method> POSITION = ModBinding.perType(type -> type.getMethod("getInteractionPos"));
    private static final ClassValue<Method> ACTIVE = ModBinding.perType(type -> type.getMethod("isActive"));

    private SimControls() {
    }

    private static final class Throttle {
        static final Field MANAGER = ModBinding.optional(() ->
                Class.forName(INTERACTIONS).getField("THROTTLE_LEVER_MANAGER"));
    }

    public static Object throttle() {
        return throttle(Throttle.MANAGER);
    }

    static Object throttle(Field manager) {
        if (manager == null) return null;
        try {
            Object handler = manager.get(null);
            if (handler == null || !Boolean.TRUE.equals(ACTIVE.get(handler.getClass()).invoke(handler))) return null;
            return POSITION.get(handler.getClass()).invoke(handler);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    public static final class Wheel {
        private final Field manager;
        private final Method active;
        private final ClassValue<Method> block;

        public Wheel(Class<?> position) throws ReflectiveOperationException {
            this(Class.forName(INTERACTIONS), Class.forName(HOLD + "HoldInteractionManager"),
                    Class.forName(HOLD + "BlockHoldInteraction"), position);
        }

        Wheel(Class<?> interactions, Class<?> holds, Class<?> interaction, Class<?> position)
                throws ReflectiveOperationException {
            manager = interactions.getField("STEERING_WHEEL_MANAGER");
            active = holds.getMethod("isActive", interaction);
            block = ModBinding.perType(type -> type.getMethod("isBlockActive", position));
        }

        private Object current() throws ReflectiveOperationException {
            Object handler = manager.get(null);
            return handler != null && Boolean.TRUE.equals(active.invoke(null, handler)) ? handler : null;
        }

        public boolean held(Object pos) throws ReflectiveOperationException {
            Object handler = current();
            return handler != null && (pos == null || Boolean.TRUE.equals(block.get(handler.getClass()).invoke(handler, pos)));
        }

        public Object position() throws ReflectiveOperationException {
            Object handler = current();
            return handler == null ? null : POSITION.get(handler.getClass()).invoke(handler);
        }
    }

    /** Key and position APIs differ between releases. Resolve each independently. */
    public static final class Typing {
        private final Method mode;
        private final Method keys;
        private final Field typewriter;
        private final Field preset;

        public Typing(String handler) {
            this(ModBinding.<Class<?>>optional(() -> Class.forName(handler)));
        }

        Typing(Class<?> type) {
            mode = type == null ? null : ModBinding.optional(() -> type.getMethod("getMode"));
            keys = type == null ? null : ModBinding.optional(() -> type.getMethod("getPressedKeys"));
            typewriter = type == null ? null : ModBinding.optional(() -> accessible(type, "TYPEWRITER"));
            preset = type == null ? null : ModBinding.optional(() -> accessible(type, "presetKeys"));
        }

        private static Field accessible(Class<?> type, String name) throws ReflectiveOperationException {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }

        public Object current() {
            if (mode == null || typewriter == null) return null;
            try {
                if (!"ACTIVE".equals(String.valueOf(mode.invoke(null)))) return null;
                Object reference = typewriter.get(null);
                return reference instanceof Reference<?> ref ? ref.get() : null;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }

        public Object pressed() {
            return keys == null ? null : ModBinding.optional(() -> keys.invoke(null));
        }

        public Object preset() {
            return preset == null ? null : ModBinding.optional(() -> preset.get(null));
        }
    }
}
