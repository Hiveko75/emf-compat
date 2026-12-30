package strm.touchnmotion.blockuse;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.interaction.Anchor;
import strm.touchnmotion.interaction.FrameClock;
import strm.touchnmotion.torso.BraceSteps;
import strm.touchnmotion.torso.Stride;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupportPoseClientTest extends ClientFixture {
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
    private final Map<String, ModelPart> parts = new HashMap<>();
    private MockedConstruction<FrameClock> clocks;
    private MockedStatic<Anchor> anchor;

    @BeforeEach
    void plant() {
        clocks = mockConstruction(FrameClock.class, (clock, ignored) -> when(clock.tick()).thenReturn(.1));
        anchor = mockStatic(Anchor.class);
        anchor.when(() -> Anchor.velocity(player)).thenReturn(Vec3.ZERO);
        when(player.onGround()).thenReturn(true);
        for (String name : List.of("body", "head", "hat", "right_arm", "left_arm", "right_leg", "left_leg")) {
            parts.put(name, new ModelPart(List.of(), Map.of()));
        }
        parts.get("right_arm").setPos(-5, 2, 0);
        parts.get("left_arm").setPos(5, 2, 0);
        parts.get("right_leg").setPos(-2, 12, 0);
        parts.get("left_leg").setPos(2, 12, 0);
    }

    @AfterEach
    void release() {
        if (anchor != null) anchor.close();
        if (clocks != null) clocks.close();
    }

    @Test
    void tableSupportMirrorsTheTargetsAndClearsWhenOwnershipEnds() {
        var state = new TableSupport.State();
        var tool = new Vector3f(-5, 9, -8);
        var other = new Vector3f(5, 9, -8);
        state.supportGap = 0;
        TableSupport.apply(state, parts::get, player, true, true, tool, other, 1, 0);
        assertArrayEquals(new float[]{-5, 9, -8}, (float[]) state.snapshot.get("rightTarget"));
        assertTrue((float) state.snapshot.get("maxSoleDriftPixels") < .01f);
        TableSupport.apply(state, parts::get, player, true, false, other, tool, 1, 1);
        assertArrayEquals(new float[]{5, 9, -8}, (float[]) state.snapshot.get("leftTarget"));
        assertEquals(false, state.snapshot.get("mainRight"));
        TableSupport.apply(state, parts::get, player, false, false, other, tool, 0, 0);
        assertTrue(state.snapshot.isEmpty());
        assertEquals(0f, state.turn.angle());
        parts.remove("left_arm");
        TableSupport.apply(state, parts::get, player, true, true, tool, other, 1, 0);
        assertTrue(state.snapshot.isEmpty());
    }

    @Test
    void crankRechecksTheLandingBeforeLiftingAndClearsLoadInTheAir() {
        var state = new CrankStance.State();
        assertEquals(0f, CrankStance.apply(state, parts::get, 1));
        CrankStance.observe(state, player, frame, 350f);
        CrankStance.observe(state, player, frame, 30f);
        assertEquals(1, state.direction);
        assertTrue(state.turning);
        try (var floor = mockStatic(Stride.class)) {
            floor.when(() -> Stride.level(eq(player), eq(frame), any(), any(), any())).thenReturn(true, false);
            assertTrue(CrankStance.apply(state, parts::get, 1) > 0);
            assertEquals(-1, state.stride.stepping);
            assertEquals(new Vector3f(), state.stride.feet[0]);
            floor.when(() -> Stride.level(eq(player), eq(frame), any(), any(), any())).thenReturn(true);
            CrankStance.apply(state, parts::get, 1);
            assertEquals(0, state.stride.stepping);
            when(player.onGround()).thenReturn(false);
            CrankStance.observe(state, player, frame, null);
            assertEquals(0f, CrankStance.apply(state, parts::get, 1));
            assertEquals(-1, state.stride.stepping);
        }
    }

    @Test
    void braceCancelsFootTravelWhenTheFloorDisappears() {
        var state = new BraceSteps.State();
        var right = new Vector3f(-2, 0, 1);
        var left = new Vector3f(2, 0, -1);
        try (var floor = mockStatic(Stride.class)) {
            floor.when(() -> Stride.level(eq(player), eq(frame), any(), any(), any())).thenReturn(true);
            BraceSteps.apply(state, player, frame, parts::get, right, left, 1, 0, null, "brace");
            assertTrue(state.swing() > 0);
            floor.when(() -> Stride.level(eq(player), eq(frame), any(), any(), any())).thenReturn(false);
            BraceSteps.apply(state, player, frame, parts::get, right, left, 1, 0, null, "brace");
            assertEquals(0f, state.swing());
            assertTrue(state.resting());
            state.place(right, left);
            when(player.onGround()).thenReturn(false);
            BraceSteps.apply(state, player, frame, parts::get, right, left, 0, .4f, null, "brace");
            assertEquals(0f, state.swing());
        }
    }
}
