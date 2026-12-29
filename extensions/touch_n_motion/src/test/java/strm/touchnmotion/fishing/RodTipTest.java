package strm.touchnmotion.fishing;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import strm.emfcompat.core.ik.IKFrame;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RodTipTest {
    @Test
    void lineFollowsTheRotatedArmRelativeToThePlayer() {
        var player = new Vec3(5, 6, 8);
        var frame = IKFrame.capture(new Matrix4f().scaling(1, -1, 1), player.add(0, 1, 0));
        var rod = new ModelPart(List.of(), Map.of());
        rod.x = 2;
        rod.y = 1;
        rod.z = 3;
        var rest = Fishing.RodTip.offset(rod, frame, player);
        assertEquals(0, new Vec3(2 / 16., 1 - 9.5 / 16, -9 / 16.).distanceTo(rest), 1e-6);
        rod.yRot = (float) Math.PI / 2;
        var turned = Fishing.RodTip.offset(rod, frame, player);
        assertEquals(0, new Vec3(-10 / 16., 1 - 9.5 / 16, 3 / 16.).distanceTo(turned), 1e-6);
    }
}
