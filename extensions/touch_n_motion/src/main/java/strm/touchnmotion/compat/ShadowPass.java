package strm.touchnmotion.compat;

import org.joml.Matrix4f;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * A shader mod (Iris, Oculus) draws every entity once more, for the shadows, as the sun sees it:
 * the pose stack it is drawn on then starts from the sun's view and not from the world moved to
 * the camera, which is what everything here reads a stack as. {@link #view} is that view, to be
 * taken off the stack and put back.
 *
 * <p>Looked up by name, once: none of it is there without a shader mod, and the view is not in
 * the mod's public interface.</p>
 */
public final class ShadowPass {
    private ShadowPass() {
    }

    @FunctionalInterface
    interface Classes {
        Class<?> find(String name) throws ClassNotFoundException;
    }

    private static final class Holder {
        static final ShadowPass SHADERS = resolve(Class::forName);
    }

    private volatile MethodHandle drawing;
    private volatile MethodHandle view;

    /** Whether the shadows are being drawn right now. */
    public static boolean drawing() {
        return Holder.SHADERS.isDrawing();
    }

    /** The view the shadows are drawn from, or null when unavailable. */
    public static Matrix4f view() {
        return Holder.SHADERS.matrix();
    }

    boolean isDrawing() {
        MethodHandle state = drawing;
        if (state == null) return false;
        try {
            return (boolean) state.invokeExact();
        } catch (Throwable failure) {
            drawing = null;
            return false;
        }
    }

    Matrix4f matrix() {
        MethodHandle getter = view;
        if (getter == null) return null;
        try {
            return (Matrix4f) getter.invokeExact();
        } catch (Throwable failure) {
            view = null;
            return null;
        }
    }

    static ShadowPass resolve(Classes classes) {
        ShadowPass result = new ShadowPass();
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        for (String prefix : java.util.List.of("net.irisshaders.iris", "net.coderbot.iris")) {
            try {
                result.drawing = lookup.findStatic(classes.find(prefix + ".shadows.ShadowRenderingState"),
                        "areShadowsCurrentlyBeingRendered", MethodType.methodType(boolean.class));
                result.view = lookup.findStaticGetter(classes.find(prefix + ".shadows.ShadowRenderer"), "MODELVIEW", Matrix4f.class);
                break;
            } catch (ReflectiveOperationException | LinkageError | SecurityException absent) {
                // A missing model-view matrix does not prevent detection of a shadow pass.
            }
        }
        return result;
    }
}
