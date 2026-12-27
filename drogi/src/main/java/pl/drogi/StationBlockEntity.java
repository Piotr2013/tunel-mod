package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Komisariat: obok tego bloku siedza aresztowani. */
public class StationBlockEntity extends BlockEntity {
    public StationBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.STATION_BE.get(), p, s);
    }
}
