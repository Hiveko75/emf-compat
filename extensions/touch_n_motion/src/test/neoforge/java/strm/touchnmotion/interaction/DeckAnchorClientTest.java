package strm.touchnmotion.interaction;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.ClientFixture;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeckAnchorClientTest extends ClientFixture {
    @Test
    void smallDropRetainsTheDeckButAJumpAndLandingOnLandReleaseIt() {
        var deck = mock(SubLevels.Space.class);
        when(deck.valid()).thenReturn(true);
        when(deck.same(any())).thenAnswer(call -> call.getArgument(0) == deck);
        when(deck.refresh()).thenReturn(deck);
        when(deck.tickToLocal(any())).thenAnswer(call -> call.getArgument(0));
        when(deck.tickDirectionToWorld(any())).thenAnswer(call -> call.getArgument(0));
        when(player.position()).thenReturn(Vec3.ZERO);
        when(player.onGround()).thenReturn(true);
        when(player.getDeltaMovement()).thenReturn(Vec3.ZERO);
        try (var spaces = mockStatic(SubLevels.class)) {
            spaces.when(() -> SubLevels.tracking(player)).thenReturn(deck);
            spaces.when(() -> SubLevels.around(eq(world), any())).thenReturn(List.of(SubLevels.WORLD));
            assertSame(deck, Anchor.space(player));
            assertEquals(Vec3.ZERO, Anchor.velocity(player));
            player.tickCount++;
            when(player.onGround()).thenReturn(false);
            when(player.position()).thenReturn(new Vec3(0, -.1, 0));
            spaces.when(() -> SubLevels.tracking(player)).thenReturn(SubLevels.WORLD);
            assertTrue(Anchor.footing(player));
            assertSame(deck, Anchor.space(player));
            player.tickCount++;
            when(player.onGround()).thenReturn(true);
            spaces.when(() -> SubLevels.tracking(player)).thenReturn(deck);
            assertSame(deck, Anchor.space(player));
            player.tickCount++;
            when(player.onGround()).thenReturn(false);
            when(player.getDeltaMovement()).thenReturn(new Vec3(0, .4, 0));
            assertFalse(Anchor.footing(player));
            player.tickCount++;
            when(player.onGround()).thenReturn(true);
            spaces.when(() -> SubLevels.tracking(player)).thenReturn(SubLevels.WORLD);
            assertSame(SubLevels.WORLD, Anchor.space(player));
            assertFalse(Anchor.footing(player));
        }
    }
}
