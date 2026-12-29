package strm.touchnmotion.lookat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CameraMotionTest {
    @Test
    void slowTurnsAccumulateButJitterAndWrapDoNot() {
        var camera = new CameraMotion();
        assertTrue(camera.moved(179.9f, 0));
        assertFalse(camera.moved(-179.9f, 0));
        assertFalse(camera.moved(-179.7f, 0));
        assertTrue(camera.moved(-179.5f, 0));
        assertFalse(camera.moved(-179.5f, 0.5f));
        assertTrue(camera.moved(-179.5f, 0.6f));
        assertFalse(camera.moved(-179.5f, 0.4f));
    }
}
