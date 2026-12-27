package pl.drogi;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Konta graczy, wspolne dla wszystkich bankow w swiecie. */
class BankData extends SavedData {
    private final Map<UUID, Integer> accounts = new HashMap<>();

    static BankData get(Level level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(BankData::new, BankData::load), "drogi_bank");
    }

    private static BankData load(CompoundTag t, HolderLookup.Provider r) {
        BankData d = new BankData();
        for (String k : t.getAllKeys()) d.accounts.put(UUID.fromString(k), t.getInt(k));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        accounts.forEach((id, n) -> t.putInt(id.toString(), n));
        return t;
    }

    int balance(UUID id) {
        return accounts.getOrDefault(id, 0);
    }

    void change(UUID id, int by) {
        accounts.merge(id, by, Integer::sum);
        setDirty();
    }
}
