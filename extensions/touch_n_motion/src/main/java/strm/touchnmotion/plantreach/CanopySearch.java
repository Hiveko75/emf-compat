package strm.touchnmotion.plantreach;

import org.joml.Vector3d;

/** Select the closest reachable point across all candidate boxes for one arm. */
final class CanopySearch {
    record Bounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        boolean contains(double x, double z) {
            return minX <= x && x < maxX && minZ <= z && z < maxZ && minY < maxY;
        }
    }

    record Surface(Vector3d point, Bounds box) {}

    private static final double SPREAD = Math.toRadians(32);
    private final Vector3d from, hanging, centre, side, ahead, previous;
    private final Bounds footprint;
    private final double reach;
    private double bestDistance = Double.MAX_VALUE;
    private Surface best;

    CanopySearch(Vector3d from, Vector3d hanging, Vector3d centre, Vector3d side, Vector3d ahead, Vector3d previous, Bounds footprint) {
        this.from = from;
        this.hanging = hanging;
        this.centre = centre;
        this.side = side;
        this.ahead = ahead;
        this.previous = previous;
        this.footprint = footprint;
        reach = from.distance(hanging);
    }

    Surface best() {
        return best;
    }

    void consider(Bounds box, boolean whole, double lowest, double highest, double inset) {
        double y = Math.min(highest, box.maxY - inset);
        if (y < lowest || y < box.minY) return;
        if (whole) {
            field(box, y);
            return;
        }
        var edge = CanopyContact.edge(from.x, from.y, from.z, reach,
                box.minX, box.maxX, box.minY, y, box.minZ, box.maxZ);
        if (edge != null && offer(new Vector3d(edge.x(), edge.y(), edge.z()), box)) return;
        // A blocked rim still allows other points on the canopy at full arm length.
        for (var point : CanopyContact.points(from.x, from.z, from.y - y, reach,
                box.minX + 1e-5, box.maxX - 1e-5, box.minZ + 1e-5, box.maxZ - 1e-5,
                hanging.x + side.x * .3, hanging.z + side.z * .3)) {
            offer(new Vector3d(point.x(), y, point.z()), box);
        }
    }

    private void field(Bounds box, double top) {
        // Limit the spread over ripe crops. Beyond the field end the arm falls instead of chasing a corner.
        double y = Math.max(box.minY, Math.min(top, from.y - reach * Math.cos(SPREAD)));
        double flat = reach * reach - (from.y - y) * (from.y - y);
        if (flat < 0) return;
        double x = from.x + side.x * Math.sqrt(flat), z = from.z + side.z * Math.sqrt(flat);
        if (x > box.minX && x < box.maxX && z > box.minZ && z < box.maxZ) {
            // Trailing through crops must not start a braced stance.
            offer(new Vector3d(x, y, z), null);
        }
    }

    private static double projection(Vector3d point, Vector3d origin, Vector3d axis) {
        return (point.x - origin.x) * axis.x + (point.y - origin.y) * axis.y + (point.z - origin.z) * axis.z;
    }

    /** A valid rim takes precedence on this box, even if a different box is closer. */
    private boolean offer(Vector3d point, Bounds box) {
        boolean inside = footprint.contains(point.x, point.z);
        if (!CanopyContact.acceptable(inside, projection(point, centre, side),
                projection(point, from, ahead))) return false;
        double distance = point.distance(hanging);
        if (previous != null) distance += point.distance(previous) * .05;
        if (distance < bestDistance) {
            best = new Surface(point, box);
            bestDistance = distance;
        }
        return true;
    }
}
