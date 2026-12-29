package strm.touchnmotion.transport.aeronautics;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RopeAccessTest {
    static class Manager {
        private Rope current;

        void replace(Rope strand) { current = strand; }
        public static Manager getOrCreate(Manager level) { return level; }
        public List<Rope> getAllStrands() { return current == null ? List.of() : List.of(current); }
        public Rope getStrand(UUID id) {
            return current != null && id.equals(current.id) ? current : null;
        }
    }

    static class Rope {
        private final UUID id = UUID.randomUUID();
        private final List<Point> points;

        Rope(List<Point> points) { this.points = points; }
        public List<Point> getPoints() { return points; }
        public UUID getUuid() { return id; }
        public String getBounds() { return "area"; }
    }

    static class Point {
        public Vector3d renderPos(float tick, Vector3d out) { return out.set(1, tick, 3); }
    }

    private static Class<?> find(String name) throws ClassNotFoundException {
        return switch (name) {
            case "dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientLevelRopeManager" -> Manager.class;
            case "dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand" -> Rope.class;
            case "dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint" -> Point.class;
            default -> throw new ClassNotFoundException(name);
        };
    }

    @Test
    void gripReadsTheCurrentLevelAndDropsRemovedStrands() {
        RopeAccess api = RopeAccess.load(RopeAccessTest::find, Manager.class);
        assertNotNull(api);
        Manager level = new Manager();
        assertFalse(api.strands(level).iterator().hasNext());
        Rope rope = new Rope(List.of(new Point(), new Point()));
        level.replace(rope);
        assertSame(rope, api.strands(level).iterator().next());
        assertEquals("area", api.bounds(rope));
        assertEquals(rope.id, api.id(rope));
        assertSame(rope.points, api.points(rope));
        assertSame(rope.points, api.vertices(level, rope.id));
        assertTrue(api.vertices(new Manager(), rope.id).isEmpty());
        level.replace(null);
        assertTrue(api.vertices(level, rope.id).isEmpty());
        Rope empty = new Rope(null);
        level.replace(empty);
        assertTrue(api.vertices(level, empty.id).isEmpty());
    }

    @Test
    void samplesUseFreshPositionsAndSurfaceBrokenRenderers() {
        RopeAccess api = RopeAccess.load(RopeAccessTest::find, Manager.class);
        assertNotNull(api);
        Point point = new Point();
        Vector3d first = api.position(point, .25f);
        assertEquals(new Vector3d(1, .75, 3), api.position(point, .75f));
        assertEquals(new Vector3d(1, .25, 3), first);
        Point broken = new Point() {
            @Override
            public Vector3d renderPos(float tick, Vector3d out) { throw new IllegalStateException(); }
        };
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> api.position(broken, 0));
        assertTrue(error.getMessage().contains("renderPos"));
    }

    @Test
    void missingOrIncompatibleApisCannotPublishHalfOfTheMethods() {
        assertNull(RopeAccess.load(name -> { throw new ClassNotFoundException(name); }, Manager.class));
        assertNull(RopeAccess.load(RopeAccessTest::find, Object.class));
        assertNull(RopeAccess.load(name -> name.endsWith("ClientRopePoint") ? Object.class : find(name), Manager.class));
        assertNull(RopeAccess.load(name -> { throw new NoClassDefFoundError(name); }, Manager.class));
    }
}
