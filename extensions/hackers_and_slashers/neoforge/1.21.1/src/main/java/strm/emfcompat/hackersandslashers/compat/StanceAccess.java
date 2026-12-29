package strm.emfcompat.hackersandslashers.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Function;

/** Resolve the preset API and the independent animation fallback once, never the player's item or pose. */
final class StanceAccess<P> {
    @FunctionalInterface
    interface Classes {
        Class<?> find(String name) throws ClassNotFoundException;
    }

    private static final class Presets {
        private final Method resolve;
        private final Field stances;
        private final Field idle;

        Presets(Classes classes, Class<?> item) throws ReflectiveOperationException {
            Class<?> helper = classes.find("net.dndats.hackersandslashers.utils.helper.ItemHelper");
            resolve = helper.getMethod("resolvePresetStats", item);
            Class<?> type = classes.find("net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride");
            stances = type.getField("stances");
            idle = stances.getType().getField("onIdle");
        }

        boolean active(Object stack) throws ReflectiveOperationException {
            Object preset = resolve.invoke(null, stack);
            if (preset == null) return false;
            Object poses = stances.get(preset);
            return poses != null && idle.get(poses) != null;
        }
    }

    private final Presets presets;
    private final Field current;
    private final Function<P, ?> heldItem;
    private final Function<P, ?> controller;
    private final Object placeholder;

    StanceAccess(Classes classes, Class<?> item, Function<P, ?> heldItem,
                 Function<P, ?> controller, Object placeholder) {
        this.heldItem = heldItem;
        this.controller = controller;
        this.placeholder = placeholder;
        presets = findPresets(classes, item);
        current = findCurrent(classes);
    }

    private static Presets findPresets(Classes classes, Class<?> item) {
        try {
            return new Presets(classes, item);
        } catch (Throwable unavailable) {
            return null;
        }
    }

    private static Field findCurrent(Classes classes) {
        try {
            return classes.find("net.dndats.api.animations.HnSPlayerPoseController").getField("currentPoseAnim");
        } catch (Throwable unavailable) {
            return null;
        }
    }

    /** Called only after confirming the layer itself is active. An absent preset is a definite no. */
    boolean active(P player) {
        if (presets != null) {
            try {
                return presets.active(heldItem.apply(player));
            } catch (Throwable unavailable) {
                // A failed read is inconclusive. The layer can still identify its empty idle pose.
            }
        }
        if (current == null) return true;
        try {
            Object layer = controller.apply(player);
            return !current.getDeclaringClass().isInstance(layer) || !placeholder.equals(current.get(layer));
        } catch (Throwable unavailable) {
            // Preserve the active layer when neither optional API can identify the stance.
            return true;
        }
    }
}
