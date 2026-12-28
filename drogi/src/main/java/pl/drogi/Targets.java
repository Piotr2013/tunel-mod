package pl.drogi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/** Wszystko, co mozna napasc: bank, drukarnia, sklepy, stacja paliw i terminal data center. */
final class Targets {
    static final int RANGE = 96;
    private static final String DATA_CENTER = "datacenter:terminal_ai";
    private static final int FUEL_CASH = 120;
    private static final int DATA_CASH = 300;
    /** Po tylu tickach stacja albo data center ma znowu pelna kase. */
    private static final int REFILL = 24000;

    /** Miejsca bez wlasnej kasy: kiedy ostatnio je okradziono. */
    static final class Emptied extends SavedData {
        private final Map<BlockPos, Long> when = new HashMap<>();

        static Emptied get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Emptied::new, Emptied::load), "drogi_napady");
        }

        private static Emptied load(CompoundTag t, HolderLookup.Provider r) {
            Emptied e = new Emptied();
            for (String k : t.getAllKeys()) e.when.put(BlockPos.of(Long.parseLong(k)), t.getLong(k));
            return e;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
            when.forEach((p, n) -> t.putLong(Long.toString(p.asLong()), n));
            return t;
        }
    }

    private static boolean dataCenter(BlockState s) {
        return s.hasBlockEntity() && BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals(DATA_CENTER);
    }

    static boolean is(BlockState s) {
        if (s.getBlock() instanceof CityBlock c) return switch (c.kind) {
            case VAULT, PRESS, SHOP, DEALER, GARAGE, RESTAURANT -> true;
            default -> false;
        };
        return s.getBlock() instanceof FuelBlock || dataCenter(s);
    }

    /** Nazwa do zdania "napad na ...". */
    static String name(BlockState s) {
        if (s.getBlock() instanceof CityBlock c) return switch (c.kind) {
            case VAULT -> "bank";
            case PRESS -> "drukarnię pieniędzy";
            case DEALER -> "salon aut";
            case GARAGE -> "warsztat";
            case RESTAURANT -> "restaurację";
            default -> "sklep";
        };
        return s.getBlock() instanceof FuelBlock ? "stację paliw" : "data center";
    }

    static int cash(Level level, BlockPos p) {
        BlockEntity be = level.getBlockEntity(p);
        if (be instanceof VaultBlockEntity v) return v.cash;
        if (be instanceof PressBlockEntity x) return x.printed;
        if (be instanceof ShopBlockEntity s) return Math.max(0, s.till / 100);
        BlockState b = level.getBlockState(p);
        if (!is(b) || !(level instanceof ServerLevel server)) return 0;
        int full = dataCenter(b) ? DATA_CASH : FUEL_CASH;
        Long last = Emptied.get(server).when.get(p);
        return last == null ? full : (int) Math.min(full, (level.getGameTime() - last) * full / REFILL);
    }

    /** Zabiera gotowke, a z minusem oddaje odzyskana. */
    static void take(Level level, BlockPos p, int n) {
        BlockEntity be = level.getBlockEntity(p);
        if (be instanceof VaultBlockEntity v) v.add(-n);
        else if (be instanceof PressBlockEntity x) {
            x.printed -= n;
            x.setChanged();
        } else if (be instanceof ShopBlockEntity s) {
            s.till -= n * 100;
            s.setChanged();
        } else if (level instanceof ServerLevel server && is(level.getBlockState(p))) {
            Emptied e = Emptied.get(server);
            if (n > 0) e.when.put(p.immutable(), level.getGameTime());
            else e.when.remove(p);
            e.setDirty();
        } else if (n < 0) BankData.get(level).store(-n);
    }

    /** Miejsca w okolicy, w ktorych jest co ukrasc. */
    static List<BlockPos> around(ServerLevel level, BlockPos at) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockEntity be : Places.all(level, at, RANGE, BlockEntity.class)) if (is(be.getBlockState())) out.add(be.getBlockPos());
        BlockPos fuel = FuelBlock.nearest(level, at);
        if (fuel != null) out.add(fuel);
        out.removeIf(p -> cash(level, p) < (level.getBlockEntity(p) instanceof VaultBlockEntity ? 100 : 40));
        return out;
    }

    private Targets() {}
}
