package strm.touchnmotion.interaction;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.blockuse.BlockUse;
import strm.touchnmotion.blockuse.aeronautics.CockpitControls;
import strm.touchnmotion.buttonpress.ButtonPress;
import strm.touchnmotion.doorhold.DoorHold;
import strm.touchnmotion.fishing.Fishing;
import strm.touchnmotion.lead.LeadHold;
import strm.touchnmotion.mining.Mining;
import strm.touchnmotion.mixin.FishingHookAccessor;
import strm.touchnmotion.platform.Platform;
import strm.touchnmotion.transport.TransportGrip;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InteractionFlowTest extends ClientFixture {
    private final IKFrame frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
    private final ArrayList<Candidate> offers = new ArrayList<>();
    private final Map<String, String> decisions = new HashMap<>();
    private long now;

    @BeforeEach
    void standing() {
        when(player.getPose()).thenReturn(Pose.STANDING);
        when(player.position()).thenReturn(Vec3.ZERO);
        when(player.getPosition(anyFloat())).thenReturn(Vec3.ZERO);
        when(player.getEyePosition(anyFloat())).thenReturn(Vec3.ZERO);
        when(player.getViewVector(anyFloat())).thenReturn(new Vec3(0, 0, -1));
        when(player.getDeltaMovement()).thenReturn(Vec3.ZERO);
        when(player.getMainArm()).thenReturn(HumanoidArm.RIGHT);
        when(player.getMainHandItem()).thenReturn(ItemStack.EMPTY);
        when(player.getOffhandItem()).thenReturn(ItemStack.EMPTY);
        when(world.getBlockState(any(BlockPos.class))).thenReturn(Blocks.AIR.defaultBlockState());
        now = System.nanoTime();
    }

    private String step(InteractionProvider provider, long millis, boolean claimed) {
        offers.clear();
        decisions.clear();
        now += millis * 1_000_000L;
        var context = new InteractionContext(player, frame, now, .05, new HashMap<>(), decisions);
        context.enter(provider.id());
        provider.collect(context, offers);
        assertEquals(claimed, context.armsClaimed(), provider.id());
        return decisions.get(provider.id());
    }

    @Test
    void sleepingSuppressesContactsWithoutClaimingEitherArm() {
        when(player.isSleeping()).thenReturn(true);
        assertEquals("off:pose", step(LeadHold.INSTANCE, 50, false));
        assertEquals("off:pose", step(TransportGrip.INSTANCE, 50, false));
        assertEquals("off:state", step(DoorHold.INSTANCE, 50, false));
        assertEquals("off:state", step(ButtonPress.INSTANCE, 50, false));
        assertEquals("off:seat", step(CockpitControls.INSTANCE, 50, false));
        assertEquals("off:state", step(BlockUse.INSTANCE, 50, false));
        assertTrue(offers.isEmpty());
    }

    @Test
    void leadStaysInTheAttachingHandAcrossASuddenMoveAndReleasesOnDetach() {
        var animal = mock(Entity.class);
        var position = new Vec3(0, 0, -3);
        when(animal.getUUID()).thenReturn(UUID.randomUUID());
        when(animal.position()).thenReturn(position);
        when(animal.getPosition(anyFloat())).thenReturn(position);
        when(animal.distanceTo(player)).thenReturn(3f);
        when(animal.getDeltaMovement()).thenReturn(Vec3.ZERO);
        platform.when(() -> Platform.leashOffset(eq(animal), anyFloat())).thenReturn(Vec3.ZERO);
        when(world.getEntities(eq(player), any(), any())).thenReturn(List.of(animal));
        var lead = LeadHold.INSTANCE;
        when(player.getItemInHand(net.minecraft.world.InteractionHand.OFF_HAND)).thenReturn(new ItemStack(Items.LEAD));
        platform.when(() -> Platform.leashable(animal)).thenReturn(true);
        LeadHold.attachHand(player, animal, net.minecraft.world.InteractionHand.OFF_HAND);
        try (var anchor = mockStatic(Anchor.class)) {
            anchor.when(() -> Anchor.velocity(player)).thenReturn(Vec3.ZERO);
            step(lead, 50, false);
            assertTrue(offers.getFirst().aims().containsKey(Effector.LEFT_ARM));
            step(lead, 50, false);
            when(animal.position()).thenReturn(new Vec3(4, 0, -3));
            step(lead, 50, false);
            assertTrue(offers.getFirst().aims().containsKey(Effector.LEFT_ARM));
            when(world.getEntities(eq(player), any(), any())).thenReturn(List.of());
            assertEquals("none", step(lead, 50, false));
            assertTrue(offers.isEmpty());
        }
    }

    @Test
    void fishingReleasesAfterHaulAndDoesNotRecastOnTheSameHook() {
        var rod = new ItemStack(Items.FISHING_ROD);
        var fishing = Fishing.INSTANCE;
        assertEquals("off", step(fishing, 50, false));
        when(player.getOffhandItem()).thenReturn(rod);
        assertEquals("idle", step(fishing, 50, false));
        var hook = mock(FishingHook.class, withSettings().extraInterfaces(FishingHookAccessor.class));
        when(hook.isAlive()).thenReturn(true);
        when(hook.position()).thenReturn(new Vec3(1, 0, -5));
        player.fishing = hook;
        assertEquals("cast", step(fishing, 50, true));
        assertEquals("wait", step(fishing, 650, true));
        assertTrue(offers.stream().anyMatch(c -> c.aims().containsKey(Effector.LEFT_ARM)));
        when(((FishingHookAccessor) hook).emfcompat$biting()).thenReturn(true);
        assertEquals("bite", step(fishing, 50, true));
        player.fishing = null;
        assertEquals("haul", step(fishing, 50, true));
        assertEquals("idle", step(fishing, 800, false));
        assertTrue(offers.isEmpty());
    }

    @Test
    void miningDropsTheRemovedTargetBeforeAcquiringAnotherBlock() {
        var mining = Mining.INSTANCE;
        assertEquals("none", step(mining, 50, false));
        var axe = new ItemStack(Items.IRON_AXE);
        when(player.getMainHandItem()).thenReturn(axe);
        platform.when(() -> Platform.isAxe(axe)).thenReturn(true);
        client.gameMode = mock(MultiPlayerGameMode.class);
        when(client.gameMode.isDestroying()).thenReturn(true);
        var pos = new BlockPos(0, 0, -1);
        client.hitResult = new BlockHitResult(Vec3.ZERO, Direction.SOUTH, pos, false);
        when(world.getBlockState(pos)).thenReturn(Blocks.OAK_LOG.defaultBlockState());
        assertTrue(step(mining, 50, true).startsWith("mine:"));
        assertTrue(offers.getFirst().aims().containsKey(Effector.RIGHT_ARM));
        when(world.getBlockState(pos)).thenReturn(Blocks.AIR.defaultBlockState());
        assertEquals("target-removed", step(mining, 50, false));
        assertTrue(offers.isEmpty());
        when(client.gameMode.isDestroying()).thenReturn(false);
        assertEquals("none", step(mining, 50, false));
    }
}
