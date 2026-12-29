package strm.touchnmotion.blockuse.create;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class TrainAccessTest {
    static class Train {
        List<?> actors = List.of();
        public Map<String, Integer> getBlocks() { return Map.of("brake", 1); }
        public List<?> getActors() { return actors; }
    }

    static class Entity {
        final Train train = new Train();
        Object driver = Optional.of("player");
        public Object getControllingPlayer() { return driver; }
        public float toGlobalVector(Float value, float t) { return value + t; }
        public float getPassengerPosition(String rider, float t) { return rider.length() + t; }
        public Train getContraption() { return train; }
    }

    public static String getContraption() { return "own"; }
    public static String getControlsPos() { return "brake"; }

    static class Actor {
        public final String localPos;
        public final Object temporaryData;

        Actor(String pos, Object data) {
            localPos = pos;
            temporaryData = data;
        }
    }

    record Angle(float magnitude) {
        public float getValue(float t) { return magnitude * t; }
    }

    static class LeverAngles {
        private final Angle speed = new Angle(6);
        private final Angle steering = new Angle(-2);
        private Angle equipAnimation = new Angle(1);
    }

    private TrainAccess access() throws NoSuchMethodException {
        return new TrainAccess(Entity.class, getClass(), Float.class, String.class);
    }

    @Test
    void discoversCompleteApiAndKeepsLiveDriver() throws Exception {
        TrainAccess api = access();
        Entity entity = new Entity();
        assertSame(entity.train, api.contraption(entity));
        assertEquals(1, api.blocks(entity.train).get("brake"));
        assertTrue(api.drivenBy(entity, "player"));
        assertFalse(api.drivenBy(entity, "another"));
        entity.driver = Optional.empty();
        assertFalse(api.drivenBy(entity, "player"));
        entity.driver = "bad";
        assertFalse(api.drivenBy(entity, "player"));
        assertEquals("own", api.ownEntity());
        assertEquals("brake", api.ownControls());
        assertEquals(3.25f, api.global(entity, 3f, 0.25f));
        assertEquals(4.5f, api.passenger(entity, "name", 0.5f));
        assertThrows(NoSuchMethodException.class, () -> new TrainAccess(Entity.class, Object.class, Float.class, String.class));
    }

    @Test
    void samplesMatchingControlsAndNeverReturnsHalfAnAnimation() throws Exception {
        TrainAccess api = access();
        Train train = new Train();
        LeverAngles levers = new LeverAngles();
        train.actors = List.of(new Actor("other", null), new Actor("target", levers));
        assertEquals(6, levers.speed.magnitude());
        assertEquals(-2, levers.steering.magnitude());
        assertArrayEquals(new float[]{3, -1, 0.5f}, api.angles(train, "target", 0.5f, Function.identity()));
        levers.equipAnimation = null;
        assertArrayEquals(new float[]{0, 0, 1}, api.angles(train, "target", 0.5f, Function.identity()));
    }

    @Test
    void dataMayBeMissingOrIncompatible() throws Exception {
        TrainAccess api = access();
        Train train = new Train();
        train.actors = null;
        assertArrayEquals(new float[]{0, 0, 1}, api.angles(train, "target", 1f, Function.identity()));
        for (Object actor : List.of(new Object(), new Actor("other", null), new Actor("target", null),
                new Actor("target", "unrelated"))) {
            train.actors = List.of(actor);
            assertArrayEquals(new float[]{0, 0, 1}, api.angles(train, "target", 1f, Function.identity()));
        }
    }
}
