package strm.touchnmotion.ride.shape;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CitadelPartsTest {
    static class Model {
        Object parts;
        public Object getAllParts() { return parts; }
    }

    static class Part {
        public float rotationPointX = 1;
        public float rotationPointY = 2;
        public float rotationPointZ = 3;
        public Object cubeList;
        public Object childModels = List.of();

        Part(Box... boxes) {
            cubeList = List.of(boxes);
        }
    }

    static class Box {
        public float posX1, posY1, posZ1;
        public float posX2, posY2, posZ2;

        Box(float width, float height, float depth) {
            posX2 = width;
            posY2 = height;
            posZ2 = depth;
        }
    }

    private final Model model = new Model();

    private static CitadelParts parts() throws ReflectiveOperationException {
        String prefix = "com.github.alexthe666.citadel.client.model.";
        Map<String, Class<?>> types = Map.of(prefix + "AdvancedEntityModel", Model.class,
                prefix + "basic.BasicModelPart", Part.class, prefix + "AdvancedModelBox", Part.class,
                prefix + "TabulaModelRenderUtils$ModelBox", Box.class);
        return new CitadelParts(types::get);
    }

    @Test
    void largestVolumeWinsEvenWithReversedCornersAndSharedChildren() throws Exception {
        Part root = new Part(new Box(20, 1, 1));
        Part body = new Part(new Box(-8, -5, 2), new Box(10, 4, 2));
        Part other = new Part();
        root.childModels = List.of(body, new Object());
        other.childModels = List.of(body);
        body.childModels = List.of(body);
        model.parts = List.of(body, root, other);
        assertEquals(4f, parts().halfWidth(model));
    }

    @Test
    void malformedAndFlatModelsLeaveTheFallbackAvailable() throws Exception {
        CitadelParts api = parts();
        assertEquals(0f, api.halfWidth(null));
        assertEquals(0f, api.halfWidth(new Object()));
        assertEquals(0f, api.halfWidth(model));
        Part flat = new Part(new Box(12, 0, 3), new Box(Float.POSITIVE_INFINITY, 1, 1));
        model.parts = List.of(flat);
        assertEquals(0f, api.halfWidth(model));
        flat.cubeList = null;
        assertEquals(0f, api.halfWidth(model));
        flat.childModels = "unexpected";
        assertEquals(0f, api.halfWidth(model));
        assertThrows(NoSuchMethodException.class, () -> new CitadelParts(name -> Object.class));
        assertNull(CitadelShape.measure(null, new Object()));
    }
}
