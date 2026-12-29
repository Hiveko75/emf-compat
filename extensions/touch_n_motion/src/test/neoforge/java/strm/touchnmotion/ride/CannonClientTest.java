package strm.touchnmotion.ride;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.net.HandsDetails;
import strm.touchnmotion.net.Inputs;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CannonClientTest extends ClientFixture {
    public interface Armed {
        Object getInternalCannon();
    }

    public static final class Barrel {
        Vector3f facing = new Vector3f(0, 0, 1);
        public Vec3 getGlobalPosition(float partial) { return new Vec3(1, 2, 3); }
        public Vector3f getGlobalFacing(float partial) { return facing; }
    }

    @Test
    void remoteInputTakesPriorityAndBoatMotionAloneDoesNotGrabTheCannon() {
        var boat = mock(Boat.class, withSettings().extraInterfaces(Armed.class));
        var remote = mock(AbstractClientPlayer.class);
        var barrel = new Barrel();
        assertFalse(CannonAim.ownAiming(player));
        when(player.getVehicle()).thenReturn(boat);
        try (var bow = mockStatic(CannonInBow.class); var input = mockStatic(Inputs.class)) {
            assertFalse(CannonAim.ownAiming(player));
            assertNull(CannonAim.grips(boat, player, 0, 0));
            bow.when(() -> CannonInBow.moved(boat)).thenReturn(true);
            assertNull(CannonAim.grips(boat, player, 0, 0));
            when(((Armed) boat).getInternalCannon()).thenReturn(barrel);
            assertNull(CannonAim.grips(boat, player, 0, 0));
            assertNull(CannonAim.grips(boat, remote, 0, 1));
            barrel.facing = new Vector3f(1, 0, 0);
            assertNotNull(CannonAim.grips(boat, remote, 0, 2));
            input.when(() -> Inputs.told(remote)).thenReturn(true);
            input.when(() -> Inputs.details(remote)).thenReturn(HandsDetails.NONE);
            assertNull(CannonAim.grips(boat, remote, 0, 3));
            input.when(() -> Inputs.details(remote)).thenReturn(new HandsDetails(null, 0, null, -1, true));
            var grips = CannonAim.grips(boat, remote, 0, 4);
            assertNotNull(grips);
            assertEquals(2, grips.length);
            assertEquals(.4, grips[0].distanceTo(grips[1]), 1e-6);
        }
    }
}
