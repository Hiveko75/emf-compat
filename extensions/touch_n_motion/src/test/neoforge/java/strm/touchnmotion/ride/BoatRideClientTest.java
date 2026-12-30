package strm.touchnmotion.ride;

import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.interaction.Candidate;
import strm.touchnmotion.interaction.InteractionContext;
import strm.touchnmotion.platform.ServerSide;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BoatRideClientTest extends ClientFixture {
    @Test
    void rowerSamplesBothPaddlesThenLetsGoWhenMovingToThePassengerSeat() {
        var boat = mock(Boat.class);
        var context = mock(InteractionContext.class);
        var out = new ArrayList<Candidate>();
        when(context.player()).thenReturn(player);
        when(context.now()).thenAnswer(call -> System.nanoTime());
        when(context.dt()).thenReturn(.1);
        when(context.frame()).thenReturn(IKFrame.capture(new Matrix4f(), Vec3.ZERO));
        when(player.getVehicle()).thenReturn(boat);
        when(boat.getFirstPassenger()).thenReturn(player);
        when(boat.getPosition(anyFloat())).thenReturn(Vec3.ZERO);
        try (var riders = mockStatic(Riders.class);
             var seats = mockStatic(BoatSeats.class);
             var server = mockStatic(ServerSide.class);
             var cannon = mockStatic(CannonAim.class)) {
            riders.when(() -> Riders.shoulder(anyFloat(), anyFloat(), anyFloat())).thenCallRealMethod();
            riders.when(() -> Riders.hold(eq(out), anyString(), any(Candidate.Timing.class),
                    any(IKFrame.class), any(Vec3.class), any(Vec3.class), anyFloat())).thenReturn(true);
            seats.when(() -> BoatSeats.riderAft(boat)).thenReturn(false);
            server.when(() -> ServerSide.isRaft(boat)).thenReturn(false);
            BoatRide.INSTANCE.collect(context, out);
            verify(context).decide("hold");
            when(boat.getPaddleState(0)).thenReturn(true);
            BoatRide.INSTANCE.collect(context, out);
            verify(context).decide("row");
            verify(boat, times(2)).getPaddleState(0);
            verify(boat, times(2)).getPaddleState(1);
            when(boat.getPaddleState(0)).thenReturn(false);
            when(boat.getPaddleState(1)).thenReturn(true);
            when(boat.getYRot()).thenReturn(180f);
            BoatRide.INSTANCE.collect(context, out);
            var grips = new Vec3[]{new Vec3(-.2, .4, -.35), new Vec3(.2, .4, -.35)};
            cannon.when(() -> CannonAim.grips(eq(boat), eq(player), anyFloat(), anyLong())).thenReturn(grips);
            for (int i = 0; i < 10; i++) BoatRide.INSTANCE.collect(context, out);
            verify(context, atLeastOnce()).decide("aim");
            assertNotNull(BoatRide.torsoHint(player.getUUID()));
            when(boat.getFirstPassenger()).thenReturn(null);
            BoatRide.INSTANCE.collect(context, out);
            verify(context).decide("passenger");
            assertNull(BoatRide.torsoHint(player.getUUID()));
            when(player.getVehicle()).thenReturn(null);
            BoatRide.INSTANCE.collect(context, out);
            verify(context).decide("off");
        }
    }
}
