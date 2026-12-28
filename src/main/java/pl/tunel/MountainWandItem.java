package pl.tunel;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Dwa klikniecia zaznaczaja teren, klik w powietrzu pokazuje ustawienia gory. */
public class MountainWandItem extends Item {
    public MountainWandItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        if (c.getPlayer() instanceof ServerPlayer p) Mountains.mark(p, c.getClickedPos());
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        if (p instanceof ServerPlayer sp) Mountains.menu(sp);
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity e, int slot, boolean selected) {
        if (selected && e instanceof ServerPlayer p && p.tickCount % 10 == 0) Mountains.outline(p);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.tunel.rozdzka_gor"));
    }
}
