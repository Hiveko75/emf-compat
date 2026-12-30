package strm.touchnmotion.transport;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.interaction.SubLevels;
import strm.touchnmotion.transport.aeronautics.AeronauticRopes;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupportSearchClientTest extends ClientFixture {
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
    private final List<SubLevels.Space> spaces = List.of(SubLevels.WORLD);
    private final Vec3 point = frame.jointWorld(new Vector3f(-4, 2, -11));
    private final BlockPos block = BlockPos.containing(point);
    private final BlockHitResult face = new BlockHitResult(point, Direction.SOUTH, block, false);
    private final BlockHitResult miss = BlockHitResult.miss(point, Direction.SOUTH, block);

    @Test
    void emptySpaceChecksTheFullFanForBothKindsOfHit() {
        when(world.clip(any(ClipContext.class))).thenReturn(miss);
        assertNull(SupportSearch.find(player, frame, spaces, false));
        verify(world, times(132)).clip(any(ClipContext.class));
        assertTrue(SupportSearch.clear(player, Vec3.ZERO, point, spaces));
        assertFalse(SupportSearch.valid(player, frame, null, false));
    }

    @Test
    void solidSupportMustStayVisibleAndReachable() {
        when(player.getY()).thenReturn(-1.0);
        when(world.clip(any(ClipContext.class))).thenReturn(face);
        when(world.getBlockState(block)).thenReturn(Blocks.STONE.defaultBlockState());
        var contact = SupportSearch.find(player, frame, spaces, true);
        assertNotNull(contact);
        assertFalse(contact.outline());
        assertEquals(point, contact.world());
        assertTrue(contact.valid());
        assertTrue(SupportSearch.valid(player, frame, contact, true));
        assertFalse(SupportSearch.valid(player, frame, contact, false));
        var obstacle = new BlockHitResult(Vec3.ZERO, Direction.SOUTH, BlockPos.ZERO, false);
        when(world.clip(any(ClipContext.class))).thenReturn(obstacle);
        assertFalse(SupportSearch.valid(player, frame, contact, true));
        assertFalse(SupportSearch.clear(player, Vec3.ZERO, point, spaces));
        when(world.clip(any(ClipContext.class))).thenReturn(miss);
        assertFalse(SupportSearch.valid(player, frame, contact, true));
        when(world.getBlockState(block)).thenReturn(Blocks.AIR.defaultBlockState());
        assertFalse(SupportSearch.valid(player, frame, contact, true));
    }

    @Test
    void missesInsideHitsLowSurfacesAndReplaceableBlocksDoNotOfferAHand() {
        when(world.clip(any(ClipContext.class))).thenReturn(new BlockHitResult(point, Direction.SOUTH, block, true));
        assertNull(SupportSearch.find(player, frame, spaces, true));
        when(world.clip(any(ClipContext.class))).thenReturn(face);
        when(world.getBlockState(block)).thenReturn(Blocks.STONE.defaultBlockState());
        assertNull(SupportSearch.find(player, frame, spaces, true));
        when(player.getY()).thenReturn(-1.0);
        assertNull(SupportSearch.find(player, frame, spaces, false));
        when(world.getBlockState(block)).thenReturn(Blocks.AIR.defaultBlockState());
        assertNull(SupportSearch.find(player, frame, spaces, true));
    }

    @Test
    void movingRopeUsesTheSamePointForReachAndObstructionAndDropsWhenLost() {
        var rope = mock(AeronauticRopes.Grip.class);
        var contact = new SupportSearch.Contact(SubLevels.WORLD, block, point, Vec3.ZERO, false, rope);
        when(world.clip(any(ClipContext.class))).thenReturn(miss);
        when(rope.valid()).thenReturn(true);
        var beside = frame.jointWorld(new Vector3f(-15, 2, -1));
        when(rope.world()).thenReturn(beside, null);
        assertTrue(SupportSearch.valid(player, frame, contact, true));
        verify(rope).world();
        assertFalse(SupportSearch.valid(player, frame, contact, true));
        when(rope.world()).thenReturn(point);
        assertFalse(SupportSearch.valid(player, frame, contact, true));
        when(rope.world()).thenReturn(beside);
        when(rope.valid()).thenReturn(false);
        assertFalse(SupportSearch.valid(player, frame, contact, true));
    }
}
