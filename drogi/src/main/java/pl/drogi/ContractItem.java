package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Umowa o prace: villager zostaje pracownikiem najblizszego wolnego miejsca. */
public class ContractItem extends Item {
    public ContractItem(Properties p) {
        super(p);
    }

    static void click(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof ContractItem) || !(e.getTarget() instanceof Villager v) || v.isBaby()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        BlockPos post = Staff.vacancy(v.level(), v.blockPosition());
        if (v.getVillagerXp() > 0) Drogi.say(e.getEntity(), "Ten villager już handluje. Weź takiego, z którym nikt nie handlował.");
        else if (post == null) Drogi.say(e.getEntity(), "§eW promieniu " + Staff.RANGE + " bloków nie ma wolnego miejsca pracy (okienko, skarbiec, prasa, lada, salon, podnośnik, szpital, poczta, szkoła, restauracja, urząd albo sąd).");
        else {
            Staff s = Staff.hire(v, post);
            if (s == null) return;
            e.getItemStack().consume(1, e.getEntity());
            Drogi.say(e.getEntity(), "§aZatrudniono: " + s.getName().getString() + ". §fWypłata: " + Wages.of(s.role()) + " zł co 5 minut ze skrzyni do 8 bloków od miejsca pracy. Pierwszą weźmie od razu, gdy włożysz złotówki. Cennik: /cennik");
        }
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.umowa"));
    }
}
