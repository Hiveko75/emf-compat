package strm.emfcompat.core;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.CrouchNormalizer.Mode;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrouchCaptureTest {
    @Test
    void nestedRendersKeepSeparateOriginsAndModes() {
        Matrix4f outer = new Matrix4f().translation(5, 6, 7).rotateX(0.65f).scale(2);
        Matrix4f expected = new Matrix4f(outer).translate(1, 0, 3).rotateY(0.7f).scale(-1, -1, 1);
        CrouchCapture.begin(outer, Mode.ALL);
        outer.translate(1, 2, 3);
        Matrix4f inner = new Matrix4f().translation(0, 10, 0);
        CrouchCapture.begin(inner, Mode.DOWNWARD_ONLY);
        inner.translate(0, 2, 0);
        CrouchCapture.finish(inner);
        assertEquals(12f, inner.m31());
        outer.rotateY(0.7f).scale(-1, -1, 1);
        CrouchCapture.finish(outer);
        assertTrue(expected.equals(outer, 1e-5f));
    }

    @Test
    void disabledInnerRenderDoesNotConsumeOuterCapture() {
        Matrix4f pose = new Matrix4f();
        CrouchCapture.begin(pose, Mode.NONE);
        CrouchCapture.finish(pose);
        CrouchCapture.begin(pose, Mode.DOWNWARD_ONLY);
        CrouchCapture.begin(pose, Mode.NONE);
        pose.translate(1, -2, 3);
        CrouchCapture.finish(pose);
        assertEquals(-2f, pose.m31());
        CrouchCapture.finish(pose);
        assertEquals(new Matrix4f().translation(1, 0, 3), pose);
    }

    @Test
    void cancelledInnerHookAndUnrelatedReturnCannotStealCorrection() {
        Matrix4f outer = new Matrix4f();
        Matrix4f other = new Matrix4f();
        CrouchCapture.begin(outer, Mode.ALL);
        CrouchCapture.begin(other, Mode.ALL);
        CrouchCapture.finish(new Matrix4f());
        outer.translate(0, -3, 0);
        CrouchCapture.finish(outer);
        other.translate(0, 4, 0);
        CrouchCapture.finish(other);
        assertEquals(0f, outer.m31());
        assertEquals(4f, other.m31());
    }

    @Test
    void repeatedCancellationDropsOldestFramesAndRecovers() {
        Matrix4f[] poses = new Matrix4f[40];
        for (int i = 0; i < poses.length; i++) {
            poses[i] = new Matrix4f().translation(0, i, 0);
            CrouchCapture.begin(poses[i], Mode.ALL);
            poses[i].translate(0, -1, 0);
        }
        for (int i = poses.length - 1; i >= 0; i--) {
            CrouchCapture.finish(poses[i]);
            assertEquals(i < 8 ? i - 1f : (float) i, poses[i].m31());
        }
    }

    @Test
    void otherThreadCannotClaimTheSameMatrix() throws Exception {
        Matrix4f pose = new Matrix4f();
        CrouchCapture.begin(pose, Mode.ALL);
        pose.translate(0, -3, 0);
        CompletableFuture.runAsync(() -> CrouchCapture.finish(pose)).get(5, TimeUnit.SECONDS);
        assertEquals(-3f, pose.m31());
        CrouchCapture.finish(pose);
        assertEquals(0f, pose.m31());
    }

    @Test
    void directCorrectionHandlesSingularMatrixAndNoVerticalShift() {
        Matrix4f pose = new Matrix4f().translation(2, 1, 0);
        CrouchNormalizer.normalise(new Matrix4f().zero(), pose, Mode.ALL);
        assertEquals(new Matrix4f().translation(2, 1, 0), pose);
        CrouchNormalizer.normalise(new Matrix4f().translation(0, 1, 0), pose, Mode.ALL);
        assertEquals(new Matrix4f().translation(2, 1, 0), pose);
        CrouchNormalizer.normalise(new Matrix4f(), pose, Mode.ALL);
        assertEquals(new Matrix4f().translation(2, 0, 0), pose);
    }
}
