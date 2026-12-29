package strm.touchnmotion.ride;

import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class CannonMethodsTest {
    static final class Boat {
        Tile cannon;
        public Tile getInternalCannon() { return cannon; }
    }

    static final class Tile {
        boolean blocked, reversed, snapped;
        float yaw = 45f;
        Quaternionf orientation = new Quaternionf();
        public Tile getOrientationRestraints() { return this; }
        public void setRestraint(Tile tile) { reversed = true; }
        public Tile rotated(String direction) {
            var target = new Tile();
            target.yaw = direction.equals("reverse") ? -135f : yaw;
            target.blocked = blocked;
            return target;
        }
        public float minYawDeg() { return yaw; }
        public Quaternionf clamp(Quaternionf value) { return blocked ? value.rotationY(1f) : value; }
        public Quaternionf getLocalOrientation(float ticks) { return orientation; }
        public void setLocalOrientation(Quaternionf value) { orientation = value; }
        public void snapToWantedRotationInstantly() { snapped = true; }
    }

    @Test
    void onlyTheServerTurnsAnObstructedBarrel() throws Exception {
        var methods = CannonMethods.forDirection(String.class).get(Tile.class);
        var tile = new Tile();
        methods.turn(tile, new String[]{"straight"}, false);
        assertFalse(tile.reversed);
        String[] directions = {"straight", "reverse"};
        methods.turn(tile, directions, false);
        assertTrue(tile.reversed);
        assertFalse(tile.snapped);
        tile.blocked = true;
        methods.turn(tile, directions, true);
        assertFalse(tile.snapped);
        methods.turn(tile, directions, false);
        assertTrue(tile.snapped);
        assertEquals(1f, Math.abs(tile.orientation.y), .0001f);
    }

    @Test
    void retriesAnEmptyBoatThenClaimsExactlyOnce() throws Exception {
        var map = Collections.synchronizedMap(new WeakHashMap<Boat, Boolean>());
        var boat = new Boat();
        assertNull(CannonMethods.claim(boat, map));
        assertTrue(map.isEmpty());
        boat.cannon = new Tile();
        assertSame(boat.cannon, CannonMethods.claim(boat, map));
        assertNull(CannonMethods.claim(boat, map));
        assertThrows(IllegalStateException.class, () -> CannonMethods.CANNON.get(String.class));
    }

    @Test
    void bothThreadsSeeTheSameCompleteLookup() throws Exception {
        var cache = CannonMethods.forDirection(String.class);
        var pool = Executors.newFixedThreadPool(2);
        var gate = new CountDownLatch(1);
        try {
            var first = pool.submit(() -> { gate.await(); return cache.get(Tile.class); });
            var second = pool.submit(() -> { gate.await(); return cache.get(Tile.class); });
            gate.countDown();
            var methods = first.get(5, TimeUnit.SECONDS);
            assertSame(methods, second.get(5, TimeUnit.SECONDS));
            var tile = new Tile();
            assertSame(tile, methods.restraintOf().invoke(tile));
            assertEquals(45f, methods.minYaw().invoke(tile));
            assertNotNull(methods.snap());
            assertThrows(IllegalStateException.class, () -> cache.get(Object.class));
            assertThrows(IllegalStateException.class, () -> CannonMethods.forDirection(Integer.class).get(Tile.class));
        } finally {
            pool.shutdownNow();
        }
    }
}
