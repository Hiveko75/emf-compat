package strm.emfcompat.core.fabric;

import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Resolve only the flight classes in this mod. No animation, model or static initializer is run. */
final class PosePreload {
    private static final Logger LOG = LoggerFactory.getLogger("EMF Compat Core");

    private PosePreload() {}

    static void init() {
        FabricLoader loader = FabricLoader.getInstance();
        String version = loader.getModContainer("entity_model_features")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
        if (!version.matches("3[.]3[.]1[67]([^0-9.].*)?")) return;
        if (allowed("emf")) ClientLifecycleEvents.CLIENT_STARTED.register(client -> preload());
    }

    private static void preload() {
        resolve("strm.emfcompat.core.SavedPoses");
        ModContainer owner = FabricLoader.getInstance().getModContainer("emf_compat_core").orElse(null);
        if (owner == null || !owner.getMetadata().getVersion().getFriendlyString()
                .matches("2[.]4[.]0([^0-9.].*)?") || !allowed("emf.poses")) return;
        // A reduced build may omit the pose pair. Never resolve a namesake from a different jar.
        String pause = "strm.emfcompat.core.PauseOverride";
        String interpolator = "strm.emfcompat.core.PoseInterpolator";
        if (owner.findPath(pause.replace('.', '/') + ".class").isEmpty()
                || owner.findPath(interpolator.replace('.', '/') + ".class").isEmpty()) return;
        resolve(pause);
        resolve(interpolator);
    }

    private static void resolve(String name) {
        try {
            Class.forName(name, false, PosePreload.class.getClassLoader());
        } catch (ClassNotFoundException | RuntimeException | LinkageError failure) {
            LOG.warn("Skipping optional class {}", name, failure);
        }
    }

    /** Optional pack policy. The client also works without Modpack Patches. */
    @SuppressWarnings("unchecked")
    private static boolean allowed(String key) {
        try {
            var loader = FabricLoader.getInstance();
            var policies = loader.getEntrypoints("hiveko:preload_policy_v1", Predicate.class);
            // Earlier Patches already handles the flight list.
            if (policies.isEmpty()
                    && (loader.isModLoaded("modpack-patches") || loader.isModLoaded("vanilla-finest-fixes"))) return false;
            for (var policy : policies) {
                if (!policy.test(key)) return false;
            }
            return true;
        } catch (RuntimeException | LinkageError failure) {
            LOG.warn("Cannot check startup option {}", key, failure);
            return false;
        }
    }
}
