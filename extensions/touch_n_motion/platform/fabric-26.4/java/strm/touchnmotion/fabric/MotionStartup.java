package strm.touchnmotion.fabric;

import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Resolve only the flight classes in this mod. No animation, model or static initializer is run. */
public final class MotionStartup {
    private static final Logger LOG = LoggerFactory.getLogger("Touch N Motion");

    private MotionStartup() {}

    public interface Link {
        void tnm$bind(LivingEntity from);
        LivingEntity tnm$lookup();
    }

    // Render hooks may query this before Fabric has checked the pack policy.
    private static boolean links = false;

    public static boolean linksEnabled() {
        return links;
    }

    static void init() {
        FabricLoader loader = FabricLoader.getInstance();
        links = !loader.isModLoaded("vf_frame_trials") && allowed("touch")
                && loader.getModContainer("minecraft").map(mod ->
                        "26.4.1".equals(mod.getMetadata().getVersion().getFriendlyString())).orElse(false);
        if (allowed("motion")) ClientLifecycleEvents.CLIENT_STARTED.register(client -> preload());
    }

    private static void preload() {
        for (String name : new String[] {
                "strm.touchnmotion.ride.MountShape",
                "strm.touchnmotion.ride.MountShapes",
                "strm.touchnmotion.ride.shape.PartShape"}) {
            try {
                Class.forName(name, false, MotionStartup.class.getClassLoader());
            } catch (ClassNotFoundException | RuntimeException | LinkageError failure) {
                LOG.warn("Skipping optional class {}", name, failure);
            }
        }
    }

    /** Optional pack policy. The client also works without Modpack Patches. */
    @SuppressWarnings("unchecked")
    private static boolean allowed(String key) {
        try {
            var loader = FabricLoader.getInstance();
            var policies = loader.getEntrypoints("hiveko:preload_policy_v1", Predicate.class);
            // Old Patches handles the flight list and has no way to communicate its performance opt-outs.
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
