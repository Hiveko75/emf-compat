package strm.emfcompat.supplementaries.compat;

import net.mehvahdjukaar.supplementaries.common.items.BubbleBlowerItem;
import net.mehvahdjukaar.supplementaries.common.items.FluteItem;
import net.mehvahdjukaar.supplementaries.common.items.SlingshotItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.model.HumanoidModel;
import strm.emfcompat.core.PoseManager;
import strm.emfcompat.core.PoseSnapshot;
import org.joml.Vector3f;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class SupplementariesCompat {

    private SupplementariesCompat() {
    }

    public static boolean isUsingSupplementariesItem(LivingEntity entity) {
        if (entity == null) return false;
        ItemStack useItem = entity.getUseItem();
        if (useItem.isEmpty()) return false;
        Item item = useItem.getItem();
        return item instanceof FluteItem
                || item instanceof SlingshotItem
                || item instanceof BubbleBlowerItem;
    }

    /** A bubble blower only animates the hand holding it. Keep the opposite EMF pose. */
    public static void capture(LivingEntity player, String source, HumanoidModel<?> model, Vector3f bodyBase) {
        boolean single = player.getUseItem().getItem() instanceof BubbleBlowerItem;
        HumanoidArm used = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        PoseManager.savePoses(player.getUUID(), source,
                !single || used == HumanoidArm.LEFT ? new PoseSnapshot(model.leftArm) : null,
                !single || used == HumanoidArm.RIGHT ? new PoseSnapshot(model.rightArm) : null,
                null, bodyBase);
    }
}
