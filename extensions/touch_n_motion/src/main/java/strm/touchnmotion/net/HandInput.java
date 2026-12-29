package strm.touchnmotion.net;

import java.util.Objects;

/** The comparison needs value equality for positions and details, independent of the loader codec. */
interface HandInput {
    int flags();
    int entity();
    int key();
    int drive();
    int menu();
    int actions();
    Object block();
    Object drivePos();
    Object menuPos();
    Object throttle();
    Object typing();
    Object details();
    int face();
    double hitX();
    double hitY();
    double hitZ();

    static boolean sameControls(HandInput a, HandInput b) {
        return a.flags() == b.flags()
                && a.entity() == b.entity()
                && a.key() == b.key()
                && a.drive() == b.drive()
                && a.menu() == b.menu()
                && a.actions() == b.actions()
                && sameTargets(a, b);
    }

    private static boolean sameTargets(HandInput a, HandInput b) {
        return Objects.equals(a.block(), b.block())
                && Objects.equals(a.drivePos(), b.drivePos())
                && Objects.equals(a.menuPos(), b.menuPos())
                && Objects.equals(a.throttle(), b.throttle())
                && Objects.equals(a.typing(), b.typing())
                && Objects.equals(a.details(), b.details());
    }

    static boolean sameHit(HandInput a, HandInput b) {
        return a.face() == b.face() && a.hitX() == b.hitX() && a.hitY() == b.hitY() && a.hitZ() == b.hitZ();
    }

    static boolean due(boolean changed, HandInput current, HandInput sent, int elapsed, int lookTicks, int refreshTicks) {
        return changed || elapsed >= refreshTicks || elapsed >= lookTicks && !sameHit(current, sent);
    }
}
