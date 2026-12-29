package strm.touchnmotion.transport.aeronautics;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3f;
import strm.emfcompat.core.ik.IKFrame;
import strm.touchnmotion.interaction.SubLevels;
import java.util.List;
import java.util.UUID;
import strm.touchnmotion.interaction.Body;
import strm.touchnmotion.transport.*;

/** Optional Simulated physical strands: bounds first, then nearby segments, never block traversal. */
public final class AeronauticRopes {
    private static final class Holder {
        static final RopeAccess API = RopeAccess.load(Class::forName, Level.class);
    }

    public static final class Grip {
        final Level level;
        public final UUID id;
        final int count;
        private double coordinate, wanted;
        private Vec3 last, sampled;
        private float sampledFrame = Float.NaN;
        private double sampledCoordinate = Double.NaN;
        public Grip(Level level, UUID id, int segment, int count, double fraction, Vec3 point) {
            this.level = level;
            this.id = id;
            this.count = count;
            coordinate = wanted = segment + fraction;
            last = point;
        }
        public boolean valid() { return sample() != null; }
        public void retarget(Grip next) {
            if (level == next.level && id.equals(next.id) && count == next.count) wanted = next.coordinate;
        }
        public void advance(double dt) { coordinate = RopePoseMath.slide(coordinate, wanted, dt); }
        /** Geometry is read once per rendered frame and grip coordinate, including armour copies. */
        private Vec3 sample() {
            float frame = traben.entity_model_features.models.animation.state.EMFState.getFrameCounter();
            if (sampledFrame == frame && sampledCoordinate == coordinate) return sampled;
            sampledFrame = frame;
            sampledCoordinate = coordinate;
            RopeAccess api = Holder.API;
            if (api == null) return sampled = null;
            var p = api.vertices(level, id);
            if (p.size() != count || count < 2) return sampled = null;
            Vector3d a = RopePoseMath.sample(count, coordinate, i -> position(p.get(i)));
            return sampled = last = new Vec3(a.x, a.y, a.z);
        }
        public Vec3 world() {
            Vec3 point = sample();
            return point == null ? last : point;
        }
    }
    public static SupportSearch.Contact find(AbstractClientPlayer player, IKFrame frame, List<SubLevels.Space> spaces, boolean right) {
        return find(player, frame, spaces, right, .25);
    }
    public static SupportSearch.Contact find(AbstractClientPlayer player, IKFrame frame, List<SubLevels.Space> spaces, boolean right, double rise) {
        RopeAccess api = Holder.API;
        if (api == null) return null;
        Vector3f shoulder = new Vector3f(right ? -5 : 5, 2, 0);
        Vec3 from = frame.jointWorld(shoulder);
        Vector3d wanted = new Vector3d(from.x, from.y + rise, from.z);
        SupportSearch.Contact best = null;
        double score = Double.POSITIVE_INFINITY;
        var area = player.getBoundingBox().inflate(1.1);
        for (Object s : api.strands(player.level())) {
            if (!(api.bounds(s) instanceof net.minecraft.world.phys.AABB box) || !box.intersects(area)) continue;
            List<?> p = api.points(s);
            for (int i = 0; i + 1 < p.size(); i++) {
                Vector3d a = position(p.get(i)), b = position(p.get(i + 1));
                if (a.distanceSquared(b) < .0025) continue;
                double fraction = RopePoseMath.fraction(a, b, wanted);
                Vector3d point = new Vector3d(a).lerp(b, fraction);
                Vec3 world = new Vec3(point.x, point.y, point.z);
                Vector3f model = Body.model(frame, world);
                if (world.y < player.getY() + .7 || !RopePoseMath.reachable(model, shoulder, right)
                        || !RopePoseMath.beside(model, false)) continue;
                double distance = point.distance(wanted);
                if (distance < score && SupportSearch.clear(player, from, world, spaces)) {
                    score = distance;
                    var grip = new Grip(player.level(), api.id(s), i, p.size(), fraction, world);
                    best = new SupportSearch.Contact(SubLevels.WORLD, null, world, Vec3.ZERO, false, grip);
                }
            }
        }
        return best;
    }
    private static Vector3d position(Object point) {
        return Holder.API.position(point, strm.touchnmotion.platform.Platform.partialTick(false));
    }
}
