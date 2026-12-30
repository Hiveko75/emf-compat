package strm.touchnmotion.blockuse.vanilla;

import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.ClientFixture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CraftingSnapshotTest extends ClientFixture {
    @Test
    void switchingOffOneSlotChangesTheSnapshotWithoutMovingAnItem() {
        var target = new Crafter();
        var state = Blocks.CRAFTER.defaultBlockState();
        var menu = mock(CrafterMenu.class);
        player.containerMenu = menu;
        var slot = mock(Slot.class);
        when(menu.getSlot(anyInt())).thenReturn(slot);
        when(slot.getItem()).thenReturn(ItemStack.EMPTY);
        var before = target.snapshot(player, world, BlockPos.ZERO, state);
        var same = target.snapshot(player, world, BlockPos.ZERO, state);
        assertEquals(before, same);
        assertEquals(before.hashCode(), same.hashCode());
        when(menu.isSlotDisabled(1)).thenReturn(true);
        var after = target.snapshot(player, world, BlockPos.ZERO, state);
        assertNotEquals(before, after);
        assertTrue(after.toString().contains("off=[false, true, false"));
        assertTrue(after.toString().contains("counts=[0, 0, 0"));
    }

    @Test
    void workbenchSnapshotsReadTheGridAfterTheResultSlot() {
        var target = new CraftingTable();
        var state = Blocks.CRAFTING_TABLE.defaultBlockState();
        var menu = mock(CraftingMenu.class);
        player.containerMenu = menu;
        var slot = mock(Slot.class);
        when(menu.getSlot(anyInt())).thenReturn(slot);
        when(slot.getItem()).thenReturn(ItemStack.EMPTY);
        var before = target.snapshot(player, world, BlockPos.ZERO, state);
        var same = target.snapshot(player, world, BlockPos.ZERO, state);
        assertEquals(before, same);
        assertEquals(before.hashCode(), same.hashCode());
        assertNull(target.changed(BlockPos.ZERO, before, same));
        verify(menu, never()).getSlot(0);
        verify(menu, times(2)).getSlot(9);
        assertTrue(before.toString().contains("items=[null, null, null"));
        assertTrue(before.toString().contains("counts=[0, 0, 0"));
    }
}
