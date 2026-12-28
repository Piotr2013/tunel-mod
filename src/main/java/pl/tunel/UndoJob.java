package pl.tunel;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class UndoJob extends TunnelJob {
    private final TunnelHistory history;
    private ChunkHold hold;
    private final Iterator<Map.Entry<BlockPos, BlockState>> it;

    UndoJob(TunnelHistory history, UUID owner) {
        super(history.level, owner);
        this.history = history;
        this.it = history.original.entrySet().iterator();
    }

    private void hold() {
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : history.original.keySet()) {
            x0 = Math.min(x0, p.getX());
            z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX());
            z1 = Math.max(z1, p.getZ());
        }
        if (x0 <= x1) hold = new ChunkHold(level, x0, z0, x1, z1);
    }

    @Override
    void cancel() {
        if (hold != null) hold.release();
    }

    @Override
    boolean tick() {
        if (hold == null) hold();
        int budget = history.fast ? TunelConfig.MOUNTAIN_PER_TICK.get() * 2 : TunelConfig.BLOCKS_PER_TICK.get();
        while (budget-- > 0 && it.hasNext()) {
            Map.Entry<BlockPos, BlockState> e = it.next();
            BlockPos p = e.getKey();
            BlockState now = level.getBlockState(p);
            if (now.hasBlockEntity()) {
                boolean ours = history.barrels.contains(p) && now.is(Blocks.BARREL);
                if (!ours) continue; // cos, co gracz postawil po kopaniu
                if (level.getBlockEntity(p) instanceof Container c) c.clearContent();
            }
            level.setBlock(p, e.getValue(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
        if (it.hasNext()) return false;
        cancel();
        say(history.fast ? "Gotowe, teren wygląda jak wcześniej." : "Gora wrocila na miejsce.");
        return true;
    }
}
