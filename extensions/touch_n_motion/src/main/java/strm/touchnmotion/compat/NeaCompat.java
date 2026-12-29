package strm.touchnmotion.compat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import strm.emfcompat.core.ConfigRegistry;
import strm.emfcompat.core.EMFCompatConfig;
import strm.emfcompat.core.EMFCompatCore;
import strm.touchnmotion.TouchNMotionMod;
import strm.touchnmotion.horsesync.HorseSync;
import strm.touchnmotion.platform.Platform;
import strm.touchnmotion.ride.BoatRide;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Not Enough Animations animates some of what this mod does - rowing a boat, the seat on a horse -
 * and with both at work a player is posed by one or the other as it falls out. This mod's are the
 * ones meant to show: while the option is on, Not Enough Animations' own for the same thing is
 * switched off in its settings as they are in memory, for as long as this mod's is on, and put
 * back as it was when either is turned off. Its settings file is not written.
 */
public final class NeaCompat {
    public static final String KEY_ENABLED = "compat.nea";
    private static final Logger LOGGER = LoggerFactory.getLogger("EMFCompatNea");
    private static final int EVERY_TICKS = 20;

    /** Not Enough Animations' switches, each with whether this mod does the same now. */
    private static final Map<String, BooleanSupplier> OURS = new LinkedHashMap<>();

    static {
        OURS.put("enableRowBoatAnimation", () -> EMFCompatConfig.getBoolean(BoatRide.KEY_ENABLED, true));
        BooleanSupplier riding = () -> HorseSync.isEnabled() && HorseSync.isRidingAnimation();
        OURS.put("enableHorseAnimation", riding);
        OURS.put("enableHorseLegAnimation", riding);
    }

    private static final Switches SWITCHES = new Switches(OURS);
    private static Boolean present;

    /** Keep ownership of the settings we changed. An option already off belongs to the player. */
    static final class Switches {
        private final Map<String, BooleanSupplier> controls;
        private final Set<String> disabled = new LinkedHashSet<>();
        private final Map<String, Field> fields = new LinkedHashMap<>();
        private Class<?> type;
        private int ticks;
        private boolean failed;

        Switches(Map<String, BooleanSupplier> controls) {
            this.controls = controls;
        }

        boolean due() {
            return !failed && ticks++ % EVERY_TICKS == 0;
        }

        void stop() {
            failed = true;
        }

        boolean apply(Object config, boolean on) throws ReflectiveOperationException {
            if (config == null) return false;
            if (config.getClass() != type) bind(config);
            boolean changed = false;
            for (Map.Entry<String, Field> entry : fields.entrySet()) {
                String name = entry.getKey();
                boolean off = on && controls.get(name).getAsBoolean();
                changed |= update(config, name, entry.getValue(), off);
            }
            return changed;
        }

        /** Check all names before changing any option on an unfamiliar NEA version. */
        private void bind(Object config) throws ReflectiveOperationException {
            Map<String, Field> resolved = new LinkedHashMap<>();
            for (String name : controls.keySet()) {
                Field field = config.getClass().getField(name);
                if (field.getType() != boolean.class || Modifier.isFinal(field.getModifiers()) || !field.canAccess(Modifier.isStatic(field.getModifiers()) ? null : config)) {
                    throw new IllegalAccessException(name);
                }
                resolved.put(name, field);
            }
            fields.clear();
            fields.putAll(resolved);
            type = config.getClass();
        }

        private boolean update(Object config, String name, Field field, boolean off) throws IllegalAccessException {
            if (off) {
                if (!field.getBoolean(config)) return false;
                field.setBoolean(config, false);
                disabled.add(name);
                return true;
            }
            if (!disabled.remove(name) || field.getBoolean(config)) return false;
            field.setBoolean(config, true);
            return true;
        }
    }

    private NeaCompat() {
    }

    public static void register(ConfigRegistry.Group config) {
        config.addBoolean(KEY_ENABLED, "NEA Compat", true,
                "On", "With Not Enough Animations installed, its rowing and horse-riding animations are switched off while this mod's are on: this mod's are the ones shown.",
                "Off", "Not Enough Animations' rowing and horse riding are left as they are set; they and this mod's may show by turns.");
    }

    /** Once a second: each of its switches is as this mod's settings want it. */
    public static void tick() {
        if (!SWITCHES.due()) return;
        if (present == null) present = Platform.isModLoaded("notenoughanimations");
        if (!present) return;
        try {
            Object config = Class.forName("dev.tr7zw.notenoughanimations.versionless.NEABaseMod").getField("config").get(null);
            if (config == null) return;
            boolean on = EMFCompatCore.isCompatEnabled() && EMFCompatConfig.getBoolean(TouchNMotionMod.KEY_ENABLED, true)
                    && EMFCompatConfig.getBoolean(KEY_ENABLED, true);
            if (SWITCHES.apply(config, on)) refresh();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            SWITCHES.stop();
            LOGGER.warn("[NeaCompat] cannot reach Not Enough Animations' settings; its animations are left as they are", e);
        }
    }

    /** It keeps a list of the animations that are on, made when its settings change. */
    private static void refresh() throws ReflectiveOperationException {
        Class<?> loader = Class.forName("dev.tr7zw.notenoughanimations.NEAnimationsLoader");
        Object instance = loader.getField("INSTANCE").get(null);
        if (instance == null) return;
        Object provider = loader.getField("animationProvider").get(instance);
        if (provider != null) provider.getClass().getMethod("refreshEnabledAnimations").invoke(provider);
        if (strm.touchnmotion.DebugLog.decisions()) LOGGER.info("[NeaCompat] kept off now: {}", SWITCHES.disabled);
    }
}
