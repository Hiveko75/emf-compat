package strm.emfcompat.equipments.compat;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/** Failure to access one optional model must not disable later model classes. */
final class ShellPart<T> {
    private final Class<T> part;
    private final Consumer<Throwable> failure;
    private final ClassValue<AtomicReference<Field>> fields = new ClassValue<>() {
        @Override
        protected AtomicReference<Field> computeValue(Class<?> type) {
            try {
                return new AtomicReference<>(type.getField("tortoiseShell"));
            } catch (NoSuchFieldException | SecurityException | LinkageError unavailable) {
                failure.accept(unavailable);
                return new AtomicReference<>();
            }
        }
    };

    ShellPart(Class<T> part, Consumer<Throwable> failure) {
        this.part = part;
        this.failure = failure;
    }

    T read(Object model) {
        AtomicReference<Field> binding = fields.get(model.getClass());
        Field field = binding.get();
        if (field == null) return null;
        try {
            return part.cast(field.get(model));
        } catch (IllegalAccessException | ClassCastException | LinkageError unavailable) {
            if (binding.compareAndSet(field, null)) failure.accept(unavailable);
            return null;
        }
    }
}
