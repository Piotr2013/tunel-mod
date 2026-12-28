package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

/** Dwa klikniecia i droga gotowa. Shift + klik cofa ostatnia. */
public class RoadWandItem extends Item {
    public RoadWandItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        Player p = c.getPlayer();
        Level level = c.getLevel();
        if (p == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive()) {
            undo(p);
            return InteractionResult.SUCCESS;
        }
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        BlockPos at = c.getClickedPos();
        if (!t.contains("poczatek") || !t.getString("swiat").equals(level.dimension().location().toString())) {
            t.putLong("poczatek", at.asLong());
            t.putString("swiat", level.dimension().location().toString());
            s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
            Drogi.say(p, "Początek drogi zaznaczony. §eKliknij teraz jej koniec§f, do " + RoadBuilder.FAR + " bloków stąd.");
            return InteractionResult.SUCCESS;
        }
        s.remove(DataComponents.CUSTOM_DATA);
        int n = RoadBuilder.between(level, BlockPos.of(t.getLong("poczatek")), at, p);
        if (n < 0) Drogi.say(p, "§eNie da się tam poprowadzić drogi. Teren jest za stromy albo coś zasłania przejście. Spróbuj na raty, bliżej siebie.");
        else {
            level.playSound(null, at, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1, 0.7F);
            Drogi.say(p, "§aDroga gotowa, " + n + " bloków asfaltu. §fShift + klik różdżką ją cofa.");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        if (!level.isClientSide && p.isSecondaryUseActive()) undo(p);
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand), level.isClientSide);
    }

    private static void undo(Player p) {
        Drogi.say(p, RoadBuilder.undo(p) ? "§aOstatnia droga cofnięta." : "Nie ma drogi do cofnięcia.");
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.rozdzka_drog"));
    }
}
