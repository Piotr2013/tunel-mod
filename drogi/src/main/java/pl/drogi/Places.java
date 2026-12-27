package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** Szybkie szukanie miejsc: przeglada tylko wczytane chunki, a nie kazdy blok. */
final class Places {
    @Nullable
    static <T extends BlockEntity> T nearest(Level level, BlockPos at, int range, Class<T> type) {
        T best = null;
        int r = (range >> 4) + 1;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            LevelChunk c = level.getChunkSource().getChunkNow((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            if (c == null) continue;
            for (BlockEntity be : c.getBlockEntities().values()) {
                if (type.isInstance(be) && be.getBlockPos().closerThan(at, range)
                        && (best == null || be.getBlockPos().distSqr(at) < best.getBlockPos().distSqr(at))) best = type.cast(be);
            }
        }
        return best;
    }

    /** Wszystkie w zasiegu, od najblizszego. */
    static <T extends BlockEntity> java.util.List<T> all(Level level, BlockPos at, int range, Class<T> type) {
        java.util.List<T> out = new java.util.ArrayList<>();
        int r = (range >> 4) + 1;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            LevelChunk c = level.getChunkSource().getChunkNow((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            if (c == null) continue;
            for (BlockEntity be : c.getBlockEntities().values()) if (type.isInstance(be) && be.getBlockPos().closerThan(at, range)) out.add(type.cast(be));
        }
        out.sort(java.util.Comparator.comparingDouble(b -> b.getBlockPos().distSqr(at)));
        return out;
    }

    private Places() {}
}
