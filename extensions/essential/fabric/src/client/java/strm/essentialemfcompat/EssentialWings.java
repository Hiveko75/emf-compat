package strm.essentialemfcompat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;

/**
 * Asks Essential whether a player wears wings. Essential is not on the compile path (its code is only added when the
 * game starts), so its methods are looked up by name. If one is missing, this says "no wings" from then on, with one
 * line in the log, and the elytra and its trails stay as they are without this addon.
 */
public final class EssentialWings {
    private static final String WINGS = "WINGS";
    private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("essential")
            || FabricLoader.getInstance().isModLoaded("essential-container");

    private static volatile Access access;
    private static volatile boolean failed = false;

    private EssentialWings() {}

    /** The methods of Essential that are used, named as in Essential 1.5.3 for 26.3 and 26.4. */
    private record Access(Class<?> stateExt, Method cosmetics, Method manager, Method models, Method state,
                          Method hiddenParts, Method model, Method cosmetic, Method locator, Method visible,
                          Method slot, Method slotId, Method id) {
        static Access find() throws ReflectiveOperationException {
            Class<?> ext = type("gg.essential.mixins.impl.client.model.PlayerEntityRenderStateExt");
            Class<?> manager = type("gg.essential.cosmetics.WearablesManager");
            Class<?> instance = type("gg.essential.model.ModelInstance");
            Class<?> cosmetic = type("gg.essential.network.cosmetics.Cosmetic");
            return new Access(ext,
                    ext.getMethod("essential$getCosmetics"),
                    type("gg.essential.cosmetics.CosmeticsRenderState").getMethod("wearablesManager"),
                    manager.getMethod("getModels"),
                    manager.getMethod("getState"),
                    type("gg.essential.cosmetics.CosmeticsState").getMethod("getHiddenParts"),
                    instance.getMethod("getModel"),
                    instance.getMethod("getCosmetic"),
                    instance.getMethod("getLocator"),
                    type("gg.essential.cosmetics.state.WearableLocator").getMethod("getWearableVisible"),
                    cosmetic.getMethod("getSlot"),
                    type("gg.essential.mod.cosmetics.CosmeticSlot").getMethod("getId"),
                    cosmetic.getMethod("getId"));
        }

        private static Class<?> type(String name) throws ClassNotFoundException {
            return Class.forName(name, false, EssentialWings.class.getClassLoader());
        }
    }

    /** Resolve optional methods during the first grounded probe. A later draw may retry. */
    static void prepare() {
        if (!INSTALLED || failed || access != null) return;
        try {
            access();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            // The real draw reports a persistent failure through fail().
        }
    }

    /** True if Essential draws a wings cosmetic on the player of this render state. */
    public static boolean shownOn(Object renderState) {
        if (!INSTALLED || failed || !(renderState instanceof AvatarRenderState)) return false;
        try {
            Access a = access();
            if (!a.stateExt.isInstance(renderState)) return false;
            Object cosmetics = a.cosmetics.invoke(renderState);
            // Null for an invisible player or a spectator, and with cosmetics switched off in the inventory.
            Object manager = cosmetics == null ? null : a.manager.invoke(cosmetics);
            if (manager == null) return false;
            for (Object instance : ((Map<?, ?>) a.models.invoke(manager)).values()) {
                if (isWings(a, instance) && drawn(a, manager, instance)) return true;
            }
            return false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** True if this ModelInstance of Essential is a wings cosmetic. */
    static boolean isWings(Object modelInstance) {
        if (failed) return false;
        try {
            return isWings(access(), modelInstance);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** The geometry of a ModelInstance; another object once the player picks another variant. */
    static Object modelOf(Object modelInstance) {
        try {
            return access().model.invoke(modelInstance);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return modelInstance;
        }
    }

    private static boolean isWings(Access a, Object instance) throws ReflectiveOperationException {
        return isWingSlot(a.slotId.invoke(a.slot.invoke(a.cosmetic.invoke(instance))));
    }

    static boolean isWingSlot(Object slotId) {
        return WINGS.equals(slotId);
    }

    /** False while an emote or another cosmetic hides the wings, or everything on the body. */
    private static boolean drawn(Access a, Object manager, Object instance) throws ReflectiveOperationException {
        if (!(Boolean) a.visible.invoke(a.locator.invoke(instance))) return false;
        Object id = a.id.invoke(a.cosmetic.invoke(instance));
        Object hidden = ((Map<?, ?>) a.hiddenParts.invoke(a.state.invoke(manager))).get(id);
        if (hidden instanceof Set<?> parts) {
            for (Object part : parts) {
                if (part instanceof Enum<?> name && name.name().equals("BODY")) return false;
            }
        }
        return true;
    }

    private static Access access() throws ReflectiveOperationException {
        Access ready = access;
        return ready != null ? ready : resolve();
    }

    private static synchronized Access resolve() throws ReflectiveOperationException {
        if (access == null) access = Access.find();
        return access;
    }

    private static synchronized void fail(Throwable e) {
        if (failed) return;
        failed = true;
        LoggerFactory.getLogger("EMF Compat: Essential")
                .warn("Could not ask Essential for wings; the elytra is drawn as usual ({})", e.toString());
    }
}
