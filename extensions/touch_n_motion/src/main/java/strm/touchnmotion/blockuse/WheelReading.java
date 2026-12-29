package strm.touchnmotion.blockuse;

import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;

/** Resolve inherited public methods too, including wheel APIs supplied by interfaces. */
final class WheelReading {
    private final String name;
    private final ClassValue<AtomicReference<Method>> methods = new ClassValue<>() {
        @Override
        protected AtomicReference<Method> computeValue(Class<?> type) {
            try {
                return new AtomicReference<>(type.getMethod(name, float.class));
            } catch (ReflectiveOperationException | LinkageError | SecurityException unavailable) {
                warn(type, unavailable);
                return new AtomicReference<>();
            }
        }
    };

    WheelReading(String name) {
        this.name = name;
    }

    Float read(Object entity, float partial) {
        if (entity == null) return null;
        AtomicReference<Method> binding = methods.get(entity.getClass());
        Method method = binding.get();
        if (method == null) return null;
        try {
            Object value = method.invoke(entity, partial);
            if (!(value instanceof Number number)) return null;
            float angle = number.floatValue();
            return Float.isFinite(angle) ? angle : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            if (binding.compareAndSet(method, null)) warn(entity.getClass(), failure);
            return null;
        }
    }

    private void warn(Class<?> type, Throwable error) {
        LoggerFactory.getLogger("EMFCompatBlockUse").warn("[BlockUse] cannot read {} on {}", name, type.getName(), error);
    }
}
