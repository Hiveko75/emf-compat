package strm.emfcompat.parcool.compat;

import net.minecraft.world.entity.player.Player;


/**
 * Whether the player's hands are carrying something that is not an item — a Carry On block or a
 * Barehanded structure.
 *
 * <p>Read by reflection rather than through those addons' own modules: this module cannot depend on
 * either of them, and the check is needed in game logic, not in a render pass, so the render-side
 * pose registry the core keeps is no use here. Both lookups are resolved once and never throw:
 * anything unexpected means "hands free", which leaves ParCool behaving exactly as it does today.</p>
 */
public final class ParCoolHandsFull {

    private static final String CARRY_ON_MANAGER = "tschipp.carryon.common.carry.CarryOnDataManager";
    private static final String BAREHANDED_API = "dev.juaanp.barehanded.api.BarehandedAPI";

    private static final class Holder {
        static final CarryAccess API = new CarryAccess(Player.class,
                () -> Class.forName(CARRY_ON_MANAGER), () -> Class.forName(BAREHANDED_API));
    }

    private ParCoolHandsFull() {
    }

    /** True while the player is holding a block or a structure in both hands. */
    public static boolean handsFull(Player player) {
        return Holder.API.handsFull(player);
    }
}
