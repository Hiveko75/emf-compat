package strm.touchnmotion.gesture;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.ClientFixture;
import strm.touchnmotion.pose.BodyPose;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnimalCareClientTest extends ClientFixture {
    private Gesture.Play animal(int kind) {
        when(player.getPosition(anyFloat())).thenReturn(Vec3.ZERO);
        var play = new Gesture.Play();
        play.player = player;
        play.frame = IKFrame.capture(new Matrix4f(), Vec3.ZERO);
        play.level = 1;
        play.point = new Vec3(0, 0, -1);
        play.kind = kind;
        return play;
    }

    private static BodyPose sample(Gesture.Play play, float work) {
        var pose = new BodyPose();
        AnimalCare.INSTANCE.pose(play, work, pose);
        return pose;
    }

    @Test
    void feedingReleasesTheFoodHandAndTransfersWeightToTheStroke() {
        var play = animal(AnimalCare.FEED);
        var start = sample(play, 0);
        assertTrue(start.fitRight);
        assertEquals(1f, start.rightReach);
        play.acted = true;
        var stroke = sample(play, .65f);
        assertFalse(stroke.fitRight);
        assertEquals(0f, stroke.rightReach);
        assertEquals(1f, stroke.leftReach);
        assertNotEquals(start.look, stroke.look);
        assertEquals(0f, sample(play, 1).fitWeight, .0001f);
    }

    @Test
    void milkingKeepsTheBucketSteadyWhileTheOtherHandPulls() {
        var play = animal(AnimalCare.MILK);
        play.right = false;
        var start = sample(play, 0);
        play.acted = true;
        var pull = sample(play, .35f);
        assertEquals(start.leftAt, pull.leftAt);
        assertNotEquals(start.rightAt, pull.rightAt);
        assertEquals(1f, pull.leftReach);
        assertFalse(pull.fitRight);
        assertTrue(pull.weightSide < 0);
        assertEquals((float) Math.toRadians(22), pull.pitch, .0001f);
    }

    @Test
    void shearingMovesOnlyTheToolAlongTheFlankAndRelaxesWhenBackingAway() {
        var play = animal(AnimalCare.SHEAR);
        var start = sample(play, 0);
        play.acted = true;
        var cut = sample(play, .32f);
        assertEquals(start.leftAt, cut.leftAt);
        assertNotEquals(start.rightAt, cut.rightAt);
        assertTrue(cut.apart);
        play.back = true;
        var end = sample(play, 1);
        assertFalse(end.apart);
        assertEquals(0f, end.weightSide, .0001f);
        play.point = null;
        assertNull(sample(play, 1).look);
    }
}
