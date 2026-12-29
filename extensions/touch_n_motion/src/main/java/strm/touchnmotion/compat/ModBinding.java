package strm.touchnmotion.compat;

import java.util.Objects;

/**
 * Resolve an optional API on first use, publishing all of its members together.
 * The hot path needs only a volatile read. A failed required lookup propagates to
 * the caller's failure policy and never publishes an incomplete set of handles.
 */
public final class ModBinding<T> {
    @FunctionalInterface
    public interface Classes {
        Class<?> find(String name) throws ClassNotFoundException;
    }

    @FunctionalInterface
    public interface Lookup<T> {
        T resolve() throws ReflectiveOperationException;
    }

    @FunctionalInterface
    public interface Member<T> {
        T resolve(Class<?> type) throws ReflectiveOperationException;
    }

    private final Lookup<T> lookup;
    private volatile T value;

    public ModBinding(Lookup<T> lookup) {
        this.lookup = Objects.requireNonNull(lookup);
    }

    public T get() throws ReflectiveOperationException {
        T current = value;
        return current != null ? current : resolve();
    }

    private synchronized T resolve() throws ReflectiveOperationException {
        if (value == null) value = Objects.requireNonNull(lookup.resolve());
        return value;
    }

    /** For stable, optional classes only. No repeated failures in the render loop. */
    public static <T> T optional(Lookup<T> lookup) {
        try {
            return lookup.resolve();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return null;
        }
    }

    /** A missing member on one implementation must not poison another implementation. */
    public static <T> ClassValue<T> perType(Member<T> member) {
        return new ClassValue<>() {
            @Override
            protected T computeValue(Class<?> type) {
                try {
                    return member.resolve(type);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
    }
}
