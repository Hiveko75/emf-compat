package strm.emfcompat.core;

import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ArmChannelTest {
    @Test
    void animationCallbacksDoNotAdvanceThePublicFrameTwice() {
        UUID id = UUID.randomUUID();
        long start = PoseManager.currentFrame;
        var saved = new SavedPoses(null, null);
        try {
            PoseManager.savePoses(id, PoseManager.DEFAULT_SOURCE, saved);
            assertEquals(start + 1, PoseManager.currentFrame);
            PoseManager.savePoses(id, "seat", saved, false);
            assertEquals(start + 1, PoseManager.currentFrame);
            assertSame(saved, PoseManager.entitySavedPoses.get(id));
            assertSame(saved, PoseManager.entitySavedPosesBySource.get(id).get("seat"));
            PoseManager.clearPoses(id, "seat");
            assertFalse(PoseManager.entitySavedPosesBySource.containsKey(id));
            assertSame(saved, PoseManager.entitySavedPoses.get(id));
        } finally {
            PoseManager.clearPoses(id);
            PoseManager.clearPoses(id, "seat");
            PoseManager.currentFrame = start;
        }
    }

    @Test
    void addonMigrationsAndSettingsUseTheSameLiveValues() {
        var options = EMFCompatConfig.get().booleans;
        String key = "test.migration.enabled";
        Boolean previous = options.get(key);
        try {
            options.put(key, false);
            assertFalse(EMFCompatConfig.getBooleanRaw(key, true));
            EMFCompatConfig.setBoolean(key, true);
            assertEquals(Boolean.TRUE, options.get(key));
            options.remove(key);
            assertFalse(EMFCompatConfig.getBooleanRaw(key, false));
            assertTrue(EMFCompatConfig.getBooleanRaw(key, true));
        } finally {
            if (previous == null) options.remove(key);
            else options.put(key, previous);
        }
    }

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
