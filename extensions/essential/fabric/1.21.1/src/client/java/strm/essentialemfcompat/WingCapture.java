package strm.essentialemfcompat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Contrails 1.4.7.5 samples the visible render, in camera-relative coordinates. */
public final class WingCapture {
    private static final boolean CONTRAILS = FabricLoader.getInstance().isModLoaded("elytratrails");
    private static final WingTracking TRACKING = new WingTracking();
    private static final WingMeasurement SAMPLE = TRACKING.sample;
    private static final Matrix4f BOX = new Matrix4f();
    private static final Matrix4f CENTERED = new Matrix4f();
    private static final VertexConsumer RECORDER = new EmptyVertices() {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (SAMPLE.recording()) SAMPLE.corners.addVertex(x, y, z);
            return this;
        }
    };
    private static final MultiBufferSource DISCARD = new MultiBufferSource() {
        // Vanilla requires distinct consumers for the glint and the underlying texture.
        private final EmptyVertices first = new EmptyVertices();
        private final EmptyVertices second = new EmptyVertices();
        private boolean alternate;

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            alternate = !alternate;
            return alternate ? first : second;
        }
    };
    private static AbstractClientPlayer player;
    private static Object wings;
    private static Object geometry;

    private WingCapture() {}

    public static MultiBufferSource nowhere() {
        return DISCARD;
    }

    public static boolean begin(AbstractClientPlayer drawn, PoseStack stack) {
        if (!CONTRAILS || player != null || !drawn.isFallFlying() || drawn.getFallFlyingTicks() < 10
                || !EssentialEMFCompatClient.trailsFromWings() || !EssentialWings.shownOn(drawn)
                || !LegacyTrails.needsSample(drawn)) return false;
        BOX.set(stack.last().pose());
        player = drawn;
        return true;
    }

    public static MultiBufferSource record(MultiBufferSource buffers) {
        return type -> VertexMultiConsumer.create(buffers.getBuffer(type), RECORDER);
    }

    public static void finish() {
        player = null;
        wings = null;
        geometry = null;
        SAMPLE.clear();
    }

    public static void modelBegins(Object instance) {
        if (player != null && EssentialWings.isWings(instance)) {
            wings = instance;
            geometry = EssentialWings.modelOf(instance);
        }
    }

    public static void geometryBegins(Object model) {
        if (wings != null && geometry == model) SAMPLE.begin(wings);
    }

    public static void boneBegins(Object bone) {
        SAMPLE.boneBegins(bone);
    }

    public static void boneEnds(Object bone) {
        SAMPLE.boneEnds(bone);
    }

    public static void geometryEnds() {
        if (!SAMPLE.end(wings)) return;
        // WingTips rejects distant hidden geometry. Center the corners before that
        // check so players more than 32 blocks from the camera still have trails.
        CENTERED.set(BOX).setTranslation(0, 0, 0);
        SAMPLE.center(BOX.m30(), BOX.m31(), BOX.m32());
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        TRACKING.locate(wings, CENTERED, true, camera.x + BOX.m30(), camera.y + BOX.m31(), camera.z + BOX.m32());
        LegacyTrails.remember(player, SAMPLE);
        wings = null;
        geometry = null;
    }
}
