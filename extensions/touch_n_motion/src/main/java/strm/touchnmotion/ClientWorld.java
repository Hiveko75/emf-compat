package strm.touchnmotion;

/** Keep the tick's level change and the loader's disconnect cleanup in the same order. */
final class ClientWorld {
    private final Runnable cleanup;
    private Object level;

    ClientWorld(Runnable cleanup) {
        this.cleanup = cleanup;
    }

    synchronized void observe(Object current) {
        if (current == level) return;
        disconnect();
        level = current;
    }

    synchronized void disconnect() {
        level = null;
        cleanup.run();
    }
}
