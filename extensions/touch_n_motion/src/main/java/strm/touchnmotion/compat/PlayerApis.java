package strm.touchnmotion.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;

/** Optional player state. Cache only the API and keep sampling each mod's current values. */
final class PlayerApis {
    private PlayerApis() {
    }

    static final class Seat {
        private final Object sitLayer;
        private final Method layer;
        private final Method active;

        Seat(Class<?> seat, Class<?> access, Class<?> player, Class<?> key) throws ReflectiveOperationException {
            sitLayer = seat.getField("SIT_LAYER").get(null);
            layer = access.getMethod("getPlayerAnimationLayer", player, key);
            active = layer.getReturnType().getMethod("isActive");
        }

        boolean seated(Object player) throws ReflectiveOperationException {
            Object animation = layer.invoke(null, player, sitLayer);
            return animation != null && Boolean.TRUE.equals(active.invoke(animation));
        }
    }

    static final class Models {
        private static final List<String> PLAYERS = List.of("player", "player_slim");
        private static final ClassValue<Method> GET = ModBinding.perType(type -> type.getMethod("getConfig"));
        private static final ClassValue<Field> DISABLED = ModBinding.perType(type -> type.getField("modelsNamesDisabled"));
        private final Method config;

        Models(Class<?> emf) throws NoSuchMethodException {
            config = emf.getMethod("config");
        }

        String switchedOff() throws ReflectiveOperationException {
            Object handler = config.invoke(null);
            if (handler == null) return null;
            Object settings = GET.get(handler.getClass()).invoke(handler);
            if (settings == null) return null;
            Object names = DISABLED.get(settings.getClass()).get(settings);
            if (names instanceof Collection<?> collection) {
                for (String model : PLAYERS) if (collection.contains(model)) return model;
            }
            return null;
        }
    }
}
