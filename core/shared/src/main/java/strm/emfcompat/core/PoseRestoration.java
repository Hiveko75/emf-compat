package strm.emfcompat.core;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import org.slf4j.Logger;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** The shared part of the player and armour hooks, after each loader has identified the model. */
final class PoseRestoration {
    private static final AtomicBoolean REPORTED = new AtomicBoolean();

    private PoseRestoration() {}

    /** A hook exception must stay inside the hook or EMF stops animating this model. */
    static void reportFailure(Logger logger, String what, Throwable failure) {
        if (REPORTED.compareAndSet(false, true)) {
            logger.warn("[EMF Compat] could not {}; skipped so EMF keeps animating the model", what, failure);
        }
    }

    /** Detached models take full named transforms, then legacy rotations, then the current fade. */
    static void copyArmour(UUID uuid, HumanoidModel<?> model, SavedPoses saved, boolean fading) {
        if (saved != null) {
            Map<String, PoseSnapshot> parts = saved.parts();
            if (parts != null) {
                copyNamed(parts, "head", model.head);
                copyNamed(parts, "body", model.body);
                copyNamed(parts, "left_arm", model.leftArm);
                copyNamed(parts, "right_arm", model.rightArm);
                copyNamed(parts, "left_leg", model.leftLeg);
                copyNamed(parts, "right_leg", model.rightLeg);
            }
            copyRotation(parts, "left_arm", model.leftArm, saved.leftArm());
            copyRotation(parts, "right_arm", model.rightArm, saved.rightArm());
        }
        if (fading) {
            PoseInterpolator.copyBlended(uuid, "head", model.head);
            PoseInterpolator.copyBlended(uuid, "body", model.body);
            PoseInterpolator.copyBlended(uuid, "left_arm", model.leftArm);
            PoseInterpolator.copyBlended(uuid, "right_arm", model.rightArm);
            PoseInterpolator.copyBlended(uuid, "left_leg", model.leftLeg);
            PoseInterpolator.copyBlended(uuid, "right_leg", model.rightLeg);
        }
    }

    private static void copyNamed(Map<String, PoseSnapshot> parts, String name, ModelPart part) {
        PoseSnapshot snap = parts.get(name);
        if (snap != null) snap.apply(part);
    }

    private static boolean hasNamed(Map<String, PoseSnapshot> parts, String name) {
        return parts != null && parts.containsKey(name);
    }

    private static void copyRotation(Map<String, PoseSnapshot> parts, String name, ModelPart part, PoseSnapshot arm) {
        if (arm != null && !hasNamed(parts, name)) arm.applyRotation(part);
    }

    /** Restore named parts before measuring torso movement. Outer layers follow the final fade. */
    static void restore(UUID uuid, Map<String, ? extends ModelPart> model, SavedPoses saved, boolean smooth) {
        Map<String, PoseSnapshot> poses = saved == null ? null : saved.parts();
        if (poses != null) applyNamed(uuid, model, poses, smooth);
        ModelPart body = model.get("body");
        ModelPart left = model.get("left_arm");
        ModelPart right = model.get("right_arm");
        Vector3f delta = bodyDelta(body, saved);
        PoseManager.setBodyFollowDelta(uuid, delta);
        if (saved != null) {
            if (!hasNamed(poses, "left_arm")) {
                applyArm(uuid, "left_arm", left, saved.leftArm(), delta, smooth);
            }
            if (!hasNamed(poses, "right_arm")) {
                applyArm(uuid, "right_arm", right, saved.rightArm(), delta, smooth);
            }
        }
        if (smooth) PoseInterpolator.fadeReleased(uuid, model);
        syncLayers(model, body, left, right);
    }

    private static void applyNamed(UUID uuid, Map<String, ? extends ModelPart> model,
                                   Map<String, PoseSnapshot> poses, boolean smooth) {
        for (Map.Entry<String, PoseSnapshot> entry : poses.entrySet()) {
            ModelPart part = model.get(entry.getKey());
            if (part == null) continue;
            if (smooth) PoseInterpolator.applyPart(uuid, entry.getKey(), part, entry.getValue());
            else entry.getValue().apply(part);
        }
    }

    /** Carry On and other hand attachments read the same movement as the arms. */
    private static Vector3f bodyDelta(ModelPart body, SavedPoses saved) {
        if (body == null || saved == null || saved.bodyBase() == null) return null;
        Vector3f base = saved.bodyBase();
        return new Vector3f(body.x - base.x, body.y - base.y, body.z - base.z);
    }

    private static void applyArm(UUID uuid, String name, ModelPart part, PoseSnapshot snap,
                                 Vector3f delta, boolean smooth) {
        if (part == null || snap == null) return;
        if (smooth) {
            PoseInterpolator.applyArm(uuid, name, part, snap, delta);
            return;
        }
        snap.applyRotation(part);
        if (delta == null) return;
        part.x = snap.x + delta.x;
        part.y = snap.y + delta.y;
        part.z = snap.z + delta.z;
        part.xScale = snap.xScale;
        part.yScale = snap.yScale;
        part.zScale = snap.zScale;
        part.visible = snap.visible;
    }

    private static void syncLayers(Map<String, ? extends ModelPart> model, ModelPart body,
                                   ModelPart left, ModelPart right) {
        ModelPart head = model.get("head");
        ModelPart hat = model.get("headwear");
        if (hat == null) hat = model.get("hat");
        if (head != null && hat != null && !head.hasChild("headwear") && !head.hasChild("hat")) {
            PoseSnapshot.copy(head, hat);
        }
        syncLayer(left, model, "left_sleeve");
        syncLayer(right, model, "right_sleeve");
        syncLayer(model.get("left_leg"), model, "left_pants");
        syncLayer(model.get("right_leg"), model, "right_pants");
        syncLayer(body, model, "jacket");
    }

    private static void syncLayer(ModelPart base, Map<String, ? extends ModelPart> model, String name) {
        ModelPart layer = model.get(name);
        if (base != null && layer != null && !base.hasChild(name)) PoseSnapshot.copy(base, layer);
    }
}
