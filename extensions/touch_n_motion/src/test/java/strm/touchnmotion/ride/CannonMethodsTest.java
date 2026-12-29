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
        public Tile getOrientationRestraints() { return this; }
        public void setRestraint(Tile tile) {}
        public Tile rotated(String direction) { return this; }
        public float minYawDeg() { return 45f; }
        public Quaternionf clamp(Quaternionf value) { return value; }
        public Quaternionf getLocalOrientation(float ticks) { return new Quaternionf(); }
        public void setLocalOrientation(Quaternionf value) {}
        public void snapToWantedRotationInstantly() {}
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
