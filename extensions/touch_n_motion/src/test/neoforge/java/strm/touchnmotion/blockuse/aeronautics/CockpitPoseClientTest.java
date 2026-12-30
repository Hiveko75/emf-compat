package strm.touchnmotion.blockuse.aeronautics;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.EMFCompatCore;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.blockuse.BlockTarget;
import strm.touchnmotion.interaction.*;
import strm.touchnmotion.net.Inputs;
import strm.touchnmotion.seat.HeadLook;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CockpitPoseClientTest extends ClientFixture {
    private static final BlockPos HUB = new BlockPos(0, 0, -1);
    private final BlockTarget wheel = mock(BlockTarget.class);
    private final CockpitControl lever = mock(CockpitControl.class);
    private final CockpitControls cockpit = new CockpitControls(wheel, List.of(lever));
    private final InteractionContext context = mock(InteractionContext.class);
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
    private final ArrayList<Candidate> offers = new ArrayList<>();
    private final Entity seat = mock(Entity.class);

    @BeforeEach
    void mount() {
        client.player = null;
        when(context.frame()).thenReturn(frame);
        when(context.dt()).thenReturn(.1);
        when(context.now()).thenAnswer(call -> System.nanoTime());
        when(context.player()).thenReturn(player);
        when(player.getVehicle()).thenReturn(seat);
        when(player.getMainArm()).thenReturn(HumanoidArm.RIGHT);
        when(seat.getUUID()).thenReturn(UUID.randomUUID());
        when(seat.getPosition(1)).thenReturn(Vec3.ZERO);
        when(world.getBlockState(any())).thenReturn(Blocks.STONE.defaultBlockState());
        when(wheel.matches(any())).thenReturn(true);
        when(wheel.swayCentre(any(), any(), any())).thenReturn(new Vec3(0, .3, -.5));
        when(wheel.hover(any(), any(), any(), any())).thenReturn(new BlockTarget.Spot(new Vec3(-.3, .25, -.5), Vec3.ZERO));
        when(wheel.supportHand(any(), any(), any())).thenReturn(new BlockTarget.Spot(new Vec3(.3, .25, -.5), Vec3.ZERO));
        when(lever.name()).thenReturn("switch");
        when(lever.spot(any(), any(), any(), anyInt(), anyBoolean())).thenReturn(new Vec3(.5, .25, -.5));
    }

    private void collect() {
        offers.clear();
        try (var inputs = mockStatic(Inputs.class); var head = mockStatic(HeadLook.class)) {
            var hit = new BlockHitResult(Vec3.atCenterOf(HUB), Direction.UP, HUB, false);
            inputs.when(() -> Inputs.sight(eq(player), anyDouble(), anyFloat())).thenReturn(hit);
            head.when(() -> HeadLook.against(frame, player)).thenReturn(new float[]{.2f, .1f});
            cockpit.collect(context, offers);
        }
    }

    @Test
    void losingTheRimOrMovingOutOfReachReleasesBothHands() {
        when(wheel.supportHand(any(), any(), any())).thenReturn(null);
        collect();
        verify(context).decide("none:rim");
        assertTrue(offers.isEmpty());
        when(seat.getPosition(1)).thenReturn(new Vec3(0, 0, 5));
        collect();
        verify(context).decide("off:wheel-range");
        when(wheel.matches(any())).thenReturn(false);
        collect();
        verify(context).decide("none:wheel");
        assertTrue(offers.isEmpty());
    }

    @Test
    void heldControlTransfersOneHandAndTheOtherStaysOnTheWheel() {
        collect();
        verify(context).decide("wheel");
        assertEquals(2, offers.getFirst().aims().size());
        when(lever.held(player)).thenReturn(HUB.east());
        for (int i = 0; i < 6; i++) {
            collect();
            assertEquals(2, offers.getFirst().aims().size());
        }
        verify(context, atLeastOnce()).decide(startsWith("switch-"));
        verify(lever, atLeastOnce()).lean(any(), anyInt(), anyFloat(), anyFloat());
        when(player.getVehicle()).thenReturn(null);
        collect();
        assertTrue(offers.isEmpty());
        verify(context).decide("off:seat");
    }

    @Test
    void seatedPoseAnchorsBothLegsAndReachesBothGrips() {
        var parts = new HashMap<String, ModelPart>();
        for (String name : List.of("body", "head", "hat", "right_arm", "left_arm", "right_leg", "left_leg")) {
            parts.put(name, new ModelPart(List.of(), java.util.Map.of()));
        }
        parts.get("body").yRot = .4f;
        parts.get("right_arm").setPos(-5, 2, 0);
        parts.get("left_arm").setPos(5, 2, 0);
        parts.get("right_leg").setPos(-2, 12, 0);
        parts.get("left_leg").setPos(2, 12, 0);
        var id = player.getUUID();
        try (var core = mockStatic(EMFCompatCore.class);
             var runtime = mockStatic(InteractionRuntime.class);
             var clocks = mockConstruction(FrameClock.class, (c, data) -> when(c.tick()).thenReturn(.05))) {
            core.when(EMFCompatCore::isCompatEnabled).thenReturn(true);
            runtime.when(() -> InteractionRuntime.weight(eq(id), any(), anyString())).thenReturn(1f);
            collect();
            assertTrue(CockpitControls.active(id));
            CockpitControls.apply(id, parts::get);
            assertEquals(-Math.PI / 2, parts.get("right_leg").xRot, .001);
            assertEquals(-Math.PI / 2, parts.get("left_leg").xRot, .001);
            assertTrue(Float.isFinite(parts.get("head").yRot));
            assertNotEquals(0f, parts.get("right_arm").xRot);
            parts.remove("left_leg");
            CockpitControls.apply(id, parts::get);
            assertEquals(-Math.PI / 2, parts.get("right_leg").xRot, .001);
        }
    }
}
