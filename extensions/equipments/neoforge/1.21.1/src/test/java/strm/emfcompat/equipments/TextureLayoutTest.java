package strm.emfcompat.equipments;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextureLayoutTest {
    @Test
    void modelMetadataRequiresTwoPositiveDimensionsAndSeparateOwnership() {
        int[] source = {64, 32, 7};
        assertNull(TextureLayout.modelSize(source, true));
        assertNull(TextureLayout.modelSize(null, false));
        assertNull(TextureLayout.modelSize(new int[]{64}, false));
        assertNull(TextureLayout.modelSize(new int[]{0, 32}, false));
        assertNull(TextureLayout.modelSize(new int[]{64, -1}, false));
        int[] saved = TextureLayout.modelSize(source, false);
        source[1] = 128;
        assertArrayEquals(new int[]{64, 32, 7}, saved);
    }

    private static byte[] header(int width, int height) {
        return ByteBuffer.allocate(24).putLong(0x89504e470d0a1a0aL)
                .putInt(13).putInt(0x49484452).putInt(width).putInt(height).array();
    }

    @Test
    void scalingAndCallerMutationDoNotChangeTheCache() throws IOException {
        var layout = TextureLayout.read(new ByteArrayInputStream(header(128, 64))).orElseThrow();
        layout.dimensions()[0] = 0;
        assertArrayEquals(new int[]{128, 64}, layout.dimensions());
        assertTrue(layout.matches(new int[]{64, 32}));
        assertFalse(layout.matches(new int[]{64, 64}));
        var large = new TextureLayout(1 << 20, 1 << 19);
        assertFalse(large.matches(new int[]{1 << 20, 1 << 20}));
    }

    @Test
    void rejectsShortHeadersBadSignatureWrongChunkAndInvalidDimensions() throws IOException {
        for (byte[] bytes : new byte[][]{new byte[23], header(0, 1), header(1, -1)}) {
            assertTrue(TextureLayout.read(new ByteArrayInputStream(bytes)).isEmpty());
        }
        for (int index = 0; index < 16; index++) {
            byte[] bytes = header(64, 32);
            bytes[index] ^= 1;
            assertTrue(TextureLayout.read(new ByteArrayInputStream(bytes)).isEmpty());
        }
    }
}
