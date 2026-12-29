package strm.touchnmotion.blockuse;

import org.slf4j.LoggerFactory;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A value of an optional mod's object, by name: a no-argument method, or else a field, of the
 * object's class or one it extends, public or not - or a method taking the arguments given
 * ({@link #call}). Found once for a class; a failure is logged once and {@code null} from then on.
 *
 * <p>A class that names another mod's types in its members (a ComputerCraft peripheral) cannot be
 * looked through without that mod - a {@code LinkageError}: the class it extends is tried next.</p>
 */
public final class ModAccess {

    private final String name;
    /** The method's parameters; {@code null} for a no-argument method or a field. */
    private final Class<?>[] parameters;
    // A failed call disables only this member on that class. ClassValue does not retain unloaded mods.
    private final ClassValue<AtomicReference<AccessibleObject>> members = new ClassValue<>() {
        @Override
        protected AtomicReference<AccessibleObject> computeValue(Class<?> type) {
            return new AtomicReference<>(find(type));
        }
    };

    public ModAccess(String name) {
        this.name = name;
        this.parameters = null;
    }

    /** A method taking these parameters, called with {@link #call}. */
    public ModAccess(String name, Class<?>... parameters) {
        this.name = name;
        this.parameters = parameters == null ? null : parameters.clone();
    }

    public Object read(Object target) {
        return call(target);
    }

    /** The method called on {@code target} with {@code arguments}, or the field read; {@code null} when there is none. */
    public Object call(Object target, Object... arguments) {
        if (target == null) return null;
        var binding = members.get(target.getClass());
        var member = binding.get();
        if (member == null) return null;
        try {
            return member instanceof Method method ? method.invoke(target, arguments) : ((Field) member).get(target);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (binding.compareAndSet(member, null)) {
                LoggerFactory.getLogger("EMFCompatBlockUse").warn("[BlockUse] cannot read {} on {}", name, target.getClass().getName(), e);
            }
            return null;
        }
    }

    private AccessibleObject find(Class<?> type) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Method method = c.getDeclaredMethod(name, parameters == null ? new Class<?>[0] : parameters);
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            }
            if (parameters != null) continue;
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            }
        }
        return null;
    }

    /** Whether {@code type} is, extends or implements the class named. */
    public static boolean is(Class<?> type, String className) {
        return IS.computeIfAbsent(className, ModAccess::hierarchy).get(type);
    }

    /** Asked for every block a foot's ray lands on: the walk up the class is done once for each. */
    private static final ConcurrentHashMap<String, ClassValue<Boolean>> IS = new ConcurrentHashMap<>();

    private static ClassValue<Boolean> hierarchy(String name) {
        return new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                return walk(type, name);
            }
        };
    }

    private static boolean walk(Class<?> type, String className) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            if (c.getName().equals(className)) return true;
            for (Class<?> i : c.getInterfaces()) if (walk(i, className)) return true;
        }
        return false;
    }
}
