package pl.drogi;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Skrzynie skupu. Co do nich trafi, sprzedaje sie samo, a grosze ida na konto wybranej osoby.
 * Konto lezy w danych stworzenia pod kluczem ACCOUNT; mod Wioska przelewa je do oszczednosci pracownika.
 */
class SaleData extends SavedData {
    static final String ACCOUNT = "drogi_konto";
    static final int SHOP_RANGE = 64;
    /** Bez sklepu w poblizu towar jedzie do hurtowni, ktora placi mniej. */
    static final int WHOLESALE = 80;

    final Map<BlockPos, UUID> chests = new HashMap<>();
    private final Map<UUID, Integer> pending = new HashMap<>();

    static SaleData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SaleData::new, SaleData::load), "drogi_skup");
    }

    private static SaleData load(CompoundTag t, HolderLookup.Provider r) {
        SaleData d = new SaleData();
        for (Tag x : t.getList("skrzynie", Tag.TAG_COMPOUND)) d.chests.put(BlockPos.of(((CompoundTag) x).getLong("p")), ((CompoundTag) x).getUUID("kto"));
        CompoundTag c = t.getCompound("konta");
        for (String k : c.getAllKeys()) d.pending.put(UUID.fromString(k), c.getInt(k));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag l = new ListTag();
        chests.forEach((p, id) -> {
            CompoundTag x = new CompoundTag();
            x.putLong("p", p.asLong());
            x.putUUID("kto", id);
            l.add(x);
        });
        t.put("skrzynie", l);
        CompoundTag c = new CompoundTag();
        pending.forEach((id, n) -> c.putInt(id.toString(), n));
        t.put("konta", c);
        return t;
    }

    void mark(BlockPos p, UUID who) {
        chests.put(p.immutable(), who);
        setDirty();
    }

    boolean unmark(BlockPos p) {
        boolean had = chests.remove(p) != null;
        if (had) setDirty();
        return had;
    }

    void tick(ServerLevel level) {
        for (BlockPos p : java.util.List.copyOf(chests.keySet())) {
            if (!level.isLoaded(p)) continue;
            Container c = HopperBlockEntity.getContainerAt(level, p);
            if (c == null) {
                unmark(p);
                continue;
            }
            int g = sell(level, p, c);
            if (g == 0) continue;
            pending.merge(chests.get(p), g, Integer::sum);
            setDirty();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
            level.playSound(null, p, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 1.4F);
        }
        for (UUID id : java.util.List.copyOf(pending.keySet())) if (level.getEntity(id) instanceof Entity e && e.isAlive()) {
            e.getPersistentData().putInt(ACCOUNT, e.getPersistentData().getInt(ACCOUNT) + pending.remove(id));
            setDirty();
        }
    }

    /** Najpierw skupuje otwarty sklep w poblizu, reszte hurtownia. */
    private static int sell(ServerLevel level, BlockPos at, Container c) {
        int sum = 0;
        ShopBlockEntity shop = null;
        boolean looked = false;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            int g = s.isEmpty() ? 0 : Prices.buys(s);
            if (g == 0) continue;
            if (!looked) {
                looked = true;
                for (ShopBlockEntity x : Places.all(level, at, SHOP_RANGE, ShopBlockEntity.class)) if (Boolean.TRUE.equals(x.trade(true))) {
                    shop = x;
                    break;
                }
            }
            if (shop != null) sum += (Integer) shop.trade(s);
            sum += g * s.getCount() * WHOLESALE / 100;
            c.setItem(i, ItemStack.EMPTY);
        }
        if (looked) c.setChanged();
        return sum;
    }
}
