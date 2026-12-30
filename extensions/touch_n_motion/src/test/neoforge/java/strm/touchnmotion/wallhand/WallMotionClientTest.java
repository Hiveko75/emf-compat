package strm.touchnmotion.wallhand;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import strm.emfcompat.core.EMFCompatConfig;
import strm.emfcompat.core.EMFCompatCore;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.compat.BodyClaims;
import strm.touchnmotion.compat.ParCoolActivity;
import strm.touchnmotion.create.ejector.EjectorLaunch;
import strm.touchnmotion.interaction.*;
import strm.touchnmotion.platform.Platform;
import strm.touchnmotion.torso.Stride;
import strm.touchnmotion.torso.TorsoLean;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WallMotionClientTest extends ClientFixture {
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
    private final Map<String, ModelPart> parts = new HashMap<>();
    private MockedStatic<Anchor> anchor;
    private MockedStatic<EMFCompatCore> core;
    private MockedStatic<FrameClock> clock;

    @BeforeEach
    void faceForward() {
        core = mockStatic(EMFCompatCore.class);
        core.when(EMFCompatCore::isCompatEnabled).thenReturn(true);
        anchor = mockStatic(Anchor.class);
        anchor.when(() -> Anchor.velocity(player)).thenReturn(Vec3.ZERO);
        anchor.when(() -> Anchor.space(player)).thenReturn(SubLevels.WORLD);
        clock = mockStatic(FrameClock.class);
        clock.when(FrameClock::current).thenReturn(1f, 2f, 3f, 4f);
        when(player.position()).thenReturn(Vec3.ZERO);
        when(player.getPosition(anyFloat())).thenReturn(Vec3.ZERO);
        when(player.onGround()).thenReturn(true);
        when(player.getPose()).thenReturn(Pose.STANDING);
        when(player.blockPosition()).thenReturn(BlockPos.ZERO);
        when(world.getBlockState(any())).thenReturn(Blocks.AIR.defaultBlockState());
        when(world.getBlockCollisions(eq(player), any())).thenReturn(List.of(Shapes.block()));
        for (String name : List.of("body", "head", "hat", "right_arm", "left_arm", "right_leg", "left_leg")) {
            parts.put(name, new ModelPart(List.of(), Map.of()));
        }
        parts.get("right_leg").setPos(-2, 12, 0);
        parts.get("left_leg").setPos(2, 12, 0);
    }

    @AfterEach
    void finishFrame() {
        if (clock != null) clock.close();
        if (anchor != null) anchor.close();
        if (core != null) core.close();
    }

    private TorsoLean.Hint corridor(double right, double left) {
        UUID id = UUID.randomUUID();
        when(player.getUUID()).thenReturn(id);
        try (var walls = mockStatic(WallSurface.class);
             var parkour = mockStatic(ParCoolActivity.class);
             var claims = mockStatic(BodyClaims.class)) {
            walls.when(() -> WallSurface.clip(eq(player), any(), any(), anyList())).thenAnswer(call -> {
                Vec3 from = call.getArgument(1);
                Vec3 to = call.getArgument(2);
                Vec3 side = to.subtract(from).normalize();
                double width = side.x < 0 ? right : left;
                return new WallSurface.Hit(from.add(side.scale(width)), side.scale(-1), SubLevels.WORLD, BlockPos.ZERO);
            });
            WallSqueeze.modelPose(player, frame);
            return WallSqueeze.torsoHint(id);
        }
    }

    @Test
    void oneWallShiftsTheBodyButTwoRequireTurning() {
        assertNull(corridor(.75, .75));
        assertTrue(corridor(.42, .75).shift() > 0);
        assertTrue(corridor(.75, .42).shift() < 0);
        when(player.getPose()).thenReturn(Pose.CROUCHING);
        var turn = corridor(.25, .25);
        assertNotEquals(0f, turn.yaw());
        assertEquals(0f, turn.shift());
        when(player.isSleeping()).thenReturn(true);
        assertNull(corridor(.25, .25));
        when(player.isSleeping()).thenReturn(false);
        when(player.isPassenger()).thenReturn(true);
        assertNull(corridor(.25, .25));
    }

    @Test
    void wallStepRequiresSupportAndDoesNotStackOnWalking() {
        var stance = new WallStance();
        stance.turn = 1;
        try (var floor = mockStatic(Stride.class)) {
            floor.when(() -> Stride.level(eq(player), eq(frame), any(), any(), any(),
                    anyDouble(), anyDouble(), anyDouble())).thenReturn(true);
            floor.when(() -> Stride.hips(any(ModelPart[].class))).thenCallRealMethod();
            floor.when(() -> Stride.hips(any(ModelPart.class), any(ModelPart.class))).thenCallRealMethod();
            stance.apply(player, frame, parts::get, 1, .5f, true);
            assertEquals(0, stance.stride.stepping);
            anchor.when(() -> Anchor.velocity(player)).thenReturn(new Vec3(.1, 0, 0));
            stance.apply(player, frame, parts::get, 1, .5f, true);
            assertEquals(-1, stance.stride.stepping);
            stance.reset();
            stance.apply(player, frame, parts::get, 0, 0, false);
            assertEquals(0f, stance.turn);
        }
    }

    @Test
    void timedFenceContactStopsWhenUsingAnItem() {
        var context = mock(InteractionContext.class);
        when(context.frame()).thenReturn(frame);
        when(context.player()).thenReturn(player);
        when(context.dt()).thenReturn(.1);
        when(context.now()).thenReturn(1_000_000_000L, 1_200_000_000L, 2_000_000_000L, 3_000_000_000L);
        when(player.getViewVector(anyFloat())).thenReturn(new Vec3(0, 0, 1));
        platform.when(() -> Platform.nearest(anyDouble(), anyDouble())).thenReturn(Direction.SOUTH);
        var offers = new ArrayList<Candidate>();
        var fence = FenceLean.INSTANCE;
        fence.collect(context, offers);
        verify(context).decide("none");
        when(world.getBlockState(any())).thenReturn(Blocks.OAK_FENCE.defaultBlockState());
        fence.collect(context, offers);
        verify(context).decide("resting");
        fence.collect(context, offers);
        verify(context).decide("no-place");
        when(player.isUsingItem()).thenReturn(true);
        fence.collect(context, offers);
        verify(context).decide("off:moving");
        assertTrue(offers.isEmpty());
    }

    @Test
    void noEjectorMeansNoBraceOnGroundOrInFlight() {
        EjectorLaunch.modelPose(player);
        assertFalse(EjectorLaunch.wantsCrouch(player));
        when(player.getUUID()).thenReturn(UUID.randomUUID());
        when(player.isFallFlying()).thenReturn(true);
        EjectorLaunch.modelPose(player);
        assertFalse(EjectorLaunch.wantsCrouch(player));
    }

    @Test
    void headTrackingCarriesTheTorsoAcrossACompleteAndAPartialModel() {
        try (var runtime = mockStatic(InteractionRuntime.class)) {
            var id = player.getUUID();
            runtime.when(() -> InteractionRuntime.aim(id, Effector.HEAD)).thenReturn(new float[]{.4f, .8f, 1});
            TorsoLean.modelPose(player);
            assertNotEquals(0f, TorsoLean.lean(id)[0]);
            TorsoLean.apply(id, parts::get);
            assertNotEquals(0f, parts.get("body").xRot);
            parts.remove("right_leg");
            parts.remove("hat");
            settings.when(() -> EMFCompatConfig.getBoolean(WallSqueeze.KEY_TRACE, false)).thenReturn(true);
            TorsoLean.apply(id, parts::get);
            assertTrue(Float.isFinite(parts.get("head").y));
        }
    }
}
