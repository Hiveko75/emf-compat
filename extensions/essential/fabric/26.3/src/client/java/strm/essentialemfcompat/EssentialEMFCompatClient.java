package strm.essentialemfcompat;

import net.fabricmc.api.ClientModInitializer;
import strm.emfcompat.core.ConfigRegistry;
import strm.emfcompat.core.EMFCompatConfig;

public class EssentialEMFCompatClient implements ClientModInitializer {

    public static final String MOD_ID = "emf_compat_essential";

    public static final String KEY_COSMETICS = "essential.cosmetics";

    @Override
    public void onInitializeClient() {
        ConfigRegistry.section(MOD_ID, "Essential")
                .addBoolean(KEY_COSMETICS, "Cosmetics follow EMF", true,
                        "On", "Essential cosmetics move with the EMF-animated player model.",
                        "Off", "Essential places cosmetics on the vanilla pose, as without this addon.");
    }

    public static boolean cosmeticsFollowEmf() {
        return EMFCompatConfig.getBoolean(KEY_COSMETICS, true);
    }
}
