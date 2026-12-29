package strm.touchnmotion.motion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InertiaFrameTest {
    private final UUID player = UUID.randomUUID();
    private final List<String> cuts = new ArrayList<>();
    private final InertiaFrame state = new InertiaFrame((id, index, channel, change) ->
            cuts.add(InertiaFrame.name(index)));
    private final Map<String, float[]> parts = new HashMap<>();
    private final InertiaFrame.Model<float[]> model = new InertiaFrame.Model<>() {
        @Override public float[] channels(float[] part) { return part.clone(); }
        @Override public void rotate(float[] part, PartInertia motion) {
            for (int i = 0; i < 3; i++) part[i] += motion.offset(i);
        }
        @Override public void translate(float[] part, PartInertia motion) {
            for (int i = 3; i < 6; i++) part[i] += motion.offset(i);
        }
    };

    private void draw() {
        state.apply(player, parts::get, model);
    }

    private void begin(int tick, boolean crouch) {
        assertTrue(state.begin(tick, 1_000_000_000L + tick * 20_000_000L));
        state.sample(crouch, null);
    }

    @Test
    void armourAndHeadFollowTheSameTorsoOffset() {
        parts.put("head", new float[6]);
        parts.put("body", new float[6]);
        begin(0, false);
        draw();
        parts.get("body")[4] = 4;
        parts.get("head")[4] = 4;
        begin(1, false);
        draw();
        float torso = parts.get("body")[4];
        assertTrue(torso < 4);
        assertEquals(torso, parts.get("head")[4]);
        assertFalse(state.begin(1, 1_025_000_000L));
        parts.get("body")[4] = 4;
        parts.get("head")[4] = 4;
        draw();
        assertEquals(torso, parts.get("body")[4]);
        assertEquals(List.of("body"), cuts);
        parts.remove("body");
        parts.get("head")[4] = 4;
        draw();
        assertEquals(4, parts.get("head")[4]);
    }

    @Test
    void namedAndLegacyHeldPartsAreReleasedWithoutCarryingAnAttack() {
        for (String name : List.of("right_arm", "left_arm", "right_leg", "left_leg")) parts.put(name, new float[6]);
        begin(0, false);
        draw();
        assertTrue(state.begin(1, 1_020_000_000L));
        state.sample(false, Map.of("right_leg", true), true, true);
        parts.values().forEach(value -> value[0] = 1);
        draw();
        assertEquals(List.of("left_leg"), cuts);
        assertFalse(state.begin(1, 1_021_000_000L));
        draw();
        begin(2, false);
        draw();
        for (String name : List.of("right_arm", "left_arm", "right_leg")) assertEquals(1f, parts.get(name)[0]);
    }

    @Test
    void coreMapCanHoldASinglePartWithoutAnArmSnapshot() {
        parts.put("body", new float[6]);
        begin(0, false);
        draw();
        var named = new HashMap<String, strm.emfcompat.core.PoseSnapshot>();
        named.put("body", null);
        assertTrue(state.begin(1, 1_020_000_000L));
        state.sample(false, new strm.emfcompat.core.SavedPoses(null, null, named, null));
        parts.get("body")[4] = 4;
        draw();
        assertTrue(cuts.isEmpty());
        assertEquals(4f, parts.get("body")[4]);
    }

    @Test
    void crouchAndStandTransitionsTemporarilySuppressCuts() {
        float[] body = new float[6];
        parts.put("body", body);
        begin(0, false);
        draw();
        begin(1, true);
        body[4] = -4;
        draw();
        begin(2, false);
        body[4] = 0;
        draw();
        assertTrue(cuts.isEmpty());
        begin(20, false);
        draw();
        begin(21, false);
        body[4] = 6;
        draw();
        assertEquals(List.of("body"), cuts);
    }
}
