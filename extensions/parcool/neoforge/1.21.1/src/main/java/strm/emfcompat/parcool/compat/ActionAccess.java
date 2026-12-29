package strm.emfcompat.parcool.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/** ParCool 3 and 4 provide different classes under the same package names. */
final class ActionAccess {
    private static final ClassValue<ActionAccess> MEMBERS = new ClassValue<>() {
        @Override
        protected ActionAccess computeValue(Class<?> type) {
            return new ActionAccess(type);
        }
    };

    private final Class<?> type;
    private final ConcurrentHashMap<String, Method> getters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Method> interpolators = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Field> fields = new ConcurrentHashMap<>();

    private ActionAccess(Class<?> type) {
        this.type = type;
    }

    /** Resolve both overloaded get methods before exposing either of them. */
    static final class Registry {
        private final Method ability;
        private final Method action;
        private final Class<?> actions;

        Registry(Class<?> api, Class<?> player, Class<?> entry, Class<?> actions) throws NoSuchMethodException {
            ability = api.getMethod("get", player);
            action = api.getMethod("get", entry);
            this.actions = actions;
        }

        Object action(Object player, String name) throws ReflectiveOperationException {
            Object value = ability.invoke(null, player);
            if (value == null) throw new IllegalStateException("no parkourability");
            return action.invoke(value, actions.getField(name).get(null));
        }
    }

    @FunctionalInterface
    interface Resolver<T> {
        T load() throws ReflectiveOperationException;
    }

    /** Keep optional API families independent. Missing classes can become available on a later call. */
    static final class Lazy<T> {
        private final Resolver<T> resolver;
        private volatile T value;

        Lazy(Resolver<T> resolver) {
            this.resolver = resolver;
        }

        T get() throws ReflectiveOperationException {
            T current = value;
            return current == null ? resolve() : current;
        }

        private synchronized T resolve() throws ReflectiveOperationException {
            if (value == null) value = resolver.load();
            return value;
        }
    }

    private Method getter(String name) throws ReflectiveOperationException {
        Method method = getters.get(name);
        if (method == null) {
            method = type.getMethod(name);
            if ("getPositiveVec".equals(name)) method.setAccessible(true);
            getters.putIfAbsent(name, method);
        }
        return method;
    }

    static Object read(Object target, String name) throws ReflectiveOperationException {
        return MEMBERS.get(target.getClass()).getter(name).invoke(target);
    }

    static Object readAs(Class<?> api, Object target, String name) throws ReflectiveOperationException {
        return MEMBERS.get(api).getter(name).invoke(target);
    }

    static Object interpolate(Object target, String name, float partial) throws ReflectiveOperationException {
        ActionAccess access = MEMBERS.get(target.getClass());
        Method method = access.interpolators.get(name);
        if (method == null) {
            method = access.type.getMethod(name, float.class);
            access.interpolators.putIfAbsent(name, method);
        }
        return method.invoke(target, partial);
    }

    static Object field(Object target, String name) throws ReflectiveOperationException {
        ActionAccess access = MEMBERS.get(target.getClass());
        Field field = access.fields.get(name);
        if (field == null) {
            field = access.type.getDeclaredField(name);
            field.setAccessible(true);
            access.fields.putIfAbsent(name, field);
        }
        return field.get(target);
    }

    static Object property(Object target, String name) throws ReflectiveOperationException {
        Object property = field(target, name);
        return property == null ? null : read(property, "get");
    }
}
