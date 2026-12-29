package strm.emfcompat.watut.compat;

import org.junit.jupiter.api.Test;
import strm.emfcompat.watut.compat.WatutCompat.WatutPose;

import static org.junit.jupiter.api.Assertions.*;

class WatutCompatTest {
    @Test
    void independentFeaturesAndTransitionsMatchWatutBodyGroups() {
        for (int mask = 0; mask < 16; mask++) {
            boolean gui = (mask & 1) != 0;
            boolean typing = (mask & 2) != 0;
            boolean idle = (mask & 4) != 0;
            boolean lerping = (mask & 8) != 0;
            WatutPose pose = WatutPose.select(gui, typing, idle, lerping);
            if (mask == 0) {
                assertNull(pose);
            } else {
                assertNotNull(pose);
                assertEquals(gui || typing || lerping, pose.arms());
                assertEquals(gui || idle || lerping, pose.head());
            }
        }
    }
}
