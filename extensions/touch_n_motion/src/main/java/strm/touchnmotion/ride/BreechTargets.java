package strm.touchnmotion.ride;

import org.joml.Vector3d;

/** Hand offsets in the boat's frame, retained until the aim fade ends. */
final class BreechTargets {
    private final Vector3d right = new Vector3d();
    private final Vector3d left = new Vector3d();
    private boolean present;

    void capture(float heading, double rx, double ry, double rz, double lx, double ly, double lz) {
        right.set(rx, ry, rz).rotateY(heading);
        left.set(lx, ly, lz).rotateY(heading);
        present = true;
    }

    boolean present() {
        return present;
    }

    void clear() {
        present = false;
    }

    Vector3d right(float heading) {
        return right.rotateY(-heading, new Vector3d());
    }

    Vector3d left(float heading) {
        return left.rotateY(-heading, new Vector3d());
    }
}
