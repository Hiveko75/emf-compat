package strm.emfcompat.core;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PoseRegressionTest {
    private static SavedPoses pose(float x) {
        return new SavedPoses(null, null, Map.of(), new Vector3f(x, 0, 0));
    }

    @Test
    void namedCleanupPreservesActiveAndUnrelatedSources() {
        var active = UUID.randomUUID();
        var stale = UUID.randomUUID();
        var empty = UUID.randomUUID();
        var poses = PoseManager.entitySavedPosesBySource;
        try {
            poses.put(active, new HashMap<>(Map.of("hook", pose(1))));
            poses.put(stale, new HashMap<>(Map.of("hook", pose(2), "seat", pose(3))));
            poses.put(empty, new HashMap<>(Map.of("hook", pose(4))));
            PoseManager.retainOnly(Set.of(active), "hook");
            assertEquals(Set.of("hook"), poses.get(active).keySet());
            assertEquals(Set.of("seat"), poses.get(stale).keySet());
            assertFalse(poses.containsKey(empty));
        } finally {
            poses.remove(active);
            poses.remove(stale);
            poses.remove(empty);
        }
    }

    @Test
    void defaultCleanupDoesNotRemoveNamedPoses() {
        var id = UUID.randomUUID();
        PoseManager.entitySavedPoses.put(id, pose(1));
        PoseManager.entitySavedPosesBySource.put(id, Map.of("other", pose(2)));
        try {
            assertSame(PoseManager.entitySavedPosesBySource.get(id).get("other").bodyBase(),
                    PoseManager.getSavedPoses(id).bodyBase());
            PoseManager.retainOnly(Set.of(id), PoseManager.DEFAULT_SOURCE);
            assertTrue(PoseManager.entitySavedPoses.containsKey(id));
            PoseManager.retainOnly(Set.of(), PoseManager.DEFAULT_SOURCE);
            assertFalse(PoseManager.entitySavedPoses.containsKey(id));
            assertTrue(PoseManager.entitySavedPosesBySource.containsKey(id));
        } finally {
            PoseManager.entitySavedPoses.remove(id);
            PoseManager.entitySavedPosesBySource.remove(id);
        }
    }

    @Test
    void defaultWinsAgainstSeatsAndYieldsToActions() {
        var base = pose(1);
        var seat = pose(2);
        var action = pose(3);
        PoseManager.setSourcePriority("testSeat", -1);
        assertSame(base, PoseSources.merge(base, null));
        assertSame(base, PoseSources.merge(base, Map.of()));
        assertNull(PoseSources.merge(null, Map.of("a", new SavedPoses(null, null, null, null),
                "b", new SavedPoses(null, null, null, null))).bodyBase());
        assertSame(seat, PoseSources.merge(null, Map.of("testSeat", seat)));
        assertSame(base.bodyBase(), PoseSources.merge(base, Map.of("testSeat", seat)).bodyBase());
        assertSame(action.bodyBase(), PoseSources.merge(base, Map.of("testSeat", seat, "action", action)).bodyBase());
        assertSame(action.bodyBase(), PoseSources.merge(base, Map.of("action", action)).bodyBase());
    }

    @Test
    void angularDeltasAreBounded() {
        assertEquals(0f, BodyPartSync.angleDelta(Float.POSITIVE_INFINITY, 0));
        assertEquals(0f, BodyPartSync.angleDelta(Float.NaN, 0));
        assertTrue(Math.abs(BodyPartSync.angleDelta(Float.MAX_VALUE, 0)) <= Math.PI);
        assertEquals(-2.283185f, BodyPartSync.angleDelta(4, 0), 0.00001f);
        assertEquals(2.283185f, BodyPartSync.angleDelta(0, 4), 0.00001f);
        assertEquals(0.5f, BodyPartSync.angleDelta(1, 0.5f));
    }

    @Test
    void slowFramesAdvanceButPausedFramesDoNot() {
        assertEquals(0.1f, PoseInterpolator.fadeStep(0.2f, false));
        assertEquals(0.02f, PoseInterpolator.fadeStep(0.02f, false));
        assertEquals(0f, PoseInterpolator.fadeStep(0.02f, true));
        assertEquals(0f, PoseInterpolator.fadeStep(-1, false));
    }
}
