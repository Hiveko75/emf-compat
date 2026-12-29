package strm.touchnmotion.ride.shape;

import strm.touchnmotion.ride.MountShape;

import java.util.List;
import java.util.function.DoubleSupplier;

/** Mount measurements in model pixels, independent of the renderer's scale. */
final class MountGeometry {
    private MountGeometry() {}

    /** Pixels: a hoof's box is no wider than this and at least this tall, its sole within this of the lowest. */
    private static final float HOOF_WIDEST = 7f, HOOF_SHORTEST = 3f, SOLE_TOLERANCE = 1.5f;

    static MountShape measure(List<float[]> boxes, DoubleSupplier rendererScale) {
        float[] barrel = null;
        float most = 0f;
        float lowest = -Float.MAX_VALUE;
        for (float[] b : boxes) {
            float volume = (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]);
            if (volume > most) { most = volume; barrel = b; }
            lowest = Math.max(lowest, b[4]);
        }
        if (barrel == null) return null;
        float halfWidth = (barrel[3] - barrel[0]) / 2f;
        float[][] hooves = hoofCentres(boxes, barrel, lowest);
        return new MountShape(halfWidth, hooves, lowest, (float) rendererScale.getAsDouble(), "parts");
    }

    private static float[][] hoofCentres(List<float[]> boxes, float[] barrel, float lowest) {
        float middleX = (barrel[0] + barrel[3]) / 2f, middleZ = (barrel[2] + barrel[5]) / 2f;
        float[][] hooves = new float[4][];
        float[] soles = new float[4];
        for (float[] b : boxes) {
            if (b == barrel || !isHoof(b, lowest)) continue;
            float x = (b[0] + b[3]) / 2f, z = (b[2] + b[5]) / 2f;
            if (Math.abs(x - middleX) < 0.5f) continue;
            int quarter = (x < middleX ? 0 : 1) + (z > middleZ ? 0 : 2);
            if (hooves[quarter] == null || b[4] > soles[quarter]) {
                hooves[quarter] = new float[]{x, z};
                soles[quarter] = b[4];
            }
        }
        boolean four = hooves[0] != null && hooves[1] != null && hooves[2] != null && hooves[3] != null;
        return four ? hooves : null;
    }

    private static boolean isHoof(float[] box, float lowest) {
        return box[4] >= lowest - SOLE_TOLERANCE && box[3] - box[0] <= HOOF_WIDEST
                && box[5] - box[2] <= HOOF_WIDEST && box[4] - box[1] >= HOOF_SHORTEST;
    }
}
