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
    private static final CornerRecorder CORNERS = new CornerRecorder();
    /** Per wings a player wears (Essential's ModelInstance). */
    private static final Map<Object, WingTips> TIPS = new WeakHashMap<>();
    private static final Map<Object, WingPairs> PAIRS = new WeakHashMap<>();
    private static final WingParts PARTS = new WingParts();

    private static int privateDraws;
    private static boolean wanted;
    private static Object wings;
    private static final Matrix4f PLAYER_BOX = new Matrix4f();
    private static AvatarRenderState state;
    private static Vec3 left;
    private static Vec3 right;
    // The second pair, or null
    private static Vec3 lowerLeft;
    private static Vec3 lowerRight;

    /** Takes the custom geometry of the wings and nothing else; the other cosmetics are not needed for the search. */
    private static final SubmitNodeCollector COLLECTOR = (SubmitNodeCollector) Proxy.newProxyInstance(
            SubmitNodeCollector.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class}, handler());

    private WingCapture() {}

    private static InvocationHandler handler() {
        return (proxy, method, args) -> switch (method.getName()) {
            case "order" -> proxy;
            case "submitCustomGeometry" -> {
                if (wings != null) {
                    ((SubmitNodeCollector.CustomGeometryRenderer) args[2]).render(((PoseStack) args[0]).last(), CORNERS);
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

    private static boolean prepared;

    /** Resolve the measuring classes during the disposable world-entry query.
     * Do not change the pose, submit geometry or remember a synthetic wing. */
    public static void prepare() {
        if (prepared) return;
        prepared = true;
        EssentialWings.prepare();
        spare = new WingTips();
        new WingPairs().look(null, PARTS, CORNERS.xyz, new Matrix4f(), true);
        WingEmitters.prepare();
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
        left = right = lowerLeft = lowerRight = null;
    }

    public static void finish() {
        wanted = false;
        wings = null;
        state = null;
        left = right = lowerLeft = lowerRight = null;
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
        wings = modelInstance;
        CORNERS.clear();
        PARTS.clear();
    }

    /** Essential begins to draw one bone of a model, with everything that hangs on it. */
    public static void boneBegins(Object bone) {
        if (wings != null) PARTS.begin(bone, CORNERS.count);
    }

    public static void boneEnds(Object bone) {
        if (wings != null) PARTS.end(bone, CORNERS.count);
    }

    public static void modelEnds(Object modelInstance) {
        if (wings == null || wings != modelInstance) return;
        wings = null;
        if (CORNERS.count == 0) return;
        WingTips tips = TIPS.computeIfAbsent(modelInstance, WingCapture::tracker);
        tips.look(EssentialWings.modelOf(modelInstance), CORNERS.xyz, CORNERS.count, PLAYER_BOX);
        left = position(tips.left());
        right = position(tips.right());
        if (!EssentialEMFCompatClient.fourTrails()) return;
        WingPairs.Tips four = PAIRS.computeIfAbsent(modelInstance, instance -> new WingPairs())
                .look(EssentialWings.modelOf(modelInstance), PARTS, CORNERS.xyz, PLAYER_BOX, unfolded());
        if (four == null) return;
        left = position(four.at(0));
        right = position(four.at(1));
        lowerLeft = position(four.at(2));
        lowerRight = position(four.at(3));
    }

    private static Vec3 position(int corner) {
        if (corner < 0) return null;
        int at = corner * 3;
        // The private draw puts the player at 0, 0, 0; the state holds where the player really is.
        return new Vec3(state.x + CORNERS.xyz[at], state.y + CORNERS.xyz[at + 1], state.z + CORNERS.xyz[at + 2]);
    }

    /** False while the wings unfold, the time in which Elytra Contrails starts no trail. */
    public static boolean unfolded() {
        return state != null && state.fallFlyingScale() >= 1;
    }

    /** In the world, or null for a side without a wing. */
    public static Vec3 left() {
        return left;
    }

    public static Vec3 right() {
        return right;
    }

    /** The second pair of wings, or null. */
    public static Vec3 lowerLeft() {
        return lowerLeft;
    }

    public static Vec3 lowerRight() {
        return lowerRight;
    }
}
