package strm.essentialemfcompat;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WingTipsTest {
    private final Object model = new Object();

    /** Player drawn turned, pitched forward and upside down in model space, as the game does it while gliding. */
    private static Matrix4f gliding() {
        return new Matrix4f().rotateY(1.1f).rotateX(-1.2f).rotateZ(0.4f).scale(-0.9375f, -0.9375f, 0.9375f)
                .translate(0, -1.501f, 0);
    }

    /** Corners in the player model's space, moved to where they are drawn. */
    private static float[] drawn(Matrix4f box, float... local) {
        float[] out = new float[local.length];
        for (int i = 0; i < local.length; i += 3) {
            Vector3f p = box.transformPosition(new Vector3f(local[i], local[i + 1], local[i + 2]));
            out[i] = p.x;
            out[i + 1] = p.y;
            out[i + 2] = p.z;
        }
        return out;
    }

    private void look(WingTips tips, Object shown, float... local) {
        tips.look(shown, drawn(gliding(), local), local.length / 3, gliding());
    }

    @Test
    void takesTheOutermostCornerOnEachSideWhateverWayThePlayerFaces() {
        var tips = new WingTips();
        look(tips, model, 0.1f, 0, 0, 1.4f, 0.2f, 0.3f, 1.2f, 0, 0, -0.1f, 0, 0, -1.2f, 0, 0, -1.5f, 0.1f, 0.2f);
        assertEquals(1, tips.left());
        assertEquals(5, tips.right());
    }

    @Test
    void followsTheSameCornerThroughTheWingBeat() {
        var tips = new WingTips();
        look(tips, model, 1.4f, 0, 0, 1.3f, 0.5f, 0, -1.4f, 0, 0, -1.3f, 0.5f, 0);
        // Wing up: the other corner is a little farther out now, less than two pixels beyond the best reach so far.
        look(tips, model, 0.9f, -0.8f, 0, 1.45f, -0.5f, 0, -0.9f, -0.8f, 0, -1.45f, -0.5f, 0);
        assertEquals(0, tips.left());
        assertEquals(2, tips.right());
    }

    @Test
    void foldedWingsAtFirstAreCorrectedOnceTheySpread() {
        var tips = new WingTips();
        look(tips, model, 0.5f, 0, 0, 0.4f, 1, 0, -0.5f, 0, 0, -0.4f, 1, 0);
        assertEquals(0, tips.left());
        look(tips, model, 0.5f, 0, 0, 1.6f, 1, 0, -0.5f, 0, 0, -1.6f, 1, 0);
        assertEquals(1, tips.left());
        assertEquals(3, tips.right());
        look(tips, model, 0.5f, 0, 0, 0.4f, 1, 0, -0.5f, 0, 0, -0.4f, 1, 0);
        assertEquals(1, tips.left());
        assertEquals(3, tips.right());
    }

    @Test
    void aSideWithoutAWingHasNoTip() {
        var tips = new WingTips();
        look(tips, model, 1.2f, 0, 0, -0.2f, 0, 0);
        assertEquals(0, tips.left());
        assertEquals(-1, tips.right());
        look(tips, model, 0.2f, 0, 0, -0.2f, 0, 0);
        assertEquals(0, tips.left(), "keeps following while the wing is close to the body");
    }

    @Test
    void anotherModelOrAnotherNumberOfCornersStartsAgain() {
        var tips = new WingTips();
        look(tips, model, 1.5f, 0, 0, 1f, 0, 0);
        assertEquals(0, tips.left());
        look(tips, new Object(), 0.5f, 0, 0, 1f, 0, 0);
        assertEquals(1, tips.left());
        look(tips, model, 0.1f, 0, 0, 0.2f, 0, 0, 0.6f, 0, 0);
        assertEquals(2, tips.left());
    }
}
