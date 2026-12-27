package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Pieniadze w zlotowkach. Platnosc sama wydaje reszte. */
public class Money extends Item {
    static final int[] VALUES = {1, 2, 5, 10, 20, 50, 100, 200};
    final int value;

    public Money(Properties p, int value) {
        super(p);
        this.value = value;
    }

    static int value(ItemStack s) {
        return s.getItem() instanceof Money m ? m.value * s.getCount() : 0;
    }

    static int count(Container c) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) n += value(c.getItem(i));
        return n;
    }

    /** Rozmienia kwote na jak najmniej monet i banknotow. */
    static List<ItemStack> stacks(int amount) {
        List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = VALUES.length - 1; i >= 0; i--) {
            int n = amount / VALUES[i];
            amount %= VALUES[i];
            while (n > 0) {
                int k = Math.min(64, n);
                out.add(new ItemStack(Drogi.MONEY.get(i).get(), k));
                n -= k;
            }
        }
        return out;
    }

    private static void clear(Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).getItem() instanceof Money) c.setItem(i, ItemStack.EMPTY);
    }

    static void give(Player p, int amount) {
        stacks(amount).forEach(s -> ItemHandlerHelper.giveItemToPlayer(p, s));
    }

    /** Pobiera od gracza. Gracz w kreatywnym placi za darmo. */
    static boolean pay(Player p, int amount) {
        if (p.hasInfiniteMaterials()) return true;
        int have = count(p.getInventory());
        if (have < amount) return false;
        clear(p.getInventory());
        give(p, have - amount);
        return true;
    }

    static boolean take(Level level, BlockPos at, Container c, int amount) {
        int have = count(c);
        if (have < amount) return false;
        clear(c);
        for (ItemStack s : stacks(have - amount)) {
            ItemStack left = HopperBlockEntity.addItem(null, c, s, null);
            if (!left.isEmpty()) Block.popResource(level, at.above(), left);
        }
        c.setChanged();
        return true;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.literal("§7Razem: " + value(s) + " zł"));
    }
}
