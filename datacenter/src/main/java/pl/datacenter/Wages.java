package pl.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/** Pensja technika: raz na dzien, z terminala albo ze skrzyni obok. */
final class Wages {
    static final int DAY = 24000;
    static final int TECHNICIAN = 5;
    static final int LOADER = 4;
    private static final int RANGE = 8;
    private static final int[] VALUES = {200, 100, 50, 20, 10, 5, 2, 1};

    private static Item money(int value) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("drogi", "zl_" + value)).orElse(value == 1 ? Items.EMERALD : Items.AIR);
    }

    static int count(Container c) {
        int n = 0;
        for (int v : VALUES) if (money(v) != Items.AIR) n += c.countItem(money(v)) * v;
        return n;
    }

    static boolean take(Level level, BlockPos at, Container c, int amount) {
        int left = count(c) - amount;
        if (left < 0) return false;
        for (int v : VALUES) {
            Item m = money(v);
            if (m == Items.AIR) continue;
            for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(m)) c.setItem(i, ItemStack.EMPTY);
        }
        for (int v : VALUES) {
            Item m = money(v);
            if (m == Items.AIR) continue;
            while (left >= v) {
                int n = Math.min(64, left / v);
                left -= n * v;
                ItemStack rest = HopperBlockEntity.addItem(null, c, new ItemStack(m, n), null);
                if (!rest.isEmpty()) Block.popResource(level, at.above(), rest);
            }
        }
        c.setChanged();
        return true;
    }

    /** Podwojna skrzynia liczy sie jako jedna. */
    private static Container box(Level level, BlockPos p, Container c) {
        var s = level.getBlockState(p);
        if (!(s.getBlock() instanceof net.minecraft.world.level.block.ChestBlock chest)) return c;
        Container both = net.minecraft.world.level.block.ChestBlock.getContainer(chest, s, level, p, true);
        return both == null ? c : both;
    }

    static boolean pay(Level level, BlockPos work, int amount) {
        return look(level, work, amount, true);
    }

    static boolean ready(Level level, BlockPos work, int amount) {
        return look(level, work, amount, false);
    }

    private static boolean look(Level level, BlockPos work, int amount, boolean take) {
        for (BlockPos p : BlockPos.betweenClosed(work.offset(-RANGE, -3, -RANGE), work.offset(RANGE, 3, RANGE))) {
            if (!level.getBlockState(p).hasBlockEntity() || !(level.getBlockEntity(p) instanceof Container c)) continue;
            c = box(level, p, c);
            if (take ? take(level, p.immutable(), c, amount) : count(c) >= amount) return true;
        }
        return false;
    }

    static void remind(Level level, BlockPos at, String text) {
        for (Player p : level.players()) if (p.blockPosition().closerThan(at, 48)) DataCenter.say(p, text);
    }

    private Wages() {}
}
