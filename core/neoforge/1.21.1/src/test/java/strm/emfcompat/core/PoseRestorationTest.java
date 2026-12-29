package strm.emfcompat.core;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PoseRestorationTest {
    private static final float EPS = 1e-5f;
    private final UUID player = UUID.randomUUID();
    private final Map<String, ModelPart> parts = new HashMap<>();

    @BeforeEach
    void start() {
        PoseInterpolator.CLOCK.begin(-1, () -> 0L, () -> false);
        frame(1);
    }

    @AfterEach
    void clear() {
        PoseManager.setBodyFollowDelta(player, null);
        PoseInterpolator.retainOnly(Set.of());
    }

    private static void frame(int marker) {
        PoseInterpolator.CLOCK.begin(marker, () -> marker * 20_000_000L, () -> false);
    }

    private static ModelPart part(float rotation, float x) {
        ModelPart part = new ModelPart(List.of(), Map.of());
        part.xRot = rotation;
        part.x = x;
        return part;
    }

    private static HumanoidModel<?> armour() {
        var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        return new HumanoidModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot());
    }

    private void draw(SavedPoses poses, boolean smooth) {
        PoseRestoration.restore(player, parts, poses, smooth);
    }

    @Test
    void failuresFromDifferentHooksAreReportedOnlyOnce() {
        var warnings = new java.util.ArrayList<Object[]>();
        var logger = (org.slf4j.Logger) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{org.slf4j.Logger.class},
                (target, method, args) -> {
                    if ("warn".equals(method.getName())) warnings.add(args);
                    return null;
                });
        var first = new IllegalStateException("pose");
        PoseRestoration.reportFailure(logger, "restore a pose", first);
        PoseRestoration.reportFailure(logger, "restore armour", new IllegalArgumentException());
        assertEquals(1, warnings.size());
        assertEquals("restore a pose", warnings.get(0)[1]);
        assertSame(first, warnings.get(0)[2]);
    }

    @Test
    void namedArmWinsAndOtherArmFollowsRestoredBody() {
        ModelPart body = part(0, 100);
        ModelPart left = part(0, 0);
        ModelPart right = part(0, 0);
        parts.put("body", body);
        parts.put("left_arm", left);
        parts.put("right_arm", right);
        ModelPart captured = part(.25f, 4);
        captured.y = 2;
        captured.z = 3;
        captured.visible = false;
        captured.xScale = 1.5f;
        captured.yScale = .5f;
        captured.zScale = 2;
        PoseSnapshot arm = new PoseSnapshot(captured);
        PoseSnapshot named = new PoseSnapshot(part(.75f, 12));
        draw(new SavedPoses(arm, arm, Map.of("body", new PoseSnapshot(part(0, 7)),
                "left_arm", named, "absent", named), new Vector3f(2, 1, -3)), false);

        assertEquals(new Vector3f(5, -1, 3), PoseManager.getBodyFollowDelta(player));
        assertEquals(12, left.x);
        assertEquals(.75f, left.xRot);
        assertEquals(.25f, right.xRot);
        assertEquals(9, right.x);
        assertEquals(1, right.y);
        assertEquals(6, right.z);
        assertEquals(1.5f, right.xScale);
        assertEquals(.5f, right.yScale);
        assertEquals(2, right.zScale);
        assertFalse(right.visible);
        draw(null, false);
        assertNull(PoseManager.getBodyFollowDelta(player));
    }

    @Test
    void armOnlyPoseKeepsPackPivotAndScaleEvenWhenTheBodyIsMissing() {
        ModelPart left = part(0, 27);
        left.yScale = .4f;
        parts.put("left_arm", left);
        PoseSnapshot pose = new PoseSnapshot(part(-1, 3));
        draw(new SavedPoses(pose, pose, null, new Vector3f()), false);
        assertEquals(-1, left.xRot);
        assertEquals(27, left.x);
        assertEquals(.4f, left.yScale);
        assertNull(PoseManager.getBodyFollowDelta(player));
        draw(new SavedPoses(null, null), false);
        parts.put("right_arm", part(0, 4));
        draw(new SavedPoses(null, pose, Map.of("right_arm", new PoseSnapshot(part(.5f, 12)))), false);
        assertEquals(12, parts.get("right_arm").x);
    }

    @Test
    void independentLayersFollowTheirBaseButNestedLayersKeepLocalCoordinates() {
        for (String name : List.of("head", "body", "left_arm", "right_arm", "left_leg", "right_leg")) {
            parts.put(name, part(.3f, 7));
        }
        List<String> layers = List.of("hat", "jacket", "left_sleeve", "right_sleeve", "left_pants", "right_pants");
        for (String name : layers) parts.put(name, part(0, 0));
        draw(null, false);
        for (String layer : layers) {
            assertEquals(7, parts.get(layer).x, layer);
            assertEquals(.3f, parts.get(layer).xRot, layer);
        }

        parts.put("headwear", part(0, 0));
        parts.get("head").x = 9;
        draw(null, false);
        assertEquals(9, parts.get("headwear").x);
        assertEquals(7, parts.get("hat").x);
        parts.put("right_arm", new ModelPart(List.of(), Map.of("right_sleeve", parts.get("right_sleeve"))));
        for (String alias : List.of("hat", "headwear")) {
            parts.put("head", new ModelPart(List.of(), Map.of(alias, parts.get("headwear"))));
            draw(null, false);
            assertEquals(9, parts.get("headwear").x);
            assertEquals(7, parts.get("right_sleeve").x);
        }
        parts.remove("headwear");
        parts.remove("hat");
        draw(null, false);
        assertFalse(parts.containsKey("hat"));
    }

    @Test
    void detachedArmourCopiesFullNamedPoseAndLegacyArmRotation() {
        var armour = armour();
        ModelPart source = part(.4f, 11);
        source.zScale = .7f;
        source.skipDraw = true;
        source.visible = false;
        PoseSnapshot named = new PoseSnapshot(source);
        PoseSnapshot arm = new PoseSnapshot(part(1, 17));
        armour.rightArm.x = 9;
        SavedPoses saved = new SavedPoses(arm, arm, Map.of("left_arm", named, "body", named, "right_leg", named));
        PoseRestoration.copyArmour(player, armour, saved, false);
        assertEquals(11, armour.leftArm.x);
        assertEquals(.4f, armour.leftArm.xRot);
        assertEquals(.7f, armour.body.zScale);
        assertFalse(armour.rightLeg.visible);
        assertTrue(armour.rightLeg.skipDraw);
        assertEquals(9, armour.rightArm.x);
        assertEquals(1, armour.rightArm.xRot);
        PoseRestoration.copyArmour(player, armour, new SavedPoses(arm, null), false);
        assertEquals(1, armour.leftArm.xRot);
        assertEquals(11, armour.leftArm.x);
    }

    @Test
    void redrawAndDetachedArmourCopyTheSameBlendedPoseThroughRelease() {
        ModelPart body = part(0, 0);
        ModelPart jacket = part(0, 0);
        parts.put("body", body);
        parts.put("jacket", jacket);
        SavedPoses pose = new SavedPoses(null, null, Map.of("body", new PoseSnapshot(part(1, 8))));
        draw(pose, true);
        float shown = body.x;
        assertTrue(shown > 0 && shown < 8);
        assertEquals(shown, jacket.x);
        body.x = 0;
        draw(pose, true);
        assertEquals(shown, body.x);
        var armour = armour();
        PoseRestoration.copyArmour(player, armour, pose, true);
        assertEquals(shown, armour.body.x);
        assertEquals(body.xRot, armour.body.xRot);

        frame(2);
        body.x = 0;
        draw(null, true);
        assertTrue(body.x > 0 && body.x < shown);
        PoseRestoration.copyArmour(player, armour, null, true);
        assertEquals(body.x, armour.body.x);
        assertEquals(body.x, jacket.x);
        for (int i = 3; i <= 30; i++) {
            frame(i);
            body.x = 0;
            draw(null, true);
        }
        assertFalse(PoseInterpolator.isActive(player));
    }

    @Test
    void smoothedArmUsesDeltaOnlyWhenThereIsACapturedBase() {
        parts.put("body", part(0, 6));
        parts.put("right_arm", part(0, 2));
        var pose = new PoseSnapshot(part(-.5f, 5)).blended(1);
        draw(new SavedPoses(null, pose, null, new Vector3f(2, 0, 0)), true);
        assertEquals(9, parts.get("right_arm").x, EPS);
        frame(2);
        parts.get("right_arm").x = 17;
        draw(new SavedPoses(null, pose), true);
        assertEquals(17, parts.get("right_arm").x);
        assertEquals(-.5f, parts.get("right_arm").xRot, EPS);
        frame(3);
        parts.remove("right_arm");
        draw(null, true);
        assertFalse(PoseInterpolator.isActive(player));
    }
}
