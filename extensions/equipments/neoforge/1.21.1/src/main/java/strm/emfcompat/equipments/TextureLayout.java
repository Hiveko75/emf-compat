package strm.emfcompat.equipments;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Optional;

/** Immutable dimensions for the render cache. Only the PNG signature and beginning of IHDR are needed. */
record TextureLayout(int width, int height) {
    private static final long PNG = 0x89504e470d0a1a0aL;
    private static final int IHDR = 0x49484452;

    static Optional<TextureLayout> read(InputStream input) throws IOException {
        ByteBuffer header = ByteBuffer.wrap(input.readNBytes(24));
        if (header.remaining() < 24 || header.getLong() != PNG
                || header.getInt() != 13 || header.getInt() != IHDR) return Optional.empty();
        int width = header.getInt();
        int height = header.getInt();
        return width > 0 && height > 0 ? Optional.of(new TextureLayout(width, height)) : Optional.empty();
    }

    /** Preserve any extra JEM metadata, without retaining its mutable array. */
    static int[] modelSize(int[] size, boolean ownTexture) {
        if (ownTexture || size == null || size.length < 2 || size[0] <= 0 || size[1] <= 0) return null;
        return size.clone();
    }

    boolean matches(int[] layout) {
        return (long) width * layout[1] == (long) height * layout[0];
    }

    int[] dimensions() {
        return new int[]{width, height};
    }
}
