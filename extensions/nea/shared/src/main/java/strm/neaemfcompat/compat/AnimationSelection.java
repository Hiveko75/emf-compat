package strm.neaemfcompat.compat;

import dev.tr7zw.notenoughanimations.animations.fullbody.BurningAnimation;
import dev.tr7zw.notenoughanimations.animations.fullbody.FreezingAnimation;
import dev.tr7zw.notenoughanimations.animations.hands.NarutoRunningAnimation;
import dev.tr7zw.notenoughanimations.api.BasicAnimation;
import dev.tr7zw.notenoughanimations.versionless.NEABaseMod;
import dev.tr7zw.notenoughanimations.versionless.animations.BodyPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import strm.emfcompat.core.ActiveParts;

import java.util.function.Predicate;

/** Parts controlled by NEA after the version-specific first-person checks. */
public final class AnimationSelection {
    private AnimationSelection() {}

    @Nullable
    public static ActiveParts forPlayer(AbstractClientPlayer player, BasicAnimation[] animations,
                                        Class<? extends Entity> horseType) {
        boolean left = EMFCompat.shouldPauseForAnimation(animations[BodyPart.LEFT_ARM.ordinal()]);
        boolean right = EMFCompat.shouldPauseForAnimation(animations[BodyPart.RIGHT_ARM.ordinal()]);
        boolean riding = NEABaseMod.config.enableHorseLegAnimation && horseType.isInstance(player.getVehicle());
        return select(left, right, riding, player.isSprinting(), animations, AnimationSelection::keepsSprintPose);
    }

    private static boolean keepsSprintPose(BasicAnimation animation) {
        return animation instanceof BurningAnimation || animation instanceof FreezingAnimation
                || animation instanceof NarutoRunningAnimation;
    }

    /** Horse legs take priority. Otherwise a sprint exception on any part can retain active arms. */
    @Nullable
    static <T> ActiveParts select(boolean left, boolean right, boolean riding, boolean sprinting,
                                  T[] animations, Predicate<T> keepsPose) {
        if (riding) return new ActiveParts(left, right, true, true);
        if (!left && !right) return null;
        if (sprinting && !anyMatch(animations, keepsPose)) return null;
        return new ActiveParts(left, right);
    }

    private static <T> boolean anyMatch(T[] animations, Predicate<T> keepsPose) {
        for (T animation : animations) {
            if (keepsPose.test(animation)) return true;
        }
        return false;
    }
}
