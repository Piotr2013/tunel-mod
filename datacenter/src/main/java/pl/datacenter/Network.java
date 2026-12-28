package pl.datacenter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Znajduje wszystko, do czego da sie dojsc kablem lub rura. Serwery stojace obok siebie tez przekazuja dalej. */
final class Network {
    private static final int MAX = 1024;

    record End(BlockPos pos, Direction side) {}

    static List<End> find(Level level, BlockPos start, boolean water) {
        return find(level, List.of(start), water);
    }

    static List<End> find(Level level, List<BlockPos> start, boolean water) {
        List<End> ends = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.addAll(start);
        seen.addAll(start);
        while (!queue.isEmpty() && seen.size() < MAX) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n) || !level.isLoaded(n)) continue;
                BlockState s = level.getBlockState(n);
                boolean conduit = s.getBlock() instanceof ConduitBlock c && c.water == water;
                boolean rack = s.is(DataCenter.RACK.get());
                if (!conduit && !s.hasBlockEntity()) continue;
                seen.add(n);
                if (conduit || rack) queue.add(n);
                if (!conduit) ends.add(new End(n, d.getOpposite()));
            }
        }
        return ends;
    }

    private Network() {}
}
