package strm.touchnmotion.plantreach;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Select the closest reachable point across all candidate boxes for one arm. */
final class CanopySearch {
    record Surface(Vec3 point, AABB box) {}

    private static final double SPREAD = Math.toRadians(32);
    private final Vec3 from, hanging, centre, side, ahead, previous;
    private final AABB footprint;
    private final double reach;
    private double bestDistance = Double.MAX_VALUE;
    private Surface best;

    CanopySearch(Vec3 from, Vec3 hanging, Vec3 centre, Vec3 side, Vec3 ahead, Vec3 previous, AABB footprint) {
        this.from = from;
        this.hanging = hanging;
        this.centre = centre;
        this.side = side;
        this.ahead = ahead;
        this.previous = previous;
        this.footprint = footprint;
        reach = from.distanceTo(hanging);
    }

    Surface best() {
        return best;
    }

    void consider(AABB box, boolean whole, double lowest, double highest, double inset) {
        double y = Math.min(highest, box.maxY - inset);
        if (y < lowest || y < box.minY) return;
        if (whole) {
            field(box, y);
            return;
        }
        var edge = CanopyContact.edge(from.x, from.y, from.z, reach,
                box.minX, box.maxX, box.minY, y, box.minZ, box.maxZ);
        if (edge != null && offer(new Vec3(edge.x(), edge.y(), edge.z()), box)) return;
        // A blocked rim still allows other points on the canopy at full arm length.
        for (var point : CanopyContact.points(from.x, from.z, from.y - y, reach,
                box.minX + 1e-5, box.maxX - 1e-5, box.minZ + 1e-5, box.maxZ - 1e-5,
                hanging.x + side.x * .3, hanging.z + side.z * .3)) {
            offer(new Vec3(point.x(), y, point.z()), box);
        }
    }

    private void field(AABB box, double top) {
        // Limit the spread over ripe crops. Beyond the field end the arm falls instead of chasing a corner.
        double y = Math.max(box.minY, Math.min(top, from.y - reach * Math.cos(SPREAD)));
        double flat = reach * reach - (from.y - y) * (from.y - y);
        if (flat < 0) return;
        double x = from.x + side.x * Math.sqrt(flat), z = from.z + side.z * Math.sqrt(flat);
        if (x > box.minX && x < box.maxX && z > box.minZ && z < box.maxZ) {
            // Trailing through crops must not start a braced stance.
            offer(new Vec3(x, y, z), null);
        }
    }

    /** A valid rim takes precedence on this box, even if a different box is closer. */
    private boolean offer(Vec3 point, AABB box) {
        boolean inside = footprint.contains(point.x, (footprint.minY + footprint.maxY) * .5, point.z);
        if (!CanopyContact.acceptable(inside, point.subtract(centre).dot(side),
                point.subtract(from).dot(ahead))) return false;
        double distance = point.distanceTo(hanging);
        if (previous != null) distance += point.distanceTo(previous) * .05;
        if (distance < bestDistance) {
            best = new Surface(point, box);
            bestDistance = distance;
        }
        return true;
    }
}
