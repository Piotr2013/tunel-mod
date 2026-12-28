package pl.drogi;

import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Cennik sklepu. Skup liczony w groszach za sztuke. */
final class Prices {
    record Offer(ItemStack goods, int zl) {}

    static List<Offer> shelf() {
        return List.of(o(Drogi.HOTDOG.get(), 1, 5), o(Drogi.COFFEE.get(), 1, 3), o(Items.BREAD, 1, 3), o(Items.APPLE, 1, 2),
                o(Items.COOKED_BEEF, 1, 6), o(Items.COOKIE, 4, 2), o(Items.TORCH, 8, 3), o(Items.COAL, 4, 4),
                o(Drogi.AMMO.get(), 8, 8), o(Items.PAPER, 8, 3), o(Items.BUCKET, 1, 20), o(Items.IRON_INGOT, 1, 6), o(Drogi.GAZETTE.get(), 1, 2), o(Drogi.PHONE.get(), 1, 60));
    }

    private static Offer o(Item i, int n, int zl) {
        return new Offer(new ItemStack(i, n), zl);
    }

    static int buys(ItemStack s) {
        if (s.is(ItemTags.LOGS)) return 25;
        if (s.is(Items.WHEAT)) return 25;
        if (s.is(Items.CARROT) || s.is(Items.POTATO) || s.is(Items.BEETROOT) || s.is(Items.APPLE)) return 15;
        if (s.is(Items.COBBLESTONE) || s.is(Items.COBBLED_DEEPSLATE)) return 3;
        if (s.is(Items.COAL)) return 50;
        if (s.is(Items.RAW_IRON)) return 150;
        if (s.is(Items.RAW_GOLD)) return 300;
        if (s.is(Items.RAW_COPPER) || s.is(Items.REDSTONE)) return 20;
        if (s.is(Items.LAPIS_LAZULI)) return 30;
        if (s.is(Items.DIAMOND)) return 2500;
        return 0;
    }

    /** Skupiony towar sklep odsprzedaje dwa razy drozej, drobnice w paczkach po 16. */
    static Offer resale(Item i, int have) {
        int g = buys(new ItemStack(i)) * 2;
        int n = g >= 100 ? 1 : 16;
        return have < n ? null : new Offer(new ItemStack(i, n), Math.max(1, (g * n + 99) / 100));
    }

    private Prices() {}
}
