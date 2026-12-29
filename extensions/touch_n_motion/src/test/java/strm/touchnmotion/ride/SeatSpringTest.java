package strm.touchnmotion.ride;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SeatSpringTest {
    @Test
    void ratesMatchChangesInTheFullLeanIncludingTheBow() {
        var shape = new SeatSpring.Shape(1, 0.6f, 0.9f, 1, 0.4f, 1, 0.2f, 0.4f);
        double[] velocity = {0.5, 1, -0.75};
        for (double z : new double[]{-0.8, 0.8}) {
            double[] offsets = {z, 1, z};
            var start = SeatSpring.lean(shape, offsets, velocity);
            for (int i = 0; i < offsets.length; i++) offsets[i] += velocity[i] * 0.001;
            var end = SeatSpring.lean(shape, offsets, velocity);
            assertEquals((end.pitch() - start.pitch()) * 1000, start.pitchRate(), 0.001);
            assertEquals((end.roll() - start.roll()) * 1000, start.rollRate(), 0.001);
        }
    }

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
