package strm.touchnmotion.blockuse;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Optional mod access, cached by concrete block entity class. */
public final class WheelAngle {
    private final WheelReading angle;

    public WheelAngle(String name) {
        angle = new WheelReading(name);
    }

    public Float read(Level level, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return entity == null ? null : angle.read(entity, strm.touchnmotion.platform.Platform.partialTick(false));
    }
}
