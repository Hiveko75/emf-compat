package strm.touchnmotion.interaction;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import strm.touchnmotion.compat.ModBinding;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SableAccessTest {
    public static final Helper HELPER = new Helper();

    static class Helper {
        public Craft getContaining(Craft level, String pos) { return "plot".equals(pos) ? level : null; }
        public List<Craft> getAllIntersecting(Craft level, Bounds bounds) {
            return bounds.hits() ? List.of(level) : List.of();
        }
    }

    interface Bounds {
        boolean hits();
    }

    static class Box implements Bounds {
        private final int distance;

        public Box(int distance) {
            if (distance < 0) throw new IllegalArgumentException();
            this.distance = distance;
        }

        public boolean hits() { return distance < 10; }
    }

    static class Craft {
        private boolean gone;
        void remove() { gone = true; }
        public boolean isRemoved() { return gone; }
        public Pose logicalPose() { return new Pose(10); }
        public Pose renderPose(float tick) { return new Pose(10 + tick); }
    }

    static class Pose {
        private final double offset;

        Pose(double offset) { this.offset = offset; }
        public Double transformPosition(Double p) { return offset + 2 * p; }
        public Double transformPositionInverse(Double p) { return (p - offset) / 2; }
        public Double transformNormal(Double n) { return n * 2; }
        public Double transformNormalInverse(Double n) { return n / 2; }
        public Vec3 transformPosition(Vec3 p) { return p.scale(2).add(offset, 0, 0); }
        public Vec3 transformPositionInverse(Vec3 p) { return p.subtract(offset, 0, 0).scale(.5); }
        public Vec3 transformNormal(Vec3 n) { return n.scale(2); }
        public Vec3 transformNormalInverse(Vec3 n) { return n.scale(.5); }
    }

    static class Rider {
        private Object riding;
        void track(Object sub) { riding = sub; }
        public Object sable$getTrackingSubLevel() { return riding; }
    }

    private static Class<?> find(String name) throws ClassNotFoundException {
        return switch (name) {
            case "dev.ryanhcode.sable.Sable" -> SableAccessTest.class;
            case "dev.ryanhcode.sable.companion.math.BoundingBox3d" -> Box.class;
            case "dev.ryanhcode.sable.companion.math.BoundingBox3dc" -> Bounds.class;
            case "dev.ryanhcode.sable.companion.math.Pose3dc" -> Pose.class;
            case "dev.ryanhcode.sable.sublevel.ClientSubLevel", "dev.ryanhcode.sable.sublevel.SubLevel" -> Craft.class;
            case "dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension" -> Rider.class;
            default -> throw new ClassNotFoundException(name);
        };
    }

    private static SableAccess<Double> load(ModBinding.Classes types) {
        return SableAccess.load(types, Craft.class, String.class, int.class, Double.class);
    }

    @Test
    void retainedContactsUseLogicalAndRenderTransformsInTheCorrectSpace() {
        var api = SableAccess.load(SableAccessTest::find, Craft.class, String.class, int.class, Vec3.class);
        assertNotNull(api);
        var craft = new Craft();
        var space = new SubLevels.Space(api.renderPose(craft, .25f), craft, api);
        var later = new SubLevels.Space(api.renderPose(craft, .75f), craft, api);
        assertTrue(space.same(later));
        assertFalse(space.same(null));
        assertFalse(space.same(SubLevels.WORLD));
        assertTrue(space.valid());
        assertFalse(space.isWorld());
        var point = new Vec3(2, 1, -3);
        assertEquals(new Vec3(14.25, 2, -6), space.toWorld(point));
        assertEquals(new Vec3(14.75, 2, -6), later.toWorld(point));
        assertEquals(point, space.toLocal(space.toWorld(point)));
        assertEquals(new Vec3(14, 2, -6), space.tickToWorld(point));
        assertEquals(point, space.tickToLocal(space.tickToWorld(point)));
        assertEquals(point.scale(2), space.tickDirectionToWorld(point));
        assertEquals(point.scale(2), space.directionToWorld(point));
        assertEquals(point, space.directionToLocal(space.directionToWorld(point)));
        craft.remove();
        assertFalse(space.valid());
    }

    @Test
    void renderPoseChangesWithPartialTickAndLogicalPoseStaysIndependent() {
        SableAccess<Double> api = load(SableAccessTest::find);
        assertNotNull(api);
        Craft craft = new Craft();
        Object pose = api.renderPose(craft, .25f);
        assertEquals(14.25, api.toWorld(pose, 2.0), 1e-8);
        assertEquals(2.0, api.toLocal(pose, 14.25), 1e-8);
        assertEquals(4.0, api.normalToWorld(pose, 2.0), 1e-8);
        assertEquals(2.0, api.normalToLocal(pose, 4.0), 1e-8);
        assertEquals(14.75, api.toWorld(api.renderPose(craft, .75f), 2.0), 1e-8);
        assertEquals(14, api.toWorld(api.logicalPose(craft), 2.0), 1e-8);
    }

    @Test
    void checksClientCraftAndTrackingOwnerOnEachRead() {
        SableAccess<Double> api = load(SableAccessTest::find);
        assertNotNull(api);
        Rider rider = new Rider();
        Craft craft = new Craft();
        assertNull(api.tracking(craft));
        assertNull(api.tracking(rider));
        rider.track("server");
        assertNull(api.tracking(rider));
        rider.track(craft);
        assertSame(craft, api.tracking(rider));
        assertFalse(api.removed(craft));
        craft.remove();
        assertTrue(api.removed(craft));
        rider.track(null);
        assertNull(api.tracking(rider));
    }

    @Test
    void missingTrackingDoesNotDisableFindingSupportByPosition() {
        SableAccess<Double> api = load(name -> {
            if (name.endsWith("EntityMovementExtension")) throw new ClassNotFoundException(name);
            return find(name);
        });
        assertNotNull(api);
        Craft craft = new Craft();
        assertNull(api.tracking(new Rider()));
        assertSame(craft, api.containing(craft, "plot"));
        assertNull(api.containing(craft, "world"));
        assertSame(craft, api.around(craft, 5).iterator().next());
        assertFalse(api.around(craft, 50).iterator().hasNext());
    }

    @Test
    void missingRequiredMembersDisableTheIntegration() {
        assertNull(load(name -> { throw new ClassNotFoundException(name); }));
        assertNull(load(name -> name.endsWith("Pose3dc") ? Object.class : find(name)));
        assertNull(load(name -> { throw new NoClassDefFoundError(name); }));
        assertNull(load(name -> { throw new SecurityException(name); }));
    }

    @Test
    void apiFailuresIdentifyTheOperation() {
        SableAccess<Double> api = load(SableAccessTest::find);
        assertNotNull(api);
        Craft broken = new Craft() {
            @Override
            public boolean isRemoved() { throw new IllegalStateException(); }
        };
        IllegalStateException box = assertThrows(IllegalStateException.class, () -> api.around(broken, -1));
        assertTrue(box.getMessage().contains("bounding box"));
        IllegalStateException method = assertThrows(IllegalStateException.class, () -> api.removed(broken));
        assertTrue(method.getMessage().contains("isRemoved"));
    }
}
