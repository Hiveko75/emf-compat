package strm.essentialemfcompat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Finds the tips of Essential's wings while Elytra Contrails looks for the tips of the elytra.
 *
 * <p>To find them, Elytra Contrails draws the flying player a second time into a list of its own, which never reaches
 * the screen. Essential's cosmetics layer is part of that draw. For its length, the layer gets a collector that has
 * the wings model written into a {@link CornerRecorder} right away, with the pose and animation of this very frame.
 *
 * <p>Everything here runs on the render thread, inside that one call.
 */
public final class WingCapture {
    private static final WingMeasurement SAMPLE = new WingMeasurement();
    /** Per wings a player wears (Essential's ModelInstance). */
    private static final Map<Object, WingTips> TIPS = new WeakHashMap<>();
    private static final Map<Object, WingPairs> PAIRS = new WeakHashMap<>();

    private static int privateDraws;
    private static boolean wanted;
    private static final Matrix4f PLAYER_BOX = new Matrix4f();
    private static AvatarRenderState state;

    /** Takes the custom geometry of the wings and nothing else; the other cosmetics are not needed for the search. */
    private static final SubmitNodeCollector COLLECTOR = (SubmitNodeCollector) Proxy.newProxyInstance(
            SubmitNodeCollector.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class}, handler());

    private WingCapture() {}

    private static InvocationHandler handler() {
        return (proxy, method, args) -> switch (method.getName()) {
            case "order" -> proxy;
            case "submitCustomGeometry" -> {
                if (SAMPLE.recording()) {
                    ((SubmitNodeCollector.CustomGeometryRenderer) args[2]).render(((PoseStack) args[0]).last(), SAMPLE.corners);
                }
                yield null;
            }
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "EMF Compat: Essential wing search";
            default -> null; // every other submit method returns nothing
        };
    }

    /** Elytra Contrails starts to draw an entity for itself. */
    public static void enter() {
        privateDraws++;
    }

    public static void leave() {
        privateDraws--;
    }

    /** True during such a draw. The elytra stays in it: Elytra Contrails decides by it whether there is a trail. */
    public static boolean inPrivateDraw() {
        return privateDraws > 0;
    }

    /** A collector that draws nothing. */
    public static SubmitNodeCollector nowhere() {
        return COLLECTOR;
    }

    private static boolean prepared = false;

    /** Resolve the measuring classes during the disposable world-entry query.
     * Do not change the pose, submit geometry or remember a synthetic wing. */
    public static void prepare() {
        if (prepared) return;
        EssentialWings.prepare();
        spare = new WingTips();
        new WingPairs().look(null, SAMPLE.parts, SAMPLE.corners.xyz, new Matrix4f(), true);
        WingEmitters.prepare();
        prepared = true;
    }

    private static WingTips spare;

    private static WingTips tracker(Object ignored) {
        WingTips next = spare;
        spare = null;
        return next != null ? next : new WingTips();
    }

    /** From here to {@link #finish}, wings that are drawn are measured. */
    public static void begin() {
        wanted = true;
        state = null;
        SAMPLE.clear();
    }

    public static void finish() {
        wanted = false;
        state = null;
        SAMPLE.clear();
    }

    /** The collector for Essential's cosmetics layer: the given one, or the measuring one. */
    public static SubmitNodeCollector collector(SubmitNodeCollector given, PoseStack matrices, AvatarRenderState drawn) {
        if (!wanted || !EssentialWings.shownOn(drawn)) return given;
        state = drawn;
        PLAYER_BOX.set(matrices.last().pose());
        return COLLECTOR;
    }

    /** Essential begins to draw one cosmetic. */
    public static void modelBegins(Object modelInstance) {
        if (!wanted || state == null || !EssentialWings.isWings(modelInstance)) return;
        SAMPLE.begin(modelInstance);
    }

    /** Essential begins to draw one bone of a model, with everything that hangs on it. */
    public static void boneBegins(Object bone) {
        SAMPLE.boneBegins(bone);
    }

    public static void boneEnds(Object bone) {
        SAMPLE.boneEnds(bone);
    }

    public static void modelEnds(Object modelInstance) {
        if (!SAMPLE.end(modelInstance)) return;
        Object model = EssentialWings.modelOf(modelInstance);
        WingTips tips = TIPS.computeIfAbsent(modelInstance, WingCapture::tracker);
        tips.look(model, SAMPLE.corners.xyz, SAMPLE.corners.count, PLAYER_BOX);
        WingPairs.Tips four = EssentialEMFCompatClient.fourTrails()
                ? PAIRS.computeIfAbsent(modelInstance, instance -> new WingPairs())
                        .look(model, SAMPLE.parts, SAMPLE.corners.xyz, PLAYER_BOX, unfolded())
                : null;
        if (four == null) {
            SAMPLE.locate(state.x, state.y, state.z, tips.left(), tips.right(), -1, -1);
        } else {
            SAMPLE.locate(state.x, state.y, state.z, four.at(0), four.at(1), four.at(2), four.at(3));
        }
    }

    /** False while the wings unfold, the time in which Elytra Contrails starts no trail. */
    public static boolean unfolded() {
        return state != null && state.fallFlyingScale() >= 1;
    }

    /** In the world, or null for a side without a wing. */
    public static Vec3 left() {
        return SAMPLE.left();
    }

    public static Vec3 right() {
        return SAMPLE.right();
    }

    /** The second pair of wings, or null. */
    public static Vec3 lowerLeft() {
        return SAMPLE.lowerLeft();
    }

    public static Vec3 lowerRight() {
        return SAMPLE.lowerRight();
    }
}
