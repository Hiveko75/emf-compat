package strm.touchnmotion.ride;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Aiming the cannon of Supplementaries' boat: where the hands go - onto the cannon's breech, one to
 * a side, going round with it as it is turned ({@link BoatRide} takes them off the paddles for it).
 *
 * <p>The native aiming mode is shared by TnM. Without its server channel, another player's recent
 * cannon rotation remains the fallback. Optional, by name.</p>
 */
public final class CannonAim {

    /** Blocks from the cannon's middle: back along the barrel to the breech, out to a side of it, and up. */
    private static final double BACK = 0.42, SIDE = 0.2, UP = 0.12;
    private static final AtomicBoolean FAILED = new AtomicBoolean();
    private static final class Controller {
        static final Method ACTIVE = strm.touchnmotion.compat.ModBinding.optional(() ->
                Class.forName("net.mehvahdjukaar.supplementaries.client.cannon.CannonController").getMethod("isActive"));
    }

    private static final Map<Boat, CannonMotion> TURNED = new WeakHashMap<>();

    private CannonAim() {
    }

    /** Native aiming mode, sampled even while first person hides the player's model. */
    public static boolean ownAiming(AbstractClientPlayer player) {
        if (FAILED.get() || !(player.getVehicle() instanceof Boat boat) || !CannonInBow.moved(boat)) return false;
        try {
            return Controller.ACTIVE != null && Boolean.TRUE.equals(Controller.ACTIVE.invoke(null));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException absent) {
            return false;
        }
    }

    /** The places of the right hand and the left on the breech of {@code boat}'s cannon, in the world; {@code null} when {@code player} is not aiming it. */
    public static Vec3[] grips(Boat boat, AbstractClientPlayer player, float partial, long now) {
        if (FAILED.get() || !CannonInBow.moved(boat)) return null;
        try {
            Object cannon = CannonMethods.CANNON.get(boat.getClass()).invoke(boat);
            if (cannon == null) return null;
            CannonMotion.Access access = CannonMotion.Access.TYPES.get(cannon.getClass());
            Vector3f facing = access.direction(cannon, partial);
            float yaw = (float) Math.toRadians(boat.getViewYRot(partial));
            boolean turning = TURNED.computeIfAbsent(boat, b -> new CannonMotion()).sample(facing, yaw, now);
            boolean aiming = player == Minecraft.getInstance().player ? ownAiming(player)
                    : strm.touchnmotion.net.Inputs.told(player) ? strm.touchnmotion.net.Inputs.details(player).cannonAim()
                    : turning;
            if (!aiming) return null;
            Vec3 at = (Vec3) access.origin(cannon, partial);
            return breechGrips(at, facing, yaw);
        } catch (Throwable t) {
            if (FAILED.compareAndSet(false, true)) {
                org.slf4j.LoggerFactory.getLogger("TouchNMotion").warn("[TouchNMotion] could not read a boat's cannon; the hands stay on the paddles", t);
            }
            return null;
        }
    }

    static Vec3[] breechGrips(Vec3 at, Vector3f facing, float yaw) {
        Vec3 along = new Vec3(facing.x, facing.y, facing.z);
        Vec3 flat = new Vec3(along.x, 0, along.z);
        // The barrel straight up has no side of its own: the boat's then.
        Vec3 ahead = flat.lengthSqr() > 1e-4 ? flat.normalize() : new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
        Vec3 breech = at.subtract(along.scale(BACK)).add(0, UP, 0);
        return new Vec3[]{breech.add(right.scale(SIDE)), breech.subtract(right.scale(SIDE))};
    }
}
