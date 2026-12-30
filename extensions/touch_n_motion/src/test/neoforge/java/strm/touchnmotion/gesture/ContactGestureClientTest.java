package strm.touchnmotion.gesture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.interaction.InteractionContext;
import strm.touchnmotion.net.Inputs;
import strm.touchnmotion.platform.Platform;
import strm.touchnmotion.pose.BodyPose;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ContactGestureClientTest extends ClientFixture {
    private final InteractionContext context = mock(InteractionContext.class);
    private final BlockPos pos = new BlockPos(0, 0, -1);

    @BeforeEach
    void prepare() {
        when(context.player()).thenReturn(player);
        when(player.getPosition(anyFloat())).thenReturn(Vec3.ZERO);
        when(player.getMainArm()).thenReturn(HumanoidArm.RIGHT);
    }

    @Test
    void barrelKeepsItsOriginalOpeningUntilTheMenuCloses() {
        var search = ContainerSearch.INSTANCE;
        var play = search.play(player);
        play.player = player;
        play.frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
        play.playing = true;
        var barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.OPEN, true);
        when(world.getBlockEntity(pos)).thenReturn(mock(BarrelBlockEntity.class));
        when(world.getBlockState(pos)).thenReturn(barrel.setValue(BarrelBlock.FACING, Direction.SOUTH));
        when(context.now()).thenReturn(1_000_000_000L, 2_000_000_000L, 3_000_000_000L);
        try (var input = mockStatic(Inputs.class)) {
            input.when(() -> Inputs.menu(player)).thenReturn(true);
            input.when(() -> Inputs.menuPos(player)).thenReturn(pos, (BlockPos) null);
            input.when(() -> Inputs.menuActions(player)).thenReturn(1, 2);
            search.watch(context, play);
            assertTrue(search.sustain(play));
            var front = new BodyPose();
            search.pose(play, .5f, front);
            assertEquals(front.look, front.rightAt);
            assertTrue(front.apart);
            play.right = false;
            when(world.getBlockState(pos)).thenReturn(barrel.setValue(BarrelBlock.FACING, Direction.UP));
            search.watch(context, play);
            assertTrue(search.sustain(play));
            var top = new BodyPose();
            search.pose(play, .5f, top);
            assertEquals(top.look, top.leftAt);
            assertNotEquals(front.look, top.look);
            input.when(() -> Inputs.menu(player)).thenReturn(false);
            search.watch(context, play);
            assertFalse(search.sustain(play));
        }
    }

    @Test
    void armourAlreadyWornAtStartupDoesNotStartADressingGesture() {
        var don = ArmorDon.INSTANCE;
        var play = don.play(player);
        when(context.now()).thenReturn(1_000_000_000L, 6_000_000_000L, 7_000_000_000L);
        when(player.getItemBySlot(any())).thenReturn(ItemStack.EMPTY);
        when(player.getItemBySlot(EquipmentSlot.HEAD)).thenReturn(new ItemStack(Items.IRON_HELMET));
        don.watch(context, play);
        assertFalse(play.playing);
        don.watch(context, play);
        assertFalse(play.playing);
        when(player.getItemBySlot(EquipmentSlot.CHEST)).thenReturn(new ItemStack(Items.IRON_CHESTPLATE));
        don.watch(context, play);
        assertTrue(play.playing || play.pending);
    }

    @Test
    void standAcceptsAnEmptyMainHandOrArmourInTheOtherHand() {
        var hand = HandTo.INSTANCE;
        var play = hand.play(player);
        var hit = new EntityHitResult(mock(ArmorStand.class), Vec3.ZERO);
        try (var ray = mockStatic(Sight.class)) {
            ray.when(() -> Sight.of(eq(player), anyLong())).thenReturn(hit);
            when(player.getItemInHand(any())).thenReturn(ItemStack.EMPTY);
            assertTrue(hand.poised(context, play));
            assertTrue(play.right);
            when(player.getItemInHand(InteractionHand.MAIN_HAND)).thenReturn(new ItemStack(Items.STICK));
            assertFalse(hand.poised(context, play));
            var boots = new ItemStack(Items.IRON_BOOTS);
            platform.when(() -> Platform.isArmor(boots)).thenReturn(true);
            when(player.getItemInHand(InteractionHand.OFF_HAND)).thenReturn(boots);
            assertTrue(hand.poised(context, play));
            assertFalse(play.right);
        }
    }

    @Test
    void plantingRequiresTheTopFaceAndFreeSpace() {
        var hand = HandTo.INSTANCE;
        var play = hand.play(player);
        when(player.getItemInHand(any())).thenReturn(ItemStack.EMPTY);
        when(player.getItemInHand(InteractionHand.MAIN_HAND)).thenReturn(new ItemStack(Items.WHEAT_SEEDS));
        when(world.getBlockState(pos)).thenReturn(Blocks.FARMLAND.defaultBlockState());
        when(world.getBlockState(pos.above())).thenReturn(Blocks.AIR.defaultBlockState());
        when(world.getRawBrightness(any(), anyInt())).thenReturn(15);
        try (var ray = mockStatic(Sight.class)) {
            var side = new BlockHitResult(Vec3.ZERO, Direction.SOUTH, pos, false);
            var top = new BlockHitResult(Vec3.ZERO, Direction.UP, pos, false);
            ray.when(() -> Sight.of(eq(player), anyLong())).thenReturn(side, top);
            assertFalse(hand.poised(context, play));
            assertTrue(hand.poised(context, play));
            when(world.getBlockState(pos.above())).thenReturn(Blocks.STONE.defaultBlockState());
            assertFalse(hand.poised(context, play));
        }
    }
}
