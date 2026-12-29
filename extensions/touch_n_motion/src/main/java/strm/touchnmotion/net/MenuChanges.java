package strm.touchnmotion.net;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Local menu inventory changes are transmitted as a 15-bit action sequence. */
final class MenuChanges<T> {
    private List<T> previous = List.of();
    private int sequence;

    int sequence() {
        return sequence;
    }

    void close() {
        previous = List.of();
    }

    void reset() {
        close();
        sequence = 0;
    }

    <S> void sample(List<S> slots, Function<S, T> item, BiPredicate<T, T> matches, UnaryOperator<T> copy) {
        if (unchanged(slots, item, matches)) return;
        List<T> next = new ArrayList<>(slots.size());
        for (S slot : slots) next.add(copy.apply(item.apply(slot)));
        if (!previous.isEmpty()) sequence = (sequence + 1) & 0x7FFF;
        previous = next;
    }

    private <S> boolean unchanged(List<S> slots, Function<S, T> item, BiPredicate<T, T> matches) {
        if (slots.size() != previous.size()) return false;
        for (int i = 0; i < slots.size(); i++) {
            if (!matches.test(previous.get(i), item.apply(slots.get(i)))) return false;
        }
        return true;
    }
}
