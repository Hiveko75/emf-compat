package strm.emfcompat.equipments;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/**
 * Width and height of a texture as the resource manager serves it, read from the PNG header so the
 * image itself is never decoded. Only the render thread asks; cleared on every resource reload.
 */
public final class TextureSizes {

    private static final Map<ResourceLocation, Optional<TextureLayout>> SIZES = new HashMap<>();

    private TextureSizes() {
    }

    /** {@code {width, height}}, or null when the texture is missing or not a PNG. */
    public static int[] of(ResourceLocation texture) {
        return lookup(texture).map(TextureLayout::dimensions).orElse(null);
    }

    static Optional<TextureLayout> lookup(ResourceLocation texture) {
        return SIZES.computeIfAbsent(texture, TextureSizes::read);
    }

    public static void clear() {
        SIZES.clear();
    }

    /** The two sizes are the same shape: a 128x64 texture still fits a 64x32 model. */
    public static boolean sameShape(int[] a, int[] b) {
        return (long) a[0] * b[1] == (long) a[1] * b[0];
    }

    private static Optional<TextureLayout> read(ResourceLocation texture) {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty()) return Optional.empty();
        try (InputStream in = resource.get().open()) {
            return TextureLayout.read(in);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
