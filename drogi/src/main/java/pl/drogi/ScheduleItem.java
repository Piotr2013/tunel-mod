package pl.drogi;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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

/** Klikasz przystanki po kolei, a na koncu pojazd. */
public class ScheduleItem extends Item {
    public ScheduleItem(Properties p) {
        super(p);
    }

    private static long[] stops(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLongArray("trasa");
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        BlockPos pos = c.getClickedPos();
        if (c.getPlayer() == null || !(c.getLevel().getBlockState(pos).getBlock() instanceof StopBlock || c.getLevel().getBlockState(pos).getBlock() instanceof TransferBlock)) return InteractionResult.PASS;
        if (c.getLevel().isClientSide) return InteractionResult.SUCCESS;
        long[] old = stops(s), now = Arrays.copyOf(old, old.length + 1);
        now[old.length] = pos.asLong();
        CompoundTag t = new CompoundTag();
        t.putLongArray("trasa", now);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        Drogi.say(c.getPlayer(), "Przystanek " + now.length + " dodany. " + (now.length < 2 ? "Kliknij następny." : "Kliknij następny albo pojazd."));
        return InteractionResult.SUCCESS;
    }

    static InteractionResult use(ItemStack s, Vehicle v, Player p) {
        long[] stops = stops(s);
        if (stops.length < 2) {
            Drogi.say(p, "Najpierw kliknij co najmniej 2 przystanki.");
            return InteractionResult.CONSUME;
        }
        if (v.kind == Kind.VAN || v.kind == Kind.BANK_HELI) {
            Drogi.say(p, "§ePojazd bankowy nie potrzebuje rozkładu, sam wozi pieniądze.");
            return InteractionResult.CONSUME;
        }
        v.route.clear();
        for (long l : stops) v.route.add(BlockPos.of(l));
        v.stop = 0;
        Drogi.say(p, "§aTrasa ustawiona: " + stops.length + " przystanki."
                + (v.mobDriver() == null ? v.kind.helicopter() ? " Potrzebny jeszcze pilot. Kliknij villagera hełmem pilota." : v.kind.air() ? " §eSamolotem latasz tylko Ty." : " Potrzebny jeszcze kierowca z prawem jazdy." : ""));
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!p.isSecondaryUseActive() || !s.has(DataComponents.CUSTOM_DATA)) return InteractionResultHolder.pass(s);
        s.remove(DataComponents.CUSTOM_DATA);
        if (!level.isClientSide) Drogi.say(p, "Rozkład wyczyszczony.");
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.rozklad"));
    }
}
