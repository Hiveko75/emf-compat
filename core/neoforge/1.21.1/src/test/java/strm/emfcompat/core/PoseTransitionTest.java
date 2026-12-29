package strm.emfcompat.core;

import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PoseTransitionTest {
    private static final float EPS = 1e-5f;
    private static final float STEP = 1 - (float) Math.exp(-.02f / .07f);
    private final UUID id = UUID.randomUUID();
    private ModelPart live;

    @BeforeEach
    void start() {
        PoseInterpolator.CLOCK.begin(-2, () -> 0L, () -> false);
        frame(1);
    }

    private void frame(int number) {
        PoseInterpolator.CLOCK.begin(number, () -> number * 20_000_000L, () -> false);
        live = part(0, 0);
    }

    @AfterEach
    void clear() {
        PoseInterpolator.retainOnly(Set.of());
    }

    private static ModelPart part(float rot, float pos) {
        ModelPart part = new ModelPart(List.of(), Map.of());
        part.xRot = rot;
        part.x = pos;
        return part;
    }

    private void pose(PoseSnapshot snap) {
        PoseInterpolator.applyPart(id, "head", live, snap);
    }

    private void release() {
        PoseInterpolator.fadeReleased(id, Map.of("head", live));
    }

    @Test
    void clockAllowsZeroStartAndReadsTimeOnlyOncePerFrame() {
        var clock = new PoseInterpolator.FrameClock();
        clock.begin(0, () -> 0L, () -> fail("first frame has no elapsed time"));
        assertEquals(0f, clock.seconds());
        clock.begin(1, () -> 20_000_000L, () -> false);
        assertEquals(.02f, clock.seconds(), EPS);
        clock.begin(1, () -> fail("duplicate draw"), () -> fail("duplicate pause query"));
        assertEquals(.02f, clock.seconds(), EPS);
        clock.begin(2, () -> 40_000_000L, () -> true);
        assertEquals(0, clock.seconds());
        clock.begin(3, () -> 1_000_000_000L, () -> false);
        assertEquals(.1f, clock.seconds(), EPS);
        clock.begin(4, () -> 5L, () -> false);
        assertEquals(0, clock.seconds());
    }

    @Test
    void partialSourceWeightFadesOutOverALiveBase() {
        pose(new PoseSnapshot(part(1, 12)).blended(.25f));
        assertEquals(3, live.x, EPS);
        frame(2);
        live.x = 2;
        release();
        float expected = 2 + (12 - 2) * .25f * (1 - STEP);
        assertEquals(expected, live.x, EPS);
        live.x = 2;
        release();
        assertEquals(expected, live.x, EPS);
        frame(3);
        pose(new PoseSnapshot(part(0, 10)).blended(.5f));
        assertEquals(expected + (5 - expected) * STEP, live.x, EPS);
    }

    @Test
    void changingSourceHandsOverFromTheLastVisibleResult() {
        pose(new PoseSnapshot(part(1, 8)));
        float previous = live.x;
        frame(2);
        pose(new PoseSnapshot(part(-1, -8)).blended(.75f));
        assertEquals(previous + (-6 - previous) * STEP, live.x, EPS);
        assertEquals(live.x / 8, live.xRot, EPS);
        for (int i = 3; i <= 24; i++) {
            frame(i);
            pose(new PoseSnapshot(part(-1, -8)).blended(.75f));
        }
        assertEquals(-6, live.x, EPS);
        assertEquals(-.75f, live.xRot, EPS);
    }

    @Test
    void continuousMotionKeepsItsProgressButCutsRestartFromTheScreen() {
        pose(new PoseSnapshot(part(.5f, 4)));
        frame(2);
        pose(new PoseSnapshot(part(.55f, 4.3f)));
        float previous = 4.3f * (STEP + (1 - STEP) * STEP);
        assertEquals(previous, live.x, EPS);
        frame(3);
        live.x = 100;
        pose(new PoseSnapshot(part(.55f, 0)));
        assertEquals(previous * (1 - STEP), live.x, EPS);
        float angle = live.xRot;
        frame(4);
        pose(new PoseSnapshot(part(-1.5f, 0)));
        assertEquals(angle + (-1.5f - angle) * STEP, live.xRot, EPS);
    }

    @Test
    void suddenYawAndRollRestartAtTheLastVisibleRotation() {
        ModelPart target = part(0, 0);
        target.yRot = .5f;
        target.zRot = .25f;
        pose(new PoseSnapshot(target));
        float yaw = live.yRot;
        float roll = live.zRot;
        frame(2);
        target.yRot = -1.5f;
        live.yRot = 0;
        pose(new PoseSnapshot(target));
        assertEquals(yaw + (-1.5f - yaw) * STEP, live.yRot, EPS);
        assertEquals(roll + (.25f - roll) * STEP, live.zRot, EPS);
        roll = live.zRot;
        frame(3);
        live.zRot = 0;
        target.zRot = -1.5f;
        pose(new PoseSnapshot(target));
        assertEquals(roll + (-1.5f - roll) * STEP, live.zRot, EPS);
    }

    @Test
    void largeVerticalAndDepthCutsCarryOverTheVisiblePivot() {
        ModelPart target = part(0, 0);
        target.y = 4;
        target.z = -4;
        pose(new PoseSnapshot(target));
        float height = live.y;
        frame(2);
        target.y = -4;
        pose(new PoseSnapshot(target));
        assertEquals(height + (-4 - height) * STEP, live.y, EPS);
        float depth = live.z;
        frame(3);
        target.z = 4;
        pose(new PoseSnapshot(target));
        assertEquals(depth + (4 - depth) * STEP, live.z, EPS);
    }

    @Test
    void reappearingRotationStartsFromFadingOutputWithoutMovingThePivot() {
        PoseSnapshot rotation = new PoseSnapshot(part(.5f, 42), true);
        live.x = 7;
        pose(rotation);
        assertEquals(7, live.x);
        frame(2);
        pose(rotation);
        frame(3);
        release();
        float fading = live.xRot;
        frame(4);
        live.xRot = -1;
        pose(rotation);
        assertEquals(fading + (.5f - fading) * STEP, live.xRot, EPS);
        frame(5);
        live.x = 11;
        pose(new PoseSnapshot(part(1, 4)));
        assertEquals(11 + (4 - 11) * STEP, live.x, EPS);
    }

    @Test
    void pausedFadeDoesNotConsumeAnAbruptSwitch() {
        pose(new PoseSnapshot(part(1, 0)));
        float weight = live.xRot;
        PoseInterpolator.CLOCK.begin(2, () -> 60_000_000L, () -> true);
        live = part(0, 0);
        pose(new PoseSnapshot(part(-1, 0)));
        assertEquals(-weight, live.xRot, EPS);
    }
}
