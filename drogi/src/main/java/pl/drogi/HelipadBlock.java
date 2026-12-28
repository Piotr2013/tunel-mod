package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Srodek ladowiska. Helikoptery ratunkowe szukaja go przy szpitalu. */
public class HelipadBlock extends Block implements EntityBlock {
    public HelipadBlock(Properties p) {
        super(p);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new HelipadBlockEntity(p, s);
    }
}
