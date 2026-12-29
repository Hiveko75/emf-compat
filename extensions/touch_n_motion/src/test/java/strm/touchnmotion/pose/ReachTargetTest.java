package strm.touchnmotion.pose;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReachTargetTest {
    @Test
    void closeReachesKeepTheirLeadAndDistantHandsCanPullTogether() {
        var pose = new BodyPose();
        var target = new ReachTarget();
        assertEquals(0f, target.select(pose, true, 1));
        pose.leftAt = new Vector3f(2, 3, 4);
        pose.leftReach = .75f;
        assertEquals(.25f, target.select(pose, true, .5f), 1e-6f);
        assertFalse(target.right());
        assertEquals(pose.leftAt, target.point());
        assertNotSame(pose.leftAt, target.point());
        assertNull(target.other());
        pose.rightAt = new Vector3f(-2, 3, 4);
        pose.rightReach = .85f;
        target.select(pose, true, 1);
        assertFalse(target.right());
        assertSame(pose.rightAt, target.other());
        pose.rightReach = 1.2f;
        assertEquals(.8f, target.select(pose, true, .8f));
        assertTrue(target.right());
        assertSame(pose.leftAt, target.other());
        pose.leftReach = .6f;
        target.select(pose, true, 1);
        assertNull(target.other());
    }

    @Test
    void explicitFitOverridesArmChoiceAndClearsWhenDisabled() {
        var pose = new BodyPose();
        var target = new ReachTarget();
        pose.fitAt = new Vector3f(5, 6, 7);
        pose.fitOther = new Vector3f(-5, 6, 7);
        pose.fitRight = false;
        pose.fitWeight = 2;
        assertEquals(.4f, target.select(pose, true, .4f));
        assertFalse(target.right());
        assertSame(pose.fitOther, target.other());
        assertEquals(pose.fitAt, target.point());
        pose.onBody = true;
        assertEquals(0f, target.select(pose, true, 1));
        assertSame(pose.fitOther, target.other());
        assertEquals(0f, target.select(pose, false, 1));
        assertNull(target.other());
    }

    @Test
    void spreadingRequiresBothFeetAndOnlyAnActiveReturnToRestKeepsFullWeight() {
        var pose = new BodyPose();
        for (int mask = 0; mask < 32; mask++) {
            boolean playing = (mask & 1) != 0;
            boolean enabled = (mask & 2) != 0;
            pose.apart = (mask & 4) != 0;
            pose.rightFoot = (mask & 8) != 0 ? new Vector3f() : null;
            pose.leftFoot = (mask & 16) != 0 ? new Vector3f() : null;
            assertEquals(mask == 31, ReachTarget.usesStance(pose, playing, enabled));
            boolean resting = (mask & 8) != 0;
            assertEquals((mask & 15) == 3 ? 1f : .2f,
                    ReachTarget.stanceWeight(pose.apart, playing, enabled, resting, .2f));
        }
    }
}
