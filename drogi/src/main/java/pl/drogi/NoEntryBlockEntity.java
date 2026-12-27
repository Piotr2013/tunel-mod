package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class NoEntryBlockEntity extends BlockEntity {
    public NoEntryBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.NO_ENTRY_BE.get(), p, s);
    }
}
