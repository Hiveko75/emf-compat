package strm.touchnmotion.lookat;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.EMFCompatConfig;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.interaction.InteractionContext;
import strm.touchnmotion.platform.Platform;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LookAtClientTest extends ClientFixture {
    private final LookAt.State state = new LookAt.State();
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);

    @Test
    void onlyUninterruptedRestCountsTowardsIdleTime() {
        long second = 1_000_000_000L;
        settings.when(() -> EMFCompatConfig.getNumber(LookAt.KEY_IDLE, 5.0)).thenReturn(1.0);
        assertFalse(LookAt.idle(player, state, true, second));
        assertTrue(LookAt.idle(player, state, true, 2 * second));
        assertFalse(LookAt.idle(player, state, false, 3 * second));
        platform.when(() -> Platform.selectedSlot(player)).thenReturn(3);
        assertFalse(LookAt.idle(player, state, true, 4 * second));
        when(player.isCrouching()).thenReturn(true);
        assertFalse(LookAt.idle(player, state, true, 5 * second));
        when(player.isUsingItem()).thenReturn(true);
        assertFalse(LookAt.idle(player, state, true, 6 * second));
        when(player.isUsingItem()).thenReturn(false);
        assertTrue(LookAt.idle(player, state, true, 7 * second));
        platform.when(() -> Platform.swinging(player)).thenReturn(true);
        assertFalse(LookAt.idle(player, state, true, 8 * second));
    }

    @Test
    void aSignWithinReachWinsOverAnIdleTargetButNotBehindTheShoulder() {
        var front = new BlockPos(0, 0, -3);
        var back = new BlockPos(0, 0, 2);
        var sign = Blocks.OAK_SIGN.defaultBlockState();
        when(world.getBlockState(front)).thenReturn(sign);
        when(world.getBlockState(back)).thenReturn(sign);
        assertEquals(new Vec3(.5, .83, -2.5), LookAt.readableBoard(player, frame, state, front));
        assertTrue(state.signNear > 0 && state.signNear < 1);
        assertNull(LookAt.readableBoard(player, frame, state, back));
        when(player.getViewVector(1f)).thenReturn(new Vec3(0, 0, -1));
        when(world.clip(any(ClipContext.class))).thenReturn(
                new BlockHitResult(Vec3.atCenterOf(front), Direction.SOUTH, front, false));
        var near = target(42, 2, new Vec3(0, 0, -2));
        when(near.getName()).thenReturn(Component.literal("nearest"));
        when(near.getEyePosition(anyFloat())).thenReturn(new Vec3(0, 0, -2));
        when(world.getEntitiesOfClass(eq(LivingEntity.class), any(AABB.class))).thenReturn(List.of(near));
        var context = mock(InteractionContext.class);
        when(context.player()).thenReturn(player);
        when(context.now()).thenReturn(1_000_000_000L, 1_250_000_000L);
        when(context.frame()).thenReturn(frame);
        when(context.dt()).thenReturn(.1);
        settings.when(() -> EMFCompatConfig.getNumber(LookAt.KEY_IDLE, 5.0)).thenReturn(0.0);
        LookAt.INSTANCE.collect(context, List.of());
        verify(context).decide("-> nearest");
        LookAt.INSTANCE.collect(context, List.of());
        verify(context).decide("-> sign " + front.toShortString());
    }

    private LivingEntity target(int id, float distance, Vec3 point) {
        var entity = mock(AbstractClientPlayer.class);
        when(entity.isAlive()).thenReturn(true);
        when(entity.getId()).thenReturn(id);
        when(entity.distanceTo(player)).thenReturn(distance);
        when(entity.getEyePosition()).thenReturn(point);
        when(player.hasLineOfSight(entity)).thenReturn(true);
        return entity;
    }

    @Test
    void excludesSpectatorsCameraAndOtherPassengersWithoutLosingTheViewedPlayer() {
        var other = target(5, 1, new Vec3(0, 0, -1));
        assertFalse(LookAt.visibleTarget(player, player, client));
        assertTrue(LookAt.visibleTarget(player, other, client));
        when(other.isAlive()).thenReturn(false);
        assertFalse(LookAt.visibleTarget(player, other, client));
        when(other.isAlive()).thenReturn(true);
        when(other.isInvisible()).thenReturn(true);
        assertFalse(LookAt.visibleTarget(player, other, client));
        when(other.isInvisible()).thenReturn(false);
        when(other.isSpectator()).thenReturn(true);
        assertFalse(LookAt.visibleTarget(player, other, client));
        when(other.isSpectator()).thenReturn(false);
        when(client.getCameraEntity()).thenReturn(other);
        assertFalse(LookAt.visibleTarget(player, other, client));
        when(client.getCameraEntity()).thenReturn(player);
        when(player.isPassengerOfSameVehicle(other)).thenReturn(true);
        assertFalse(LookAt.visibleTarget(player, other, client));
        when(player.isPassengerOfSameVehicle(other)).thenReturn(false);
        when(other.hasPassenger(player)).thenReturn(true);
        assertFalse(LookAt.visibleTarget(player, other, client));
        when(other.hasPassenger(player)).thenReturn(false);
        when(player.hasPassenger(other)).thenReturn(true);
        assertFalse(LookAt.visibleTarget(player, other, client));
        when(player.hasPassenger(other)).thenReturn(false);
        settings.when(() -> EMFCompatConfig.getBoolean(LookAt.KEY_PLAYERS, true)).thenReturn(false);
        assertFalse(LookAt.visibleTarget(player, other, client));
    }

    @Test
    void choosesTheClosestVisibleTargetAndKeepsItUntilLost() {
        var far = target(3, 6, new Vec3(0, 0, -6));
        var near = target(4, 2, new Vec3(0, 0, -2));
        var distant = target(5, 10, new Vec3(0, 0, -10));
        var behind = target(6, 1, new Vec3(0, 0, 1));
        var high = target(7, 1, new Vec3(0, 1, -.1));
        var blocked = target(8, 1, new Vec3(0, 0, -1));
        when(player.hasLineOfSight(blocked)).thenReturn(false);
        when(world.getEntitiesOfClass(eq(LivingEntity.class), any(AABB.class)))
                .thenReturn(List.of(player, distant, behind, high, blocked, near, far));
        when(world.getEntity(4)).thenReturn(near);
        long now = 1_000_000_000L;
        assertNull(LookAt.select(player, frame, state, true, true, now));
        assertSame(near, LookAt.select(player, frame, state, false, false, now));
        assertSame(near, LookAt.select(player, frame, state, false, false, now + 1));
        when(far.distanceTo(player)).thenReturn(1f);
        assertSame(near, LookAt.select(player, frame, state, false, true, 2 * now));
        when(near.isAlive()).thenReturn(false);
        assertNull(LookAt.select(player, frame, state, false, true, 2 * now + 1));
        assertSame(far, LookAt.select(player, frame, state, false, true, 3 * now));
        when(player.isSleeping()).thenReturn(true);
        assertNull(LookAt.select(player, frame, state, false, true, 4 * now));
    }
}
