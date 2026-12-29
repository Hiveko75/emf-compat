package strm.touchnmotion.motion;

import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PoseInertiaTest {
    private static ModelPart torso() {
        ModelPart part = new ModelPart(List.of(), Map.of());
        part.xRot = .5f;
        part.yRot = -1f;
        part.zRot = 1.5f;
        part.x = -3f;
        part.y = 4f;
        part.z = -5f;
        return part;
    }

    @Test
    void armourReusesEveryRotationAndPivotOffsetFromTheFirstDraw() {
        UUID player = UUID.randomUUID();
        List<Integer> changed = new ArrayList<>();
        InertiaFrame state = new InertiaFrame((id, index, channel, change) -> changed.add(channel));
        ModelPart body = new ModelPart(List.of(), Map.of());
        var model = PoseInertia.MODEL;
        assertTrue(state.begin(0, 1_000_000_000L));
        state.sample(false, null);
        state.apply(player, Map.of("body", body)::get, model);

        ModelPart next = torso();
        float[] raw = {.5f, -1, 1.5f, -3, 4, -5};
        assertArrayEquals(raw, model.channels(next));
        assertTrue(state.begin(1, 1_020_000_000L));
        state.sample(false, null);
        state.apply(player, Map.of("body", next)::get, model);
        float[] drawn = model.channels(next);
        for (int channel = 0; channel < raw.length; channel++) {
            float ratio = drawn[channel] / raw[channel];
            assertTrue(ratio > 0 && ratio < 1, "channel " + channel);
            assertEquals(drawn[0] / raw[0], ratio, 1e-5f);
        }

        ModelPart armour = torso();
        assertFalse(state.begin(1, 1_024_000_000L));
        state.apply(player, Map.of("body", armour)::get, model);
        assertArrayEquals(drawn, model.channels(armour));
        assertEquals(List.of(0, 1, 2, 3, 4, 5), changed);
    }

    @Test
    void heldArmRetainsTheOtherModsAnglesAndPivot() {
        UUID player = UUID.randomUUID();
        InertiaFrame state = new InertiaFrame((id, index, channel, change) -> fail("unexpected cut"));
        ModelPart arm = torso();
        var model = PoseInertia.MODEL;
        float[] initial = model.channels(arm);
        assertTrue(state.begin(4, 1_000_000_000L));
        state.sample(false, Map.of("left_arm", true), false, false);
        state.apply(player, Map.of("left_arm", arm)::get, model);
        assertArrayEquals(initial, model.channels(arm));
    }
}
