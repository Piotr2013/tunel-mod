package pl.datacenter;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class PartBlockEntity extends BlockEntity {
    @Nullable BlockPos main;

    public PartBlockEntity(BlockPos p, BlockState s) {
        super(DataCenter.PART_BE.get(), p, s);
    }

    @Nullable
    GeneratorBlockEntity generator() {
        return main != null && level != null && level.isLoaded(main) && level.getBlockEntity(main) instanceof GeneratorBlockEntity g ? g : null;
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        if (main != null) t.putLong("generator", main.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        main = t.contains("generator") ? BlockPos.of(t.getLong("generator")) : null;
    }
}
