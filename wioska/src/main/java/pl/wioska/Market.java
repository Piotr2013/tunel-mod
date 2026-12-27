package pl.wioska;

import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * Sklep z moda Drogi, bez zaleznosci miedzy modami. Funkcja sklepu:
 * ItemStack -> grosze za towar (sklep zabiera stos), Integer (glod) -> cena jedzenia w groszach albo 0,
 * Boolean -> czy sklep jest czynny.
 */
@SuppressWarnings("rawtypes")
final class Market {
    static final BlockCapability<Function, Void> SHOP = BlockCapability.createVoid(ResourceLocation.fromNamespaceAndPath("drogi", "sklep"), Function.class);
    private static final int RANGE = 64;

    @Nullable
    static BlockPos find(Level level, BlockPos at) {
        BlockPos best = null;
        int r = (RANGE >> 4) + 1;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            LevelChunk c = level.getChunkSource().getChunkNow((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            if (c == null) continue;
            for (BlockEntity be : c.getBlockEntities().values()) {
                BlockPos p = be.getBlockPos();
                if (p.closerThan(at, RANGE) && (best == null || p.distSqr(at) < best.distSqr(at)) && open(level, p)) best = p;
            }
        }
        return best;
    }

    static boolean open(Level level, BlockPos p) {
        return Boolean.TRUE.equals(ask(level, p, Boolean.TRUE));
    }

    static int money(Level level, BlockPos p, Object what) {
        return ask(level, p, what) instanceof Integer n ? n : 0;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static Object ask(Level level, BlockPos p, Object what) {
        Function shop = level.getCapability(SHOP, p);
        return shop == null ? null : shop.apply(what);
    }

    /** Pieniadze jako przedmioty, gdy jest mod Drogi. */
    static ItemStack coins(int zl) {
        Item i = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("drogi", "zl_1")).orElse(null);
        return i == null ? ItemStack.EMPTY : new ItemStack(i, Math.min(64, zl));
    }

    private Market() {}
}
