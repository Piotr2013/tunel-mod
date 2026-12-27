package pl.wioska;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Wszystko, czego trzeba do wlasnego domu. */
public class KitItem extends Item {
    public KitItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            stack.consume(1, player);
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Wioska.ENTRANCE.asItem()));
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Wioska.GARAGE.asItem()));
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Wioska.HIDDEN_CHEST.asItem()));
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Items.RED_BED));
            if (!player.getInventory().hasAnyMatching(s -> s.is(Wioska.WAND.get()))) {
                ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Wioska.WAND.get()));
            }
            player.sendSystemMessage(Component.literal("[Wioska] Zbuduj dom, postaw znaczniki i łóżko, a potem kliknij łóżko różdżką."));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.wioska.zestaw"));
    }
}
