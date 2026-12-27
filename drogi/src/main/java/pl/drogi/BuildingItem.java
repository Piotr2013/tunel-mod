package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Plan gotowego budynku: zielona ramka pokazuje, gdzie stanie, klik go buduje. */
public class BuildingItem extends Item {
    public final Building building;

    public BuildingItem(Properties p, Building b) {
        super(p);
        this.building = b;
    }

    public static BlockPos ground(Level level, BlockPos clicked) {
        return level.getBlockState(clicked).canBeReplaced() ? clicked.below() : clicked;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos ground = ground(level, c.getClickedPos());
        if (!Building.canBuild(level, ground, building.plan(ground, c.getHorizontalDirection()))) {
            p.displayClientMessage(Component.literal("§cTu się nie zmieści. Ramka musi być zielona, wyrównaj teren."), true);
            return InteractionResult.FAIL;
        }
        building.build(level, ground, c.getHorizontalDirection(), p);
        level.playSound(null, ground, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 0.8F);
        Drogi.say(p, building == Building.POLICE ? "§aKomisariat gotowy! §fRadiowóz stoi w garażu, kliknij odznaką villagera obok. Podjazd połącz z drogą."
                : "§aBank gotowy! §fZatrudnij kasjerów i ochroniarza umową, a do furgonetki z tyłu daj kierowcę. Asfalt za bankiem połącz z drogą do fabryki.");
        Drogi.say(p, "Dostajesz 2 karty dostępu. Ochronę włączysz w panelu" + (building == Building.POLICE ? " w biurze." : " na piętrze, za drzwiami na kartę."));
        c.getItemInHand().consume(1, p);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.plan"));
    }
}
