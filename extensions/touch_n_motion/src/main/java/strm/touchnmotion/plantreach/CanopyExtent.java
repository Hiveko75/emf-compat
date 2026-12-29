package strm.touchnmotion.plantreach;

/** Contiguous level crop tops. Only a complete strip can extend the supporting rectangle. */
record CanopyExtent(int minX, int minZ, int maxX, int maxZ) {
    private static final int REACH = 3;
    private static final double EPSILON = 1e-3;

    @FunctionalInterface
    interface Crop {
        boolean matches(int x, int z);
    }

    static boolean fills(int x, int z, double minX, double minZ, double maxX, double maxZ) {
        return minX <= x + EPSILON && maxX >= x + 1 - EPSILON
                && minZ <= z + EPSILON && maxZ >= z + 1 - EPSILON;
    }

    static CanopyExtent around(int x, int z, Crop crop) {
        int near = z;
        int far = z;
        while (z - near < REACH && crop.matches(x, near - 1)) near--;
        while (far - z < REACH && crop.matches(x, far + 1)) far++;
        int left = x;
        int right = x;
        while (x - left < REACH && strip(crop, left - 1, near, far)) left--;
        while (right - x < REACH && strip(crop, right + 1, near, far)) right++;
        return new CanopyExtent(left, near, right + 1, far + 1);
    }

    private static boolean strip(Crop crop, int x, int near, int far) {
        for (int z = near; z <= far; z++) {
            if (!crop.matches(x, z)) return false;
        }
        return true;
    }
}
