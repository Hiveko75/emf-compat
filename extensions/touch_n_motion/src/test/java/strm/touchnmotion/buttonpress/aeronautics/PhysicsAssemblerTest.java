package strm.touchnmotion.buttonpress.aeronautics;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhysicsAssemblerTest {
    private static final String BASE = "dev.simulated_team.simulated.content.blocks.physics_assembler.";

    static class Lever {
        private float angle;
        Lever(float angle) { this.angle = angle; }
        void turn(float radians) { angle = radians; }
    }

    static class Renderer {
        public static float getRenderAngle(Lever lever, float tick) { return lever.angle * tick; }
    }

    @Test
    void methodIsBoundOnceButAnglesComeFromTheCurrentEntity() throws ReflectiveOperationException {
        var method = PhysicsAssembler.angleMethod(name -> switch (name) {
            case BASE + "PhysicsAssemblerRenderer" -> Renderer.class;
            case BASE + "PhysicsAssemblerBlockEntity" -> Lever.class;
            default -> throw new ClassNotFoundException(name);
        });
        assertNotNull(method);
        Lever first = new Lever(.5f);
        assertEquals(.25f, method.invoke(null, first, .5f));
        first.turn(-1);
        assertEquals(-.75f, method.invoke(null, first, .75f));
        assertEquals(.125f, method.invoke(null, new Lever(.25f), .5f));
    }

    @Test
    void missingRendererAndIncompatibleSignatureHaveNoKnob() {
        assertNull(PhysicsAssembler.angleMethod(name -> { throw new ClassNotFoundException(name); }));
        assertNull(PhysicsAssembler.angleMethod(name -> Renderer.class));
        assertNull(PhysicsAssembler.angleMethod(name -> { throw new NoClassDefFoundError(name); }));
        assertNull(PhysicsAssembler.knob(null, null, null));
    }

    @Test
    void placementRotatesAroundTheLeverPivot() {
        Vector3f up = PhysicsAssembler.place(AttachFace.FLOOR, Direction.SOUTH, 0);
        Vector3f down = PhysicsAssembler.place(AttachFace.CEILING, Direction.SOUTH, 0);
        Vector3f side = PhysicsAssembler.place(AttachFace.WALL, Direction.SOUTH, 0);
        Vector3f bent = PhysicsAssembler.place(AttachFace.FLOOR, Direction.SOUTH, (float) Math.PI / 2);
        assertTrue(up.equals(new Vector3f(.5f, 16.5f / 16, .5f), 1e-5f));
        assertTrue(down.equals(new Vector3f(.5f, 1 - 16.5f / 16, .5f), 1e-5f));
        assertEquals(.5f, side.y, 1e-5f);
        assertEquals(7f / 16, bent.y, 1e-5f);
        assertEquals(9.5f / 16, Math.abs(bent.z - .5f), 1e-5f);
    }
}
