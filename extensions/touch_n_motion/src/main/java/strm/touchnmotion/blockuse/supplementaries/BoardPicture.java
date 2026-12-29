package strm.touchnmotion.blockuse.supplementaries;

import strm.touchnmotion.blockuse.ModAccess;

import java.util.Arrays;

/** A complete snapshot. The mutable storage never leaves this class. */
final class BoardPicture {
    static final int SIZE = 16;
    private static final BoardPicture EMPTY = new BoardPicture(new byte[0]);
    private final byte[] pixels;

    private BoardPicture(byte[] pixels) {
        this.pixels = pixels;
    }

    /** The last pixel in a small stroke, or -1 for no stroke or a whole image. */
    int strokeSince(BoardPicture previous, int limit) {
        if (previous.pixels.length != pixels.length) return -1;
        int changed = 0;
        int last = -1;
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] == previous.pixels[i]) continue;
            if (++changed > limit) return -1;
            last = i;
        }
        return last;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BoardPicture picture && Arrays.equals(picture.pixels, pixels);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(pixels);
    }

    static final class Reader {
        private record Snapshot(Object data, BoardPicture picture) {
        }

        private final ModAccess data = new ModAccess("data");
        private final ModAccess pixel = new ModAccess("getPixel", int.class, int.class);
        private volatile Snapshot last = new Snapshot(null, EMPTY);

        BoardPicture read(Object entity) {
            if (entity == null) return EMPTY;
            Object key = data.read(entity);
            Snapshot cached = last;
            if (key != null && key == cached.data()) return cached.picture();
            byte[] pixels = new byte[SIZE * SIZE];
            for (int x = 0; x < SIZE; x++) {
                for (int y = 0; y < SIZE; y++) {
                    if (!(pixel.call(entity, x, y) instanceof Byte value)) return EMPTY;
                    pixels[x * SIZE + y] = value;
                }
            }
            // A replacement while sampling would associate a picture with the wrong identity.
            if (key != null && data.read(entity) != key) return EMPTY;
            BoardPicture picture = new BoardPicture(pixels);
            last = new Snapshot(key, picture);
            return picture;
        }
    }
}
