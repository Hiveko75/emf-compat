package strm.touchnmotion.transport;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.EMFCompatConfig;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.interaction.Candidate;
import strm.touchnmotion.interaction.HandContacts;
import strm.touchnmotion.interaction.InteractionContext;
import strm.touchnmotion.interaction.SubLevels;
import strm.touchnmotion.transport.aeronautics.AeronauticRopes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeckMotionClientTest extends ClientFixture {
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
    private final SubLevels.Space space = mock(SubLevels.Space.class, CALLS_REAL_METHODS);
    private final SupportSearch.Deck deck = new SupportSearch.Deck(space, Vec3.ZERO, new Vec3(0, 1, 0));
    private final ModelPart[] legs = {new ModelPart(List.of(), Map.of()), new ModelPart(List.of(), Map.of())};
    private final TransportStance stance = new TransportStance();

    @BeforeEach
    void aboard() {
        when(player.position()).thenReturn(Vec3.ZERO);
        when(player.onGround()).thenReturn(true);
        when(player.getMainArm()).thenReturn(HumanoidArm.RIGHT);
        when(player.getItemInHand(any())).thenReturn(ItemStack.EMPTY);
    }

    private void stand(float rope, boolean walking, boolean right) {
        stance.update(player, frame, deck, legs, new Vector3f(1, 0, 0), 1, 1, walking,
                rope, right, false, new Vec3(0, 1, -2), .1);
    }

    @Test
    void deckStepsAreSequentialAndWalkingSettlesTheFeet() {
        doAnswer(call -> {
            Vec3 from = call.getArgument(1);
            Vec3 to = call.getArgument(2);
            return new BlockHitResult(from.lerp(to, .5), Direction.UP, BlockPos.ZERO, false);
        }).when(space).clip(any(), any(), any(), any(), any());
        stand(1, false, true);
        assertEquals(0, stance.stride.stepping);
        stand(1, false, false);
        assertTrue(stance.stride.progress > 0);
        stand(0, true, true);
        assertEquals(-1, stance.stride.stepping);
        assertEquals(0, stance.ropeLift);
        when(player.isPassenger()).thenReturn(true);
        stand(1, false, true);
        assertEquals(-1, stance.stride.stepping);
        when(player.onGround()).thenReturn(false);
        stand(0, false, false);
        assertEquals(-1, stance.stride.stepping);
    }

    @Test
    void unsafeDeckClearsBothFeetAndStopsTheCurrentStep() {
        doReturn(false).when(space).valid();
        stance.stride.feet[0].set(1, 0, 0);
        stance.stride.feet[1].set(-1, 0, 0);
        stance.stride.begin(1, new Vector3f(2, 0, 0));
        stand(1, false, true);
        assertEquals(-1, stance.stride.stepping);
        assertEquals(new Vector3f(), stance.stride.feet[0]);
        assertEquals(new Vector3f(), stance.stride.feet[1]);
        stand(0, false, false);
        assertEquals(-1, stance.stride.stepping);
    }

    @Test
    void accelerationAcquiresARopeAndAWarpReleasesIt() {
        var context = mock(InteractionContext.class);
        when(context.frame()).thenReturn(frame);
        when(context.player()).thenReturn(player);
        when(context.dt()).thenReturn(.1);
        var offers = new ArrayList<Candidate>();
        var rope = mock(AeronauticRopes.Grip.class);
        Vec3 point = new Vec3(-.3, .3, -.6);
        when(rope.world()).thenReturn(point);
        var contact = new SupportSearch.Contact(space, BlockPos.ZERO, point, deck.normal(), false, rope);
        settings.when(() -> EMFCompatConfig.getBoolean(TransportGrip.KEY_ACCELERATION, true)).thenReturn(false);
        doReturn(Vec3.ZERO, new Vec3(.1, 0, 0), new Vec3(.2, 0, 0), new Vec3(5, 0, 0))
                .when(space).tickToWorld(Vec3.ZERO);
        long start = System.nanoTime();
        try (var search = mockStatic(SupportSearch.class);
             var hands = mockStatic(HandContacts.class);
             var ropes = mockStatic(AeronauticRopes.class)) {
            search.when(() -> SupportSearch.deck(eq(player), anyList())).thenReturn(deck);
            search.when(() -> SupportSearch.find(eq(player), eq(frame), anyList(), anyBoolean())).thenReturn(contact);
            search.when(() -> SupportSearch.valid(eq(player), eq(frame), eq(contact), anyBoolean())).thenReturn(true);
            ropes.when(() -> AeronauticRopes.find(eq(player), eq(frame), anyList(), anyBoolean())).thenReturn(contact);
            for (int tick = 0; tick < 4; tick++) {
                player.tickCount = tick;
                when(context.now()).thenReturn(start + tick * 250_000_000L);
                when(player.isCrouching()).thenReturn(tick == 2);
                offers.clear();
                TransportGrip.INSTANCE.collect(context, offers);
                assertEquals(tick == 1 || tick == 2, !offers.isEmpty());
            }
            verify(rope).advance(.1);
            verify(context).decide("off:warp");
            search.when(() -> SupportSearch.deck(eq(player), anyList())).thenReturn(null);
            TransportGrip.INSTANCE.collect(context, offers);
            verify(context).decide("off:no-deck");
        }
    }
}
