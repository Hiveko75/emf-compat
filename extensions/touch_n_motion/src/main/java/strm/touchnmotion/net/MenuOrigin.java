package strm.touchnmotion.net;

/** Match one accepted block click with at most one screen opening. */
final class MenuOrigin<T> {
    private static final int OPENED_TICKS = 20;
    private T pending;
    private long usedAt;
    private T current;
    private int menuId = -1;

    void used(T block, long tick) {
        pending = block;
        usedAt = tick;
    }

    boolean watch(int id, long tick) {
        if (id == menuId) return false;
        menuId = id;
        if (id < 0) {
            current = null;
            return false;
        }
        current = tick >= usedAt && tick - usedAt <= OPENED_TICKS ? pending : null;
        pending = null;
        return true;
    }

    T current() {
        return current;
    }

    void reset() {
        menuId = -1;
        pending = null;
        current = null;
        usedAt = 0;
    }
}
