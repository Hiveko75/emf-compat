package strm.emfcompat.core;

import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ArmChannelTest {
    @Test
    void equalPriorityNamesHaveDeterministicOrderAndIndependentSlots() {
        var first = new PoseSnapshot(new ModelPart(List.of(), Map.of()));
        var second = new PoseSnapshot(new ModelPart(List.of(), Map.of()));
        var previous = new SavedPoses(first, first);
        var incoming = new SavedPoses(null, second, Map.of("head", first));
        var result = PoseSources.merge(null, Map.of("z", incoming, "a", previous));
        assertSame(first, result.leftArm());
        assertSame(second, result.rightArm());
        assertSame(first, result.parts().get("head"));
    }

    @Test
    void actionWinsBothChannelsWithoutDroppingTheLegs() {
        var arm = new PoseSnapshot(new ModelPart(List.of(), Map.of()));
        var leg = new PoseSnapshot(new ModelPart(List.of(), Map.of()));
        var slots = new SavedPoses(arm, arm);
        var parts = new SavedPoses(null, null, Map.of("left_arm", arm, "right_arm", arm, "left_leg", leg));
        PoseManager.setSourcePriority("seatTest", -1);
        var a = PoseSources.merge(slots, Map.of("seatTest", parts));
        assertSame(arm, a.leftArm());
        assertSame(arm, a.rightArm());
        assertEquals(Map.of("left_leg", leg), a.parts());
        var b = PoseSources.merge(parts, Map.of("seatTest", slots));
        assertNull(b.leftArm());
        assertNull(b.rightArm());
        assertEquals(parts.parts(), b.parts());
    }
}
