package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BoardBlockEntity extends BlockEntity {
    public static final int MAX = 32;
    public String text = "";
    public int style;
    public boolean lit = true;
    /** Tylko tablica miasta: przekreslona, czyli koniec miasta. */
    public boolean end;

    public BoardBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.BOARD_BE.get(), p, s);
    }

    void set(String text, int style, boolean lit) {
        String t = net.minecraft.util.StringUtil.filterText(text).strip();
        this.text = t.length() > MAX ? t.substring(0, MAX) : t;
        this.style = BoardStyle.of(style).ordinal();
        this.lit = lit;
        changed();
    }

    void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putString("napis", text);
        t.putInt("styl", style);
        t.putBoolean("swieci", lit);
        t.putBoolean("koniec", end);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        text = t.getString("napis");
        style = t.getInt("styl");
        lit = !t.contains("swieci") || t.getBoolean("swieci");
        end = t.getBoolean("koniec");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider r) {
        return saveCustomOnly(r);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
