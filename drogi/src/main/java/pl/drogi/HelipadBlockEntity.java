package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class HelipadBlockEntity extends BlockEntity {
    public HelipadBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.HELIPAD_BE.get(), p, s);
    }
}
