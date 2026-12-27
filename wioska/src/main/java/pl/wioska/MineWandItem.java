package pl.wioska;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Rozdzka kopalni: dwa rogi terenu bez limitu, ramka widoczna na zywo. Jeden teren moze dostac wielu gornikow. */
public class MineWandItem extends Item {
    /** 0 = do dna swiata. */
    static final int[] DEPTHS = {10, 20, 50, 0, 5};

    public MineWandItem(Properties p) {
        super(p);
    }

    private static CompoundTag data(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    @Nullable
    private static BlockPos pos(CompoundTag t, String k) {
        return t.contains(k) ? BlockPos.of(t.getLong(k)) : null;
    }

    private static int depth(CompoundTag t) {
        return DEPTHS[Math.floorMod(t.getInt("glebokosc"), DEPTHS.length)];
    }

    static String depthName(int d) {
        return d == 0 ? "do dna świata" : d + " bloków";
    }

    /** Dolny rog. Gdy oba rogi sa na podobnej wysokosci, teren siega w dol na ustawiona glebokosc. */
    static BlockPos bottom(Level level, BlockPos a, BlockPos b, int depth) {
        if (Math.abs(a.getY() - b.getY()) >= 3) return b;
        int min = level.getMinBuildHeight();
        return b.atY(depth == 0 ? min : Math.max(min, Math.min(a.getY(), b.getY()) - depth + 1));
    }

    /** Ramka dla klienta: gotowy teren albo od pierwszego rogu do celownika. */
    @Nullable
    public static AABB frame(Level level, ItemStack s, @Nullable BlockPos cursor) {
        CompoundTag t = data(s);
        BlockPos a = pos(t, "a"), b = pos(t, "b");
        if (a == null) return null;
        if (b == null) b = cursor == null ? a : cursor;
        BlockPos low = bottom(level, a, b, depth(t));
        return AABB.encapsulatingFullBlocks(a, low).minmax(new AABB(b));
    }

    static void click(ItemStack s, Worker w, Player p) {
        if (w.job() != Worker.Job.MINER) {
            WandItem.say(p, "§eTo nie jest górnik. Daj mu najpierw kilof.");
            return;
        }
        CompoundTag t = data(s);
        BlockPos a = pos(t, "a"), b = pos(t, "b");
        if (a == null || b == null) {
            t.putUUID("gornik", w.getUUID());
            s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
            WandItem.say(p, "Wybrano: " + w.getName().getString() + ". Kliknij teraz dwa rogi kopalni.");
        } else w.setMine(a, bottom(w.level(), a, b, depth(t)), p);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        CompoundTag t = data(s);
        BlockPos at = c.getClickedPos(), a = pos(t, "a");
        if (a == null || t.contains("b")) {
            t.putLong("a", at.asLong());
            t.remove("b");
            WandItem.say(p, "§aPierwszy róg ustawiony. §fIdź i kliknij drugi, teren może być dowolnie duży. Głębokość: " + depthName(depth(t)) + ".");
        } else {
            t.putLong("b", at.asLong());
            BlockPos low = bottom(level, a, at, depth(t));
            WandItem.say(p, "§aTeren gotowy: §f" + (Math.abs(a.getX() - at.getX()) + 1) + " na " + (Math.abs(a.getZ() - at.getZ()) + 1)
                    + ", głębokość " + (Math.max(a.getY(), at.getY()) - Math.min(a.getY(), low.getY()) + 1) + ".");
            if (t.hasUUID("gornik") && level.getEntity(t.getUUID("gornik")) instanceof Worker w && w.isAlive()) w.setMine(a, low, p);
            else WandItem.say(p, "Kliknij teraz górników, którzy mają tu kopać.");
            t.remove("gornik");
        }
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        return InteractionResult.SUCCESS;
    }

    /** Klik w powietrze zmienia glebokosc, z kucaniem czysci. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(s);
        if (p.isSecondaryUseActive()) {
            s.remove(DataComponents.CUSTOM_DATA);
            WandItem.say(p, "Różdżka kopalni wyczyszczona.");
        } else {
            CompoundTag t = data(s);
            t.putInt("glebokosc", (t.getInt("glebokosc") + 1) % DEPTHS.length);
            s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
            WandItem.say(p, "Głębokość kopalni: §e" + depthName(depth(t)) + "§f. Kliknij górnika, żeby ją ustawić.");
        }
        return InteractionResultHolder.success(s);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.wioska.rozdzka_kopalni"));
        t.add(Component.translatable("tooltip.wioska.rozdzka_kopalni2"));
    }
}
