package pl.drogi;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TollBlockEntity extends BlockEntity {
    private static final int[] PRICES = {1, 2, 4, 8, 16};
    @Nullable private UUID owner;
    private int price;
    private int bank;

    public TollBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.TOLL_BE.get(), p, s);
    }

    void setOwner(UUID id) {
        owner = id;
        setChanged();
    }

    boolean isOwner(Player p) {
        return p.getUUID().equals(owner);
    }

    int price() {
        return PRICES[Math.floorMod(price, PRICES.length)];
    }

    int bank() {
        return bank;
    }

    void add(int n) {
        bank += n;
        setChanged();
    }

    void nextPrice(Player p) {
        price = (price + 1) % PRICES.length;
        setChanged();
        Drogi.say(p, "Cena przejazdu: " + price() + " zł. W kasie: " + bank + " zł.");
    }

    void collect(Player p) {
        Drogi.say(p, bank == 0 ? "Kasa jest pusta." : "Zabrano z kasy " + bank + " zł.");
        Money.give(p, bank);
        bank = 0;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        if (owner != null) t.putUUID("wlasciciel", owner);
        t.putInt("cena", price);
        t.putInt("kasa", bank);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        owner = t.hasUUID("wlasciciel") ? t.getUUID("wlasciciel") : null;
        price = t.getInt("cena");
        bank = t.getInt("kasa");
    }
}
