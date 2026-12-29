package strm.emfcompat.takeaseat;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class SeatCaptureTest {
    private final SeatCapture<String, Object> capture = new SeatCapture<>();

    private Map<String, Object> restored() {
        Map<String, Object> poses = new HashMap<>();
        capture.restore(poses::put);
        return poses;
    }

    @Test
    void bodyAndArmourShareTheSnapshotButHeadAndHatAreStillAnimated() {
        Map<String, Object> armour = new HashMap<>();
        capture.capture(Map.of("body", "torso", "head", "face", "hat", "brim"), part -> new Object(), armour);
        var poses = restored();
        assertEquals(1, poses.size());
        assertEquals(1, armour.size());
        assertNotNull(poses.get("torso"));
        assertSame(poses.get("torso"), armour.get("body"));
        assertTrue(restored().isEmpty());
        capture.capture(Map.of("hat", "brim"), part -> fail("hat"), null);
        assertTrue(restored().isEmpty());
    }

    @Test
    void anInterruptedOrFailedCaptureCannotRestorePartOfThePreviousPlayer() {
        capture.capture(Map.of("body", "first"), part -> part, null);
        capture.discard();
        var ordered = new LinkedHashMap<String, String>();
        ordered.put("body", "second");
        ordered.put("left_arm", "broken");
        assertThrows(IllegalArgumentException.class, () -> capture.capture(ordered, part -> {
            if ("broken".equals(part)) throw new IllegalArgumentException();
            return part;
        }, null));
        assertTrue(restored().isEmpty());
    }

    @Test
    void restorationReleasesReferencesBeforeCallingModelCode() {
        capture.capture(Map.of("body", "part"), part -> part, null);
        assertThrows(IllegalStateException.class, () -> capture.restore((part, pose) -> {
            assertTrue(restored().isEmpty());
            throw new IllegalStateException();
        }));
        assertTrue(restored().isEmpty());
    }

    @Test
    void oneRenderThreadCannotDiscardAnotherThreadsPose() {
        capture.capture(Map.of("body", "local"), part -> part, null);
        CompletableFuture.runAsync(() -> {
            assertTrue(restored().isEmpty());
            capture.capture(Map.of("body", "other"), part -> part, null);
            assertEquals(Map.of("other", "other"), restored());
        }).join();
        assertEquals(Map.of("local", "local"), restored());
    }
}
