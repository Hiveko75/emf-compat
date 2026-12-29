package strm.touchnmotion.lookat;

/** Compare to the last significant turn so that slow movement accumulates across frames. */
final class CameraMotion {
    private static final float JITTER = 0.5f;
    private float yaw = Float.NaN;
    private float pitch;

    boolean moved(float nextYaw, float nextPitch) {
        if (!Float.isNaN(yaw) && Math.abs(Math.IEEEremainder(nextYaw - yaw, 360)) <= JITTER
                && Math.abs(nextPitch - pitch) <= JITTER) return false;
        yaw = nextYaw;
        pitch = nextPitch;
        return true;
    }
}
