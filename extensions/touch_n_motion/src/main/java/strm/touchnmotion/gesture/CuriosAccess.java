package strm.touchnmotion.gesture;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** Cache the complete Curios API, but read a fresh inventory on every check. */
final class CuriosAccess {
    private final Method inventoryOf;
    private final Method resolve;
    private final Method curiosOf;
    private final Method stacksOf;
    private final Method slotsOf;
    private final Method stackIn;

    CuriosAccess(Class<?> living) throws ReflectiveOperationException {
        this(living, Class.forName("top.theillusivec4.curios.api.CuriosApi"),
                Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler"),
                Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler"));
    }

    CuriosAccess(Class<?> living, Class<?> api, Class<?> handler, Class<?> slot)
            throws NoSuchMethodException {
        inventoryOf = api.getMethod("getCuriosInventory", living);
        // Forge returns LazyOptional, NeoForge returns Optional directly.
        Class<?> result = inventoryOf.getReturnType();
        resolve = result == Optional.class ? null : result.getMethod("resolve");
        curiosOf = handler.getMethod("getCurios");
        stacksOf = slot.getMethod("getStacks");
        Class<?> items = stacksOf.getReturnType();
        slotsOf = items.getMethod("getSlots");
        stackIn = items.getMethod("getStackInSlot", int.class);
    }

    int changes(Object player, Map<String, List<String>> previous, Map<String, Integer> places,
                boolean queue, Function<Object, String> describe) throws ReflectiveOperationException {
        Object result = inventoryOf.invoke(null, player);
        Optional<?> contents = (Optional<?>) (resolve == null ? result : resolve.invoke(result));
        Object inventory = contents.orElse(null);
        if (inventory == null) return 0;
        int changed = 0;
        for (Map.Entry<?, ?> slot : ((Map<?, ?>) curiosOf.invoke(inventory)).entrySet()) {
            String id = String.valueOf(slot.getKey());
            List<String> now = read(slot.getValue(), describe);
            List<String> was = previous.put(id, now);
            Integer place = places.get(id);
            if (queue && place != null && GestureMath.equipped(was == null ? List.of() : was, now)) {
                changed |= 1 << place;
            }
        }
        return changed;
    }

    private List<String> read(Object slot, Function<Object, String> describe) throws ReflectiveOperationException {
        Object stacks = stacksOf.invoke(slot);
        List<String> now = new ArrayList<>();
        int count = (int) slotsOf.invoke(stacks);
        for (int i = 0; i < count; i++) now.add(describe.apply(stackIn.invoke(stacks, i)));
        return now;
    }
}
