package strm.touchnmotion.compat;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShadowPassTest {
    public static class Shader {
        public static final Matrix4f MODELVIEW = new Matrix4f().rotateX(0.7f);

        public static boolean areShadowsCurrentlyBeingRendered() {
            return true;
        }
    }

    public static class Broken {
        public static boolean areShadowsCurrentlyBeingRendered() {
            throw new IllegalStateException();
        }
    }

    @Test
    void headlessRenderingHasNoShaderState() {
        assertFalse(ShadowPass.drawing());
        assertNull(ShadowPass.view());
    }

    @Test
    void modernAndLegacyShaderPackages() {
        for (String prefix : java.util.List.of("net.irisshaders.iris", "net.coderbot.iris")) {
            ShadowPass shaders = ShadowPass.resolve(name -> {
                if (name.startsWith(prefix + ".shadows.")) return Shader.class;
                throw new ClassNotFoundException();
            });
            assertTrue(shaders.isDrawing());
            assertSame(Shader.MODELVIEW, shaders.matrix());
        }
    }

    @Test
    void absentOrPartialApi() {
        ShadowPass missing = ShadowPass.resolve(name -> { throw new NoClassDefFoundError(); });
        assertFalse(missing.isDrawing());
        assertNull(missing.matrix());
        ShadowPass partial = ShadowPass.resolve(name -> {
            if (name.endsWith("ShadowRenderingState")) return Shader.class;
            throw new ClassNotFoundException();
        });
        assertTrue(partial.isDrawing());
        assertNull(partial.matrix());
    }

    @Test
    void failedStateCheckLeavesIndependentMatrixAvailable() {
        ShadowPass shaders = ShadowPass.resolve(name -> name.endsWith("ShadowRenderer") ? Shader.class : Broken.class);
        assertFalse(shaders.isDrawing());
        assertFalse(shaders.isDrawing());
        assertSame(Shader.MODELVIEW, shaders.matrix());
    }
}
