package strm.emfcompat.hackersandslashers.compat;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Hands the attack's turn of the torso to Touch'n Motion, when that addon is
 * installed - found once, by name, so neither addon needs the other to load.
 */
public final class BodyBridge {
    private static final class Holder {
        static final Method OFFER = resolve(Class::forName);
    }

    private BodyBridge() {
    }

    /** {@code true} if Touch'n Motion took the body and the feet on for this frame. */
    public static boolean offer(UUID uuid, float pitch, float yaw, float roll, boolean planted) {
        return invoke(Holder.OFFER, uuid, pitch, yaw, roll, planted);
    }

    static Method resolve(StanceAccess.Classes classes) {
        try {
            return classes.find("strm.touchnmotion.compat.CombatBody")
                    .getMethod("offer", UUID.class, float.class, float.class, float.class, boolean.class);
        } catch (Throwable absent) {
            return null;
        }
    }

    static boolean invoke(Method offer, UUID uuid, float pitch, float yaw, float roll, boolean planted) {
        if (offer == null) return false;
        try {
            return (Boolean) offer.invoke(null, uuid, pitch, yaw, roll, planted);
        } catch (Throwable t) {
            // Nothing may escape a render-time call (see HnSCompat).
            return false;
        }
    }
}
