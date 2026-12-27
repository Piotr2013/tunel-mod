package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Rozdzka skupu: klik osoby, potem skrzyni. Kucniecie i klik skrzyni wylacza skup. */
public class SaleWandItem extends Item {
    public SaleWandItem(Properties p) {
        super(p);
    }

    static void click(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof SaleWandItem) || !(e.getTarget() instanceof LivingEntity who) || who instanceof Player) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(who instanceof Staff) && !LicenseItem.canDrive(who)) {
            Drogi.say(e.getEntity(), "§eTo nie jest mieszkaniec.");
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putUUID("kto", who.getUUID());
        t.putString("imie", who.getName().getString());
        e.getItemStack().set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        int g = who.getPersistentData().getInt(SaleData.ACCOUNT);
        Drogi.say(e.getEntity(), "Wybrano: " + who.getName().getString() + (g > 0 ? " (konto: " + g / 100 + " zł)" : "") + ". Kliknij teraz skrzynię, z której towar ma się sam sprzedawać.");
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = c.getClickedPos();
        SaleData data = SaleData.get(level);
        if (!(level.getBlockEntity(pos) instanceof Container) || level.getBlockEntity(pos) instanceof DeviceBlockEntity || level.getBlockEntity(pos) instanceof PressBlockEntity) {
            Drogi.say(p, "Kliknij skrzynię albo beczkę.");
            return InteractionResult.SUCCESS;
        }
        if (p.isSecondaryUseActive()) {
            Drogi.say(p, data.unmark(pos) ? "§eTa skrzynia już niczego nie sprzedaje." : "Ta skrzynia nie była skrzynią skupu.");
            return InteractionResult.SUCCESS;
        }
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!t.hasUUID("kto")) {
            Drogi.say(p, "Najpierw kliknij mieszkańca, na którego konto mają iść pieniądze.");
            return InteractionResult.SUCCESS;
        }
        data.mark(pos, t.getUUID("kto"));
        Drogi.say(p, "§aSkrzynia skupu gotowa! §fDrewno, plony, kamień, węgiel, rudy i diamenty sprzedadzą się same, a pieniądze dostanie " + t.getString("imie") + ".");
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.rozdzka_skupu"));
    }
}
