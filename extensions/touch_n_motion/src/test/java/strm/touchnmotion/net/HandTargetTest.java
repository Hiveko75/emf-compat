package strm.touchnmotion.net;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HandTargetTest {
    private static final BlockPos BLOCK = new BlockPos(-8, 63, 2);
    private static final BlockHitResult HIT = new BlockHitResult(
            new Vec3(-7.96875, 63.18, 2.99), Direction.NORTH, BLOCK, false);

    @Test
    void simultaneousActionsAndControlPositionsSurviveTheWireFormat() {
        var target = HandTarget.capture(BLOCK, HIT);
        var input = new HandTarget.Controls();
        input.buttons(true, true, true);
        input.held(BLOCK.below(), BLOCK, 13);
        input.driving(BLOCK.above(), 3456);
        var details = new HandsDetails(BLOCK.east(), 255, BLOCK.west(), 1, true);
        var packet = target.packet(input, true, 78, BLOCK.north(), details);
        assertEquals(HandsState.USE | HandsState.ATTACK | HandsState.GROUND | HandsState.BLOCK |
                HandsState.HOLD | HandsState.TYPING | HandsState.DRIVE | HandsState.THROTTLE, packet.flags());
        assertEquals(BLOCK.below(), packet.throttle());
        assertEquals(BLOCK, packet.typing());
        assertEquals(13, packet.key());
        assertEquals(BLOCK.above(), packet.drivePos());
        assertEquals(3456, packet.drive());
        assertEquals(1, packet.menu());
        assertEquals(78, packet.actions());
        assertEquals(BLOCK.north(), packet.menuPos());
        roundTrip(packet.from(7654));
    }

    @Test
    void blankSampleClearsEveryOptionalFieldEvenAfterAPreviousMenu() {
        var input = new HandTarget.Controls();
        input.buttons(false, false, false);
        input.held(null, null, 17);
        var target = HandTarget.capture(null, null);
        var packet = target.packet(input, false, 0, BLOCK, HandsDetails.NONE);
        assertEquals(HandsState.NOTHING, packet);
        roundTrip(packet);
        roundTrip(target.packet(input, true, 2, null, HandsDetails.NONE));
        roundTrip(new HandTarget(HandsState.ENTITY, null, 0, 0, 0, 0, 12)
                .packet(input, false, 0, null, HandsDetails.NONE));
    }

    private static void roundTrip(HandsState packet) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            HandsState.write(buffer, packet);
            assertEquals(packet, HandsState.read(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void controlPriorityLeavesOrdinaryBlockHoldsAsTheLastFallback() {
        var typing = BLOCK.above();
        var wheel = BLOCK.below();
        assertSame(typing, HandTarget.control(typing, BLOCK, wheel));
        assertSame(BLOCK, HandTarget.control(null, BLOCK, wheel));
        assertSame(wheel, HandTarget.control(null, null, wheel));
        assertNull(HandTarget.control(null, null, null));
    }

    @Test
    void heldControlUsesAnImmutableCentreEvenWhileLookingAway() {
        var pos = new BlockPos.MutableBlockPos(1, 2, -3);
        var target = HandTarget.capture(pos, HIT);
        pos.set(10, 20, 30);
        assertEquals(new HandTarget(HandsState.HOLD | HandsState.BLOCK, new BlockPos(1, 2, -3),
                1, 1.5, 2.5, -2.5, -1), target);
    }

    @Test
    void blockHitKeepsFaceAndRoundsToSixteenthsIncludingNegativeTies() {
        assertEquals(new HandTarget(HandsState.BLOCK, BLOCK, Direction.NORTH.get3DDataValue(),
                -7.9375, 63.1875, 3.0, -1), HandTarget.capture(null, HIT));
        assertEquals(BLOCK, HandTarget.breaking(true, HIT));
        assertNull(HandTarget.breaking(false, HIT));
    }

    @Test
    void aMissNeverCountsAsBlockContactOrMining() {
        var miss = BlockHitResult.miss(Vec3.ZERO, Direction.DOWN, BLOCK);
        var none = new HandTarget(0, null, 0, 0, 0, 0, -1);
        assertEquals(none, HandTarget.capture(null, null));
        assertEquals(none, HandTarget.capture(null, miss));
        assertNull(HandTarget.breaking(true, miss));
        assertNull(HandTarget.breaking(true, null));
    }
}
