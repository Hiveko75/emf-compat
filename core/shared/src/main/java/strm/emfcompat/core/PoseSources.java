package strm.emfcompat.core;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static strm.emfcompat.core.PoseManager.DEFAULT_SOURCE;
import static strm.emfcompat.core.PoseManager.entitySavedPoses;
import static strm.emfcompat.core.PoseManager.entitySavedPosesBySource;
import static strm.emfcompat.core.PoseManager.priorityOf;

/** Shared across loaders. The manager handles version-specific ownership before merging. */
final class PoseSources {
    private PoseSources() {}

    static void retainOnly(Collection<UUID> activeUUIDs, String source) {
        if (DEFAULT_SOURCE.equals(source)) {
            entitySavedPoses.keySet().retainAll(activeUUIDs);
        } else {
            var it = entitySavedPosesBySource.entrySet().iterator();
            while (it.hasNext()) {
                var entry = it.next();
                if (activeUUIDs.contains(entry.getKey())) continue;
                var sources = entry.getValue();
                sources.remove(source);
                if (sources.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    static SavedPoses merge(SavedPoses defaultPoses, Map<String, SavedPoses> sources) {
        if (sources == null || sources.isEmpty()) {
            return defaultPoses;
        }
        // Fast path (the common active case): a single named source and no default — return it
        // directly, no allocation or sort. A single-source merge produces the same result, and no
        // addon poses an arm through both the slot and the parts map at once. Consumers only read
        // the result, so sharing the reference is safe.
        if (defaultPoses == null && sources.size() == 1) {
            return sources.values().iterator().next();
        }

        Map<String, PoseSnapshot> parts = new HashMap<>();
        PoseSnapshot leftArm = null;
        PoseSnapshot rightArm = null;
        Vector3f bodyBase = null;

        // A named action wins ties with the default, but a seat below zero does not.
        Collection<Map.Entry<String, SavedPoses>> ordered;
        if (sources.size() > 1 || defaultPoses != null) {
            List<Map.Entry<String, SavedPoses>> list = new ArrayList<>(sources.entrySet());
            list.sort(Comparator
                    .comparingInt((Map.Entry<String, SavedPoses> e) -> priorityOf(e.getKey()))
                    .thenComparing(Map.Entry::getKey));
            if (defaultPoses != null) {
                int index = 0;
                while (index < list.size() && priorityOf(list.get(index).getKey()) < 0) index++;
                list.add(index, Map.entry(DEFAULT_SOURCE, defaultPoses));
            }
            ordered = list;
        } else {
            ordered = sources.entrySet();
        }

        for (Map.Entry<String, SavedPoses> entry : ordered) {
            SavedPoses poses = entry.getValue();
            Map<String, PoseSnapshot> sp = poses.parts();
            if (sp != null) {
                parts.putAll(sp);
            }

            // Arms: whichever channel this source used wins and clears the other channel.
            if (sp != null && sp.containsKey("left_arm")) {
                leftArm = null;                       // parts channel wins for the left arm
            } else if (poses.leftArm() != null) {
                leftArm = poses.leftArm();            // slot channel wins
                parts.remove("left_arm");
            }
            if (sp != null && sp.containsKey("right_arm")) {
                rightArm = null;
            } else if (poses.rightArm() != null) {
                rightArm = poses.rightArm();
                parts.remove("right_arm");
            }

            if (poses.bodyBase() != null) {
                bodyBase = poses.bodyBase();
            }
        }

        return new SavedPoses(leftArm, rightArm, parts, bodyBase);
    }
}
