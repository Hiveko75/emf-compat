package strm.touchnmotion.interaction;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import strm.emfcompat.core.EMFCompatCore;
import strm.emfcompat.core.ik.IKFrame;
import strm.emfcompat.core.ik.Skeleton;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.wallhand.WallSurface;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static strm.touchnmotion.interaction.Effector.LEFT_ARM;
import static strm.touchnmotion.interaction.Effector.RIGHT_ARM;

class HandContactsClientTest extends ClientFixture {
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
    private final ModelPart arm = new ModelPart(List.of(), Map.of());
    private final float[] base = {.1f, -.2f, .3f};
    private final Map<Effector, float[]> original = Map.of(RIGHT_ARM, base);
    private MockedStatic<InteractionRuntime> runtime;
    private MockedStatic<EMFCompatCore> core;
    private UUID id;

    @BeforeEach
    void enableContacts() {
        id = player.getUUID();
        runtime = mockStatic(InteractionRuntime.class);
        runtime.when(() -> InteractionRuntime.frame(id)).thenReturn(frame);
        runtime.when(() -> InteractionRuntime.weight(eq(id), eq(RIGHT_ARM), anyString())).thenReturn(.7f);
        core = mockStatic(EMFCompatCore.class);
        core.when(EMFCompatCore::isCompatEnabled).thenReturn(true);
    }

    @AfterEach
    void closeContacts() {
        if (core != null) core.close();
        if (runtime != null) runtime.close();
        EntityStates.clearAll();
    }

    private InteractionContext context() {
        return new InteractionContext(player, frame, System.nanoTime(), .05, new HashMap<>(), new HashMap<>());
    }

    private float[] rotation() {
        return new float[]{arm.xRot, arm.yRot, arm.zRot};
    }

    @Test
    void lateGripAppliesTheOriginalPoseWeightOnceAndHonoursRelease() {
        var point = new Vector3f(2, 4, -7);
        var target = new HandContacts.Target() {
            @Override public Vec3 world() { return frame.jointWorld(point); }
            @Override public HandContacts.Pass pass() { return HandContacts.Pass.LATE; }
            @Override public HandContacts.Rotation rotation() { return HandContacts.Rotation.AXIS; }
        };
        HandContacts.remember(context(), "wheel", RIGHT_ARM, target);
        HandContacts.apply(id, name -> arm, original, true);
        HandContacts.applyLate(id, "other", name -> arm, original, true);
        assertArrayEquals(new float[3], rotation());
        HandContacts.applyLate(id, "wheel", name -> arm, original, true);
        var expected = ContactAim.palmRotation(base, 2, 4, -7, .7f);
        assertArrayEquals(expected, rotation(), 1e-5f);
        HandContacts.applyLate(id, "wheel", name -> arm, original, false);
        assertArrayEquals(expected, rotation(), 1e-5f);
        runtime.when(() -> InteractionRuntime.releasing(id, RIGHT_ARM, "wheel")).thenReturn(true);
        arm.xRot = 2;
        HandContacts.applyLate(id, "wheel", name -> arm, original, false);
        assertEquals(2f, arm.xRot);
    }

    @Test
    void firstPersonOrMissingModelPartsLeaveTheArmAlone() {
        var pos = frame.jointWorld(new Vector3f(1, 3, 5));
        HandContacts.remember(context(), "Furniture", RIGHT_ARM, pos);
        core.when(() -> EMFCompatCore.isLocalPlayerInFirstPerson(id)).thenReturn(true);
        HandContacts.apply(id, name -> arm, original, true);
        assertArrayEquals(new float[3], rotation());
        core.when(() -> EMFCompatCore.isLocalPlayerInFirstPerson(id)).thenReturn(false);
        HandContacts.apply(id, name -> null, original, true);
        HandContacts.apply(id, name -> arm, Map.of(), true);
        assertArrayEquals(new float[3], rotation());
        HandContacts.apply(id, name -> arm, original, true);
        assertArrayEquals(ContactAim.rotation(base, 1, 3, 5, .7f), rotation(), 1e-5f);
        HandContacts.forget(context(), "Furniture", RIGHT_ARM);
        assertTrue(HandContacts.snapshot(id).isEmpty());
    }

    @Test
    void movingHandleIsNotSampledAgainAfterSelection() {
        var reads = new AtomicInteger();
        var pos = frame.jointWorld(new Vector3f(1, 2, -4));
        try (var body = mockStatic(Body.class, CALLS_REAL_METHODS)) {
            body.when(() -> Body.planted(player)).thenReturn(true);
            runtime.when(() -> InteractionRuntime.weight(id, LEFT_ARM, "DoorHold")).thenReturn(.4f);
            HandContacts.remember(context(), "DoorHold", RIGHT_ARM,
                    () -> reads.incrementAndGet() == 1 ? pos : null);
            HandContacts.remember(context(), "DoorHold", LEFT_ARM, pos);
            HandContacts.remember(context(), "WallHand", RIGHT_ARM, pos);
            HandContacts.reach(id, name -> null);
            assertEquals(1, reads.get());
            HandContacts.forget(context(), "DoorHold", LEFT_ARM);
            HandContacts.reach(id, name -> null);
            assertEquals(2, reads.get());
            body.when(() -> Body.planted(player)).thenReturn(false);
            HandContacts.reach(id, name -> null);
            assertEquals(2, reads.get());
        }
    }

    @Test
    void wallFitNeedsTheSameFaceAtTheProjectedPalm() {
        var pos = frame.jointWorld(new Vector3f(1, 2, -4));
        var normal = new Vec3(0, 0, 1);
        try (var wall = mockStatic(WallSurface.class)) {
            wall.when(() -> WallSurface.clip(eq(player), any(), any(), anyList())).thenAnswer(call -> {
                Vec3 middle = call.<Vec3>getArgument(1).lerp(call.getArgument(2), .5);
                return new WallSurface.Hit(middle, normal, SubLevels.WORLD, BlockPos.ZERO);
            });
            HandContacts.remember(context(), "WallHand", RIGHT_ARM, pos, SubLevels.WORLD, normal);
            HandContacts.apply(id, name -> arm, original, true);
            var drawn = HandContacts.snapshot(id).get("WallHand:RIGHT_ARM");
            assertEquals(Skeleton.ARM_TO_PALM, new Vector3f(drawn[0], drawn[1], drawn[2]).length(), 1e-4);
            assertEquals(-4, drawn[2], 1e-4);
            HandContacts.forget(context(), "WallHand", RIGHT_ARM);
            wall.reset();
            HandContacts.remember(context(), "WallHand", RIGHT_ARM, pos, SubLevels.WORLD, normal);
            HandContacts.apply(id, name -> arm, original, true);
            assertEquals(2, HandContacts.snapshot(id).get("WallHand:RIGHT_ARM")[1], 1e-4);
        }
    }

    @Test
    void distantCanopyKeepsTheOriginalPointAndRollOnlyAimsNeedNoBase() {
        var pos = frame.jointWorld(new Vector3f(2, 3, -5));
        HandContacts.rememberPlant(context(), RIGHT_ARM, pos, new AABB(10, 10, 10, 11, 11, 11));
        HandContacts.apply(id, name -> arm, original, true);
        assertArrayEquals(ContactAim.rotation(base, 2, 3, -5, .7f), rotation(), 1e-5f);
        HandContacts.forget(context(), "PlantReach", RIGHT_ARM);
        HandContacts.remember(context(), "HeavyThrottle", RIGHT_ARM, pos);
        arm.setRotation(0, 0, .4f);
        HandContacts.apply(id, name -> arm, Map.of(), true);
        assertTrue(Float.isFinite(arm.xRot) && Math.abs(arm.xRot) > 0);
        assertEquals(.4f, arm.zRot);
    }
}
