package strm.essentialemfcompat;

import net.fabricmc.api.ClientModInitializer;
import strm.emfcompat.core.ConfigRegistry;
import strm.emfcompat.core.EMFCompatConfig;

public class EssentialEMFCompatClient implements ClientModInitializer {

    public static final String MOD_ID = "emf_compat_essential";

    public static final String KEY_COSMETICS = "essential.cosmetics";
    public static final String KEY_METHOD = "essential.cosmetics.method";

    /** Essential's second pose setup runs, then the EMF pose is put back. */
    public static final double METHOD_RESTORE = 0;
    /** Essential's second pose setup is left out; the model still holds the EMF pose. */
    public static final double METHOD_SKIP = 1;

    @Override
    public void onInitializeClient() {
        EssentialMixins.add(); // if Essential was not in place yet at preLaunch
        ConfigRegistry.section(MOD_ID, "Essential")
                .group(ConfigRegistry.DEFAULT_GROUP, null)
                .addBoolean(KEY_COSMETICS, "Cosmetics follow EMF", true,
                        "On", "Essential cosmetics move with the EMF-animated player model.",
                        "Off", "Essential places cosmetics on the vanilla pose, as without this addon.")
                .addChoice(KEY_COSMETICS, KEY_METHOD, "Method",
                        new double[]{METHOD_RESTORE, METHOD_SKIP},
                        new String[]{"Restore pose", "Skip setup"},
                        METHOD_RESTORE,
                        "Restore pose: Essential sets the pose up again and the EMF pose is put back afterwards. "
                                + "Skip setup: Essential's extra pose setup is left out, which saves a little work; "
                                + "try Restore pose if emotes or cosmetics look wrong.");
    }

    public static boolean cosmeticsFollowEmf() {
        return EMFCompatConfig.getBoolean(KEY_COSMETICS, true);
    }

    public static boolean skipSetup() {
        return EMFCompatConfig.getNumber(KEY_METHOD, METHOD_RESTORE) == METHOD_SKIP;
    }
}
