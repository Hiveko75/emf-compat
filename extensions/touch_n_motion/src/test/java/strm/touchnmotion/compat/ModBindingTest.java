package strm.touchnmotion.compat;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ModBindingTest {
    @Test
    void failuresNeverLeaveHalfResolvedState() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        ModBinding<Method> binding = new ModBinding<>(() -> {
            if (calls.incrementAndGet() == 1) throw new NoSuchMethodException();
            return String.class.getMethod("length");
        });
        assertThrows(NoSuchMethodException.class, binding::get);
        assertEquals(3, binding.get().invoke("abc"));
        assertSame(binding.get(), binding.get());
        assertEquals(2, calls.get());
    }

    @Test
    void simultaneousLookupsShareTheCompletedValue() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        ModBinding<Object> binding = new ModBinding<>(() -> {
            calls.incrementAndGet();
            return new Object();
        });
        var tasks = java.util.stream.IntStream.range(0, 24)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> ModBinding.optional(binding::get))).toList();
        Object first = tasks.get(0).get(5, TimeUnit.SECONDS);
        assertNotNull(first);
        for (var task : tasks) assertSame(first, task.get(5, TimeUnit.SECONDS));
        assertEquals(1, calls.get());
    }

    @Test
    void optionalLookupsHandleAbsentAndIncompatibleMods() {
        assertNull(ModBinding.optional(() -> { throw new ClassNotFoundException(); }));
        assertNull(ModBinding.optional(() -> { throw new NoClassDefFoundError(); }));
        assertNull(ModBinding.optional(() -> { throw new SecurityException(); }));
        assertThrows(NullPointerException.class, () -> new ModBinding<>(() -> null).get());
    }

    @Test
    void implementationChangesDoNotReuseTheFirstMethod() throws Exception {
        var binding = ModBinding.perType(type -> type.getMethod("length"));
        assertEquals(1, binding.get(String.class).invoke("a"));
        var error = assertThrows(IllegalStateException.class, () -> binding.get(Object.class));
        assertInstanceOf(NoSuchMethodException.class, error.getCause());
        assertEquals(2, binding.get(StringBuilder.class).invoke(new StringBuilder("ab")));
        assertSame(binding.get(String.class), binding.get(String.class));
    }
}
