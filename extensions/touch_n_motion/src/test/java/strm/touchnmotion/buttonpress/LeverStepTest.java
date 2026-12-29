package strm.touchnmotion.buttonpress;

import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LeverStepTest {
    private static final LeverStep.Support FLOOR = (leg, from, to) -> true;
    private static final LeverStep.Support GAP = (leg, from, to) -> false;
    private final ModelPart[] legs = {new ModelPart(List.of(), Map.of()), new ModelPart(List.of(), Map.of())};
    private final LeverStep step = new LeverStep();

    private void press(float x) {
        step.grip.set(x, 2, 0);
        step.eligible = true;
        step.holding = true;
        step.press++;
    }

    @Test
    void oneStepPerPressAndTheSameFootGoesHomeOnRelease() {
        press(-1);
        step.advance(legs, 1, -1, FLOOR);
        step.advance(legs, .5f, 1, FLOOR);
        assertEquals(0, step.consumed);
        step.advance(legs, 1, step.duration / 2, (leg, from, to) -> leg == legs[0]);
        assertEquals(-.45f, step.offset.x, 1e-5);
        assertEquals(step.press, step.consumed);
        press(1);
        step.advance(legs, 1, 1, FLOOR);
        assertEquals(-.9f, step.offset.x, 1e-5);
        assertEquals(0, step.foot);
        press(1);
        step.advance(legs, 1, 1, FLOOR);
        assertEquals(0, step.foot);
        step.holding = false;
        step.advance(legs, 1, 1, GAP);
        assertEquals(-.9f, step.offset.x, 1e-5);
        step.advance(legs, 1, 1, FLOOR);
        assertEquals(new Vector3f(), step.offset);
        step.holding = true;
        step.advance(legs, 1, 1, FLOOR);
        assertEquals(new Vector3f(), step.offset);
    }

    @Test
    void lostSupportRewindsAndAirbornePressesCannotReplay() {
        press(1);
        step.advance(legs, 1, 1, GAP);
        assertEquals(1, step.progress);
        press(1);
        step.advance(legs, 1, step.duration / 2, FLOOR);
        assertEquals(1, step.foot);
        assertTrue(step.offset.x > 0);
        step.advance(legs, 0, 1, GAP);
        assertEquals(1, step.progress);
        assertEquals(new Vector3f(), step.offset);
        press(1);
        step.advance(legs, 1, 1, FLOOR);
        step.advance(legs, 0, 1, FLOOR);
        assertEquals(new Vector3f(), step.offset);
        press(1);
        step.eligible = false;
        step.advance(legs, 1, 1, FLOOR);
        assertEquals(step.press, step.consumed);
        assertEquals(new Vector3f(), step.start);
        assertEquals(new Vector3f(), step.end);
    }
}
