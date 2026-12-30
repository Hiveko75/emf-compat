package strm.touchnmotion.interaction;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import strm.emfcompat.core.EMFCompatCore;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.blockuse.BlockUse;
import strm.touchnmotion.blockuse.BlockTarget;
import strm.touchnmotion.blockuse.create.TrainControls;
import strm.touchnmotion.buttonpress.ButtonPress;
import strm.touchnmotion.net.Inputs;
import strm.touchnmotion.buttonpress.aeronautics.HeavyThrottle;
import strm.touchnmotion.buttonpress.aeronautics.ThrottleLever;
import strm.touchnmotion.platform.Platform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BlockFlowTest extends ClientFixture {
    private static final BlockPos POS = new BlockPos(0, 0, -1);
    private final ArrayList<Candidate> offers = new ArrayList<>();
    private final Map<String, String> decisions = new HashMap<>();
    private final Map<String, ModelPart> parts = new HashMap<>();
    private IKFrame frame;
    private MockedStatic<Inputs> inputs;
    private MockedStatic<Visibility> visibility;
    private MockedStatic<Anchor> anchor;
    private MockedStatic<EMFCompatCore> core;
    private BlockState block;
    private BlockHitResult sight;
    private long now;

    @BeforeEach
    void faceControl() {
        frame = IKFrame.capture(new Matrix4f(), new Vec3(.5, .375, 0));
        core = mockStatic(EMFCompatCore.class);
        core.when(EMFCompatCore::isCompatEnabled).thenReturn(true);
        inputs = mockStatic(Inputs.class);
        visibility = mockStatic(Visibility.class);
        visibility.when(() -> Visibility.visible(eq(player), any(), any())).thenReturn(true);
        anchor = mockStatic(Anchor.class);
        anchor.when(() -> Anchor.velocity(player)).thenReturn(Vec3.ZERO);
        when(player.getPose()).thenReturn(Pose.STANDING);
        player.yBodyRot = 180;
        when(player.getItemInHand(any())).thenReturn(ItemStack.EMPTY);
        when(player.onGround()).thenReturn(true);
        when(player.position()).thenReturn(new Vec3(.5, 0, 0));
        when(player.getEyePosition()).thenReturn(new Vec3(.5, .5, 0));
        when(player.getViewVector(anyFloat())).thenReturn(new Vec3(0, 0, -1));
        when(player.getDeltaMovement()).thenReturn(Vec3.ZERO);
        when(player.getMainArm()).thenReturn(HumanoidArm.RIGHT);
        when(player.getMainHandItem()).thenReturn(ItemStack.EMPTY);
        when(player.getOffhandItem()).thenReturn(ItemStack.EMPTY);
        when(world.getBlockState(any(BlockPos.class))).thenAnswer(call ->
                POS.equals(call.getArgument(0)) ? block : Blocks.AIR.defaultBlockState());
        when(world.getPlayerByUUID(any())).thenReturn(player);
        sight = new BlockHitResult(Vec3.atCenterOf(POS), Direction.SOUTH, POS, false);
        inputs.when(() -> Inputs.sight(eq(player), anyDouble(), anyFloat())).thenAnswer(call -> sight);
        for (String name : List.of("body", "head", "hat", "right_arm", "left_arm", "right_leg", "left_leg")) {
            parts.put(name, new ModelPart(List.of(), Map.of()));
        }
        now = System.nanoTime();
    }

    @AfterEach
    void closeWorld() {
        if (core != null) core.close();
        if (anchor != null) anchor.close();
        if (inputs != null) inputs.close();
        if (visibility != null) visibility.close();
    }

    private String step(InteractionProvider provider, long millis) {
        offers.clear();
        decisions.clear();
        now += millis * 1_000_000L;
        var context = new InteractionContext(player, frame, now, .05, new HashMap<>(), decisions);
        context.enter(provider.id());
        provider.collect(context, offers);
        return decisions.get(provider.id());
    }

    @Test
    void noteChangeStartsOneTapThenReturnsToHoverAndReleases() {
        block = Blocks.NOTE_BLOCK.defaultBlockState();
        assertTrue(step(BlockUse.INSTANCE, 10).startsWith("hover"));
        assertEquals(1, offers.size());
        BlockUse.reachContact(player.getUUID(), parts::get);
        block = block.setValue(BlockStateProperties.NOTE, 4);
        platform.when(() -> Platform.swinging(player)).thenReturn(true);
        assertTrue(step(BlockUse.INSTANCE, 20).startsWith("tap"));
        assertTrue(step(BlockUse.INSTANCE, 20).startsWith("tap"));
        when(player.getPose()).thenReturn(Pose.CROUCHING);
        assertTrue(step(BlockUse.INSTANCE, 1500).startsWith("hover"));
        sight = null;
        assertEquals("none", step(BlockUse.INSTANCE, 20));
        assertTrue(offers.isEmpty());
    }

    @Test
    void tableSupportReleasesBrieflyBeforeForgettingTheTarget() {
        platform.when(() -> Platform.stacks(isNull())).thenReturn(new ItemStack[0]);
        var table = mock(dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlock.class);
        var definition = Blocks.STONE.getStateDefinition();
        when(table.getStateDefinition()).thenReturn(definition);
        block = mock(BlockState.class);
        when(block.getBlock()).thenReturn(table);
        var use = BlockUse.INSTANCE;
        assertTrue(step(use, 10).startsWith("hover"));
        assertEquals(2, offers.getFirst().aims().size());
        assertEquals(Candidate.Swing.QUIET, offers.getFirst().swing());
        sight = null;
        assertTrue(step(use, 30).startsWith("hover"));
        assertEquals(2, offers.getFirst().aims().size());
        assertEquals("none", step(use, 400));
        assertTrue(offers.isEmpty());
    }

    @Test
    void menuPositionSurvivesLookingAwayButDistanceStillMatters() {
        block = Blocks.CRAFTING_TABLE.defaultBlockState();
        inputs.when(() -> Inputs.menuPos(player)).thenReturn(POS);
        inputs.when(() -> Inputs.menu(player)).thenReturn(true);
        sight = null;
        assertTrue(step(BlockUse.INSTANCE, 10).startsWith("hover"));
        inputs.when(() -> Inputs.useHeld(player)).thenReturn(true);
        assertTrue(step(BlockUse.INSTANCE, 20).startsWith("hover"));
        when(player.getEyePosition()).thenReturn(new Vec3(0, 0, 9));
        assertEquals("none", step(BlockUse.INSTANCE, 20));
        assertTrue(offers.isEmpty());
    }

    private BlockTarget.Spot grip(float x, float z) {
        return new BlockTarget.Spot(frame.jointWorld(new Vector3f(x, 6, z)), Vec3.ZERO);
    }

    @Test
    void trainKeepsThePrimaryLeverWhenOnlyTheSecondGripIsTooFar() {
        try (var trains = mockStatic(TrainControls.class)) {
            var main = grip(-5, -8);
            var pair = new TrainControls.Grips(main, grip(5, -8));
            var far = new TrainControls.Grips(main, grip(5, -120));
            var lost = new TrainControls.Grips(grip(-5, -120), grip(5, -8));
            trains.when(() -> TrainControls.held(player)).thenReturn(pair, pair, far, lost);
            assertEquals("hover-R", step(BlockUse.INSTANCE, 10));
            assertEquals(2, offers.getFirst().aims().size());
            assertEquals("hover-R", step(BlockUse.INSTANCE, 10));
            assertEquals("main-only-R", step(BlockUse.INSTANCE, 10));
            assertEquals(1, offers.getFirst().aims().size());
            assertEquals("out-of-reach", step(BlockUse.INSTANCE, 10));
            assertTrue(offers.isEmpty());
        }
    }

    @Test
    void wallButtonTracksPowerAndReleasesWhenLookingAway() {
        block = Blocks.STONE_BUTTON.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        var buttons = ButtonPress.INSTANCE;
        assertTrue(step(buttons, 10).startsWith("hover"));
        block = block.setValue(BlockStateProperties.POWERED, true);
        assertTrue(step(buttons, 20).startsWith("press"));
        assertEquals(Candidate.Swing.HAND, offers.getFirst().swing());
        sight = null;
        step(buttons, 500);
        assertTrue(offers.isEmpty());
        when(player.getPose()).thenReturn(Pose.SWIMMING);
        assertEquals("off:pose", step(buttons, 20));
        when(player.getPose()).thenReturn(Pose.STANDING);
        anchor.when(() -> Anchor.speed(player)).thenReturn(1.0);
        assertEquals("off:moving", step(buttons, 20));
    }

    @Test
    void handFollowsTheDoorHingeAndIgnoresIronAndUpperHalves() {
        var door = strm.touchnmotion.doorhold.DoorHold.INSTANCE;
        frame = IKFrame.capture(new Matrix4f(), new Vec3(.5, .8, .25));
        block = Blocks.OAK_DOOR.defaultBlockState();
        String first = step(door, 10);
        assertEquals(1, offers.size());
        block = block.cycle(net.minecraft.world.level.block.DoorBlock.HINGE);
        String second = step(door, 10);
        assertEquals(1, offers.size());
        assertNotEquals(first, second);
        block = block.cycle(net.minecraft.world.level.block.DoorBlock.HALF);
        assertEquals("none", step(door, 10));
        block = Blocks.IRON_DOOR.defaultBlockState();
        assertEquals("none", step(door, 10));
        when(player.isPassenger()).thenReturn(true);
        assertEquals("off:state", step(door, 10));
    }

    @Test
    void floorButtonUsesTheFootWithoutReservingEitherArm() {
        block = Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ButtonBlock.FACE,
                        net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
        frame = IKFrame.capture(new Matrix4f(), new Vec3(.625, -1.375, -.25));
        when(player.getEyePosition()).thenReturn(new Vec3(.5, .15, 0));
        assertTrue(step(ButtonPress.INSTANCE, 10).startsWith("foot-"));
        assertTrue(offers.isEmpty());
        block = block.setValue(BlockStateProperties.POWERED, true);
        assertTrue(step(ButtonPress.INSTANCE, 20).startsWith("stamp-"));
        assertTrue(offers.isEmpty());
    }

    @Test
    void lookingAtATargetBeyondArmReachProducesNoContact() {
        block = Blocks.NOTE_BLOCK.defaultBlockState();
        frame = IKFrame.capture(new Matrix4f(), new Vec3(.5, .375, 4));
        assertEquals("out-of-reach", step(BlockUse.INSTANCE, 10));
        assertTrue(offers.isEmpty());
        anchor.when(() -> Anchor.speed(player)).thenReturn(2.0);
        assertEquals("none", step(BlockUse.INSTANCE, 20));
        when(player.isSleeping()).thenReturn(true);
        assertEquals("off:state", step(BlockUse.INSTANCE, 20));
    }

    @Test
    void leverRequiresDirectSightAndReleasesOnLossOfVisibility() {
        block = Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        var buttons = ButtonPress.INSTANCE;
        assertTrue(step(buttons, 10).startsWith("hover"));
        block = block.setValue(BlockStateProperties.POWERED, true);
        assertTrue(step(buttons, 10).startsWith("press"));
        visibility.when(() -> Visibility.visible(eq(player), any(), any())).thenReturn(false);
        step(buttons, 500);
        assertTrue(offers.isEmpty());
    }

    @Test
    void throttleFollowsTheSignalAndDropsAnUnreachableKnob() {
        block = Blocks.LEVER.defaultBlockState();
        var throttle = HeavyThrottle.INSTANCE;
        try (var lever = mockStatic(ThrottleLever.class)) {
            assertEquals("off:hold", step(throttle, 10));
            lever.when(ThrottleLever::heldPosition).thenReturn(POS);
            lever.when(() -> ThrottleLever.signal(world, POS)).thenReturn(1, 4, 5);
            var pair = new Vec3[]{grip(-4, -7).point(), grip(4, -7).point()};
            var moved = new Vec3[]{grip(4, -9).point(), grip(-4, -9).point()};
            var far = new Vec3[]{grip(4, -64).point(), grip(-4, -64).point()};
            lever.when(() -> ThrottleLever.grips(world, POS)).thenReturn(pair, moved, far);
            step(throttle, 10);
            assertFalse(offers.isEmpty());
            step(throttle, 10);
            assertFalse(offers.isEmpty());
            assertEquals("off:reach", step(throttle, 10));
            assertTrue(offers.isEmpty());
            when(player.isUsingItem()).thenReturn(true);
            assertEquals("off:hold", step(throttle, 10));
        }
    }
}
