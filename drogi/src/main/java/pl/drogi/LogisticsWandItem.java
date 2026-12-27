package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Klik: przystanek, potem skrzynia na wyplate, potem skrzynia na towar. */
public class LogisticsWandItem extends Item {
    static final int RANGE = 12;

    public LogisticsWandItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        Level level = c.getLevel();
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos pos = c.getClickedPos();
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (level.getBlockEntity(pos) instanceof StopBlockEntity be) {
            be.owner = p.getUUID();
            be.setChanged();
            t.putLong("przystanek", pos.asLong());
            t.putBoolean("towar", false);
            s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
            if (!level.getBlockState(pos).getValue(StopBlock.UNLOAD)) Drogi.say(p, "§eTo przystanek załadunku. Wypłaty są przy rozładunku, kliknij go pustą ręką, żeby zmienić.");
            else Drogi.say(p, "Przystanek wybrany. Kliknij teraz skrzynię na §eWYPŁATĘ§f.");
            return InteractionResult.SUCCESS;
        }
        if (!t.contains("przystanek") || !(level.getBlockEntity(BlockPos.of(t.getLong("przystanek"))) instanceof StopBlockEntity stop)) {
            Drogi.say(p, "Najpierw kliknij przystanek rozładunku.");
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof Container)) {
            Drogi.say(p, "To nie jest skrzynia.");
            return InteractionResult.SUCCESS;
        }
        if (!pos.closerThan(stop.getBlockPos(), RANGE)) {
            Drogi.say(p, "§cZa daleko. Skrzynia musi stać do " + RANGE + " bloków od przystanku.");
            return InteractionResult.SUCCESS;
        }
        if (!t.getBoolean("towar")) {
            stop.pay = pos.immutable();
            if (pos.equals(stop.goods)) stop.goods = null;
            t.putBoolean("towar", true);
            s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
            Drogi.say(p, "§aSkrzynia wypłat ustawiona. §fWkładaj tu szmaragdy. Teraz kliknij skrzynię na §eTOWAR§f.");
        } else if (pos.equals(stop.pay)) {
            Drogi.say(p, "§cTo jest już skrzynia wypłat. Kliknij inną.");
        } else {
            stop.goods = pos.immutable();
            s.remove(DataComponents.CUSTOM_DATA);
            Drogi.say(p, "§aSkrzynia na towar ustawiona. Gotowe!");
        }
        stop.setChanged();
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.rozdzka"));
    }
}
