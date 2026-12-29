package strm.touchnmotion.net;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.blockuse.BlockUse;
import strm.touchnmotion.blockuse.aeronautics.CockpitControls;
import strm.touchnmotion.blockuse.aeronautics.SteeringWheel;
import strm.touchnmotion.blockuse.aeronautics.Typewriter;
import strm.touchnmotion.blockuse.create.TrainControls;
import strm.touchnmotion.buttonpress.HandleLevers;
import strm.touchnmotion.buttonpress.aeronautics.ThrottleLever;
import strm.touchnmotion.lead.LeadHold;
import strm.touchnmotion.platform.Platform;
import strm.touchnmotion.ride.CannonAim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClientHandsTest extends ClientFixture {
    @Test
    void receivedHandsCannotFollowAReusedIdOrCrossAWorldChange() {
        var remote = mock(AbstractClientPlayer.class);
        when(remote.getId()).thenReturn(27);
        when(remote.level()).thenReturn(world);
        when(remote.getUUID()).thenReturn(UUID.randomUUID());
        when(world.getEntity(27)).thenReturn(remote);
        var queue = new ArrayList<Runnable>();
        doAnswer(call -> {
            queue.add(call.getArgument(0));
            return null;
        }).when(client).execute(any(Runnable.class));
        var state = HandsState.NOTHING.from(27);
        try {
            ClientHands.inject(state);
            assertNull(ClientHands.of(remote));
            queue.removeFirst().run();
            assertSame(state, ClientHands.of(remote));
            assertNull(ClientHands.of(player));
            when(remote.getUUID()).thenReturn(UUID.randomUUID());
            assertNull(ClientHands.of(remote));
            ClientHands.receive(state);
            client.level = null;
            queue.removeFirst().run();
            assertNull(ClientHands.of(remote));
            verify(remote).setOnGround(false);
        } finally {
            ClientHands.forgetAll();
        }
    }

    @Test
    void menuOriginAndHeldControlsAreClearedWhenTheWorldCloses() {
        var lever = new BlockPos(4, 7, 9);
        var keyboard = new BlockPos(2, 1, 0);
        var chest = new BlockPos(10, 4, 1);
        var train = mock(Entity.class);
        when(train.getId()).thenReturn(29);
        var menu = ChestMenu.oneRow(7, new Inventory(player));
        var container = mock(AbstractContainerScreen.class);
        doReturn(menu).when(container).getMenu();
        var ordinary = mock(Screen.class);
        when(player.onGround()).thenReturn(true);
        try (var throttle = mockStatic(ThrottleLever.class);
             var handles = mockStatic(HandleLevers.class);
             var type = mockStatic(Typewriter.class);
             var steering = mockStatic(SteeringWheel.class);
             var use = mockStatic(BlockUse.class);
             var controls = mockStatic(TrainControls.class);
             var cockpit = mockStatic(CockpitControls.class);
             var lead = mockStatic(LeadHold.class);
             var cannon = mockStatic(CannonAim.class)) {
            platform.when(Platform::screen).thenReturn(ordinary);
            lead.when(() -> LeadHold.heldHand(player)).thenReturn(-1);
            cannon.when(() -> CannonAim.ownAiming(player)).thenReturn(false);
            ClientHands.forgetAll();
            assertNull(ClientHands.of(player));
            assertNull(ClientHands.ownMenuPos());
            var empty = ClientHands.capture(client, player);
            assertEquals(HandsState.GROUND, empty.flags());
            assertEquals(0, empty.menu());
            assertEquals(-1, empty.drive());
            assertEquals(HandsDetails.NONE, empty.details());
            use.when(() -> BlockUse.heldBlock(player)).thenReturn(chest);
            assertEquals(chest, ClientHands.capture(client, player).block());
            var wheel = new BlockPos(10, 4, 2);
            steering.when(SteeringWheel::heldPosition).thenReturn(wheel);
            cockpit.when(() -> CockpitControls.ownWheel(player)).thenReturn(wheel);
            var steeringState = ClientHands.capture(client, player);
            assertEquals(wheel, steeringState.block());
            assertEquals(wheel, steeringState.details().cockpitWheel());

            client.gameMode = mock(MultiPlayerGameMode.class);
            client.hitResult = new BlockHitResult(Vec3.ZERO, Direction.UP, chest, false);
            when(client.gameMode.isDestroying()).thenReturn(true);
            handles.when(HandleLevers::dragged).thenReturn(lever);
            var held = ClientHands.capture(client, player);
            assertEquals(lever, held.block());
            assertEquals(chest, held.details().breaking());

            throttle.when(ThrottleLever::heldPosition).thenReturn(lever);
            type.when(() -> Typewriter.activePosition(player)).thenReturn(keyboard);
            type.when(() -> Typewriter.pressedKey(player)).thenReturn(6);
            type.when(Typewriter::pressedKeys).thenReturn(8);
            controls.when(() -> TrainControls.drivenControls(player)).thenReturn(lever);
            controls.when(() -> TrainControls.drivenContraption(player)).thenReturn(train);
            platform.when(Platform::screen).thenReturn(container);
            player.containerMenu = menu;
            ClientHands.used(chest);
            ClientHands.tick();
            var active = ClientHands.capture(client, player);
            assertEquals(keyboard, active.block());
            assertEquals(6, active.key());
            assertEquals(8, active.details().typingKeys());
            assertEquals(29, active.drive());
            assertEquals(lever, active.drivePos());
            assertEquals(1, active.menu());
            assertEquals(chest, active.menuPos());
            assertEquals(chest, ClientHands.ownMenuPos());
            var sent = new ArrayList<HandsState>();
            when(client.getConnection()).thenReturn(mock(ClientPacketListener.class));
            platform.when(Platform::canSendToServer).thenReturn(true);
            platform.when(() -> Platform.sendToServer(any(HandsState.class))).thenAnswer(call -> {
                sent.add(call.getArgument(0));
                return null;
            });
            ClientHands.tick();
            ClientHands.tick();
            assertEquals(List.of(active), sent);
            when(player.onGround()).thenReturn(false);
            ClientHands.tick();
            assertEquals(2, sent.size());
            assertFalse(sent.getLast().has(HandsState.GROUND));
            ClientHands.forgetAll();
            assertNull(ClientHands.ownMenuPos());
            client.level = null;
            ClientHands.tick();
        }
    }
}
