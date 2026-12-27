package pl.datacenter;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Klik villagera identyfikatorem robi z niego technika. */
public class BadgeItem extends Item {
    private final boolean loader;

    public BadgeItem(Properties p, boolean loader) {
        super(p);
        this.loader = loader;
    }

    static void hire(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof BadgeItem badge) || !(e.getTarget() instanceof Villager v) || v.isBaby()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        if (v.getVillagerXp() > 0) {
            DataCenter.say(e.getEntity(), "Ten villager już handluje. Weź takiego, z którym nikt jeszcze nie handlował.");
            return;
        }
        Technician t = Technician.hire(v, badge.loader);
        if (t == null) return;
        e.getItemStack().consume(1, e.getEntity());
        if (badge.loader) {
            DataCenter.say(e.getEntity(), "§a" + t.getName().getString() + " nosi teraz węgiel ze skrzyń do generatorów i pieców. §fWypłata: " + Wages.LOADER + " zł co 5 minut.");
            return;
        }
        DataCenter.say(e.getEntity(), "§a" + t.getName().getString() + " pilnuje teraz serwerów"
                + (TerminalBlockEntity.nearest(t.level(), t.work) == null ? " w tej okolicy." : " przy najbliższym terminalu."));
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable(loader ? "tooltip.datacenter.kamizelka" : "tooltip.datacenter.identyfikator"));
    }
}
