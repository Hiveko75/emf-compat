package strm.touchnmotion.ride;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SeatSpringTest {
    @Test
    void saturatedRatesFollowTheDisplayedAngle() {
        for (float value : new float[]{-2f, -1f, 0f, 0.3f, 1f, 2f}) {
            float delta = 0.001f;
            float derivative = (SeatSpring.soft(value + delta, 1f) - SeatSpring.soft(value - delta, 1f)) / (2 * delta);
            assertEquals(derivative * 2, SeatSpring.softRate(value, 1f, 2f), 0.0002f);
        }
        assertEquals(0f, SeatSpring.softRate(1f, 0f, 2f));
        assertEquals(0f, SeatSpring.soft(1f, 0f));
    }
}
