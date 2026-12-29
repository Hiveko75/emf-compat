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
    private final Method curiosOf;
    private final Method stacksOf;
    private final Method slotsOf;
    private final Method stackIn;

    CuriosAccess(Class<?> living) throws ReflectiveOperationException {
        this(living, Class.forName("top.theillusivec4.curios.api.CuriosApi"),
                Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler"),
                Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler"),
                Class.forName("net.neoforged.neoforge.items.IItemHandler"));
    }

    CuriosAccess(Class<?> living, Class<?> api, Class<?> handler, Class<?> slot, Class<?> items)
            throws NoSuchMethodException {
        inventoryOf = api.getMethod("getCuriosInventory", living);
        curiosOf = handler.getMethod("getCurios");
        stacksOf = slot.getMethod("getStacks");
        slotsOf = items.getMethod("getSlots");
        stackIn = items.getMethod("getStackInSlot", int.class);
    }

    int changes(Object player, Map<String, List<String>> previous, Map<String, Integer> places,
                boolean queue, Function<Object, String> describe) throws ReflectiveOperationException {
        Object inventory = ((Optional<?>) inventoryOf.invoke(null, player)).orElse(null);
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
