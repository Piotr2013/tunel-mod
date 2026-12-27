package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class VaultBlockEntity extends BlockEntity {
    static final int START = 500;
    int cash = START;

    public VaultBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.VAULT_BE.get(), p, s);
    }

    void add(int n) {
        cash += n;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("kasa", cash);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        if (t.contains("kasa")) cash = t.getInt("kasa");
    }
}
