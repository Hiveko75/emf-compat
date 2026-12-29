package strm.touchnmotion.ride.shape;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import strm.touchnmotion.mixin.ModelPartAccessor;
import strm.touchnmotion.ride.MountShape;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A mount measured from its model, when the model is made of the game's own {@link ModelPart}s - the
 * vanilla horses, a resource pack's EMF models, Icy's Better Horses and most mods' animals.
 *
 * <p>Every box is put into the model's space by adding up the pivots from the root (turns left out:
 * a resting body is near level). The barrel is the largest box; the hooves are the lowest narrow box
 * in each quarter around the middle - right/left by x, hind/front by z - all four or none.</p>
 */
public final class PartShape {

    private static final Map<Class<?>, List<Field>> PART_FIELDS = new IdentityHashMap<>();

    private PartShape() {
    }

    /** The model's measure, or {@code null} when it is not built of model parts or has no barrel. */
    public static MountShape measure(LivingEntity mount, Object model) {
        List<ModelPart> roots = roots(model);
        if (roots.isEmpty()) return null;
        List<float[]> boxes = new ArrayList<>();
        Set<ModelPart> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ModelPart root : roots) collect(root, 0f, 0f, 0f, boxes, seen);
        MountGeometry geometry = MountGeometry.measure(boxes);
        return geometry == null ? null : geometry.scaled(strm.touchnmotion.platform.Platform.rendererScale(mount));
    }

    /** The renderer's model for this mount; {@code null} for a renderer without one. */
    public static Object model(LivingEntity mount) {
        Object renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mount);
        //? if >=1.21.11 {
        /*return renderer instanceof LivingEntityRenderer<?, ?, ?> living ? living.getModel() : null;
        *///?} else {
        return renderer instanceof LivingEntityRenderer<?, ?> living ? living.getModel() : null;
        //?}
    }

    private static void collect(ModelPart part, float ox, float oy, float oz, List<float[]> boxes, Set<ModelPart> seen) {
        if (!seen.add(part)) return;
        float x = ox + part.x, y = oy + part.y, z = oz + part.z;
        for (ModelPart.Cube c : ((ModelPartAccessor) (Object) part).touchnmotion$cubes()) {
            boxes.add(new float[]{x + c.minX, y + c.minY, z + c.minZ, x + c.maxX, y + c.maxY, z + c.maxZ});
        }
        for (ModelPart child : ((ModelPartAccessor) (Object) part).touchnmotion$children().values()) collect(child, x, y, z, boxes, seen);
    }

    /** The model's top parts: its root where it has one, else its part fields that are no other part's child. */
    private static List<ModelPart> roots(Object model) {
        List<ModelPart> roots = new ArrayList<>();
        if (model == null) return roots;
        //? if >=1.21.11 {
        /*if (model instanceof net.minecraft.client.model.Model<?> m) { roots.add(m.root()); return roots; }
        *///?}
        List<ModelPart> fields = new ArrayList<>();
        for (Field f : partFields(model.getClass())) {
            try {
                if (f.get(model) instanceof ModelPart p) fields.add(p);
            } catch (IllegalAccessException ignored) {
            }
        }
        Set<ModelPart> children = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ModelPart p : fields) descendants(p, children);
        for (ModelPart p : fields) if (!children.contains(p) && !roots.contains(p)) roots.add(p);
        return roots;
    }

    private static void descendants(ModelPart part, Set<ModelPart> into) {
        for (ModelPart child : ((ModelPartAccessor) (Object) part).touchnmotion$children().values()) {
            if (into.add(child)) descendants(child, into);
        }
    }

    private static List<Field> partFields(Class<?> type) {
        return PART_FIELDS.computeIfAbsent(type, t -> {
            List<Field> out = new ArrayList<>();
            for (Class<?> c = t; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || !ModelPart.class.isAssignableFrom(f.getType())) continue;
                    try {
                        f.setAccessible(true);
                        out.add(f);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
            return out;
        });
    }
}
