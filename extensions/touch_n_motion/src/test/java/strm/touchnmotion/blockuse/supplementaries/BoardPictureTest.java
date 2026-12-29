package strm.touchnmotion.blockuse.supplementaries;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoardPictureTest {
    private final BoardPicture.Reader reader = new BoardPicture.Reader();

    static class Board {
        private Object data = new Object();
        private final byte[][] pixels = new byte[16][16];
        private int reads;
        private boolean replace = false;
        private boolean fail = false;

        public Byte getPixel(int x, int y) {
            reads++;
            if (replace) data = new Object();
            return fail ? null : pixels[x][y];
        }
    }

    @Test
    void reusesOnlyTheSamePictureAndTracksXYOrder() {
        Board board = new Board();
        BoardPicture blank = reader.read(board);
        assertSame(blank, reader.read(board));
        assertEquals(256, board.reads);
        board.data = new Object();
        board.pixels[5][7] = 4;
        board.pixels[1][10] = 8;
        BoardPicture stroke = reader.read(board);
        assertEquals(87, stroke.strokeSince(blank, 2));
        assertEquals(-1, stroke.strokeSince(blank, 1));
        assertEquals(-1, stroke.strokeSince(stroke, 2));
        assertNotEquals(stroke, blank);
        assertNotEquals(stroke, new Object());
        BoardPicture other = reader.read(new Board());
        assertEquals(blank, other);
        assertEquals(blank.hashCode(), other.hashCode());
    }

    @Test
    void missingAndInterruptedReadsAreNeverCachedAsComplete() {
        Board board = new Board();
        BoardPicture empty = reader.read(null);
        board.fail = true;
        assertSame(empty, reader.read(board));
        board.fail = false;
        board.replace = true;
        assertSame(empty, reader.read(board));
        board.replace = false;
        BoardPicture full = reader.read(board);
        assertNotEquals(empty, full);
        assertEquals(-1, full.strokeSince(empty, 12));
        board.data = null;
        assertNotSame(reader.read(board), reader.read(board));
    }
}
