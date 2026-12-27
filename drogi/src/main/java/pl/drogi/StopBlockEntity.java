package pl.drogi;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Pamieta, ktora skrzynia jest na wyplaty, a ktora na towar. */
public class StopBlockEntity extends BlockEntity {
    @Nullable BlockPos pay;
    @Nullable BlockPos goods;
    @Nullable UUID owner;
    int tolls;
    int fuel;
    /** Ile kierowca czeka, 0 = nikt nie czeka. */
    int due;
    long nextReminder;

    public StopBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.STOP_BE.get(), p, s);
    }

    int cost() {
        return Payroll.SALARY + tolls + fuel;
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        if (pay != null) t.put("wyplata", NbtUtils.writeBlockPos(pay));
        if (goods != null) t.put("towar", NbtUtils.writeBlockPos(goods));
        if (owner != null) t.putUUID("wlasciciel", owner);
        t.putInt("przejazdy", tolls);
        t.putInt("paliwo", fuel);
        t.putInt("czeka", due);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        pay = NbtUtils.readBlockPos(t, "wyplata").orElse(null);
        goods = NbtUtils.readBlockPos(t, "towar").orElse(null);
        owner = t.hasUUID("wlasciciel") ? t.getUUID("wlasciciel") : null;
        tolls = t.getInt("przejazdy");
        fuel = t.getInt("paliwo");
        due = t.getInt("czeka");
    }
}
