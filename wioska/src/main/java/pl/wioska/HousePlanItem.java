package pl.wioska;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class HousePlanItem extends Item {
    public final HouseBuilder.Size size;

    public HousePlanItem(Properties p, HouseBuilder.Size size) {
        super(p);
        this.size = size;
    }

    /** Klikniecie w trawe liczy sie jak klikniecie w ziemie pod nia. */
    public static BlockPos ground(Level level, BlockPos clicked) {
        return level.getBlockState(clicked).canBeReplaced() ? clicked.below() : clicked;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Level level = c.getLevel();
        Player player = c.getPlayer();
        if (level.isClientSide || player == null) return InteractionResult.sidedSuccess(level.isClientSide);
        BlockPos ground = ground(level, c.getClickedPos());
        Map<BlockPos, BlockState> plan = HouseBuilder.plan(size, ground, c.getHorizontalDirection());
        if (!HouseBuilder.canBuild(level, ground, plan)) {
            player.displayClientMessage(Component.literal("§cTu się nie zmieści. Ramka musi być zielona."), true);
            return InteractionResult.FAIL;
        }
        HouseBuilder.build(level, plan);
        level.playSound(null, ground, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
        player.displayClientMessage(Component.literal("§aDom gotowy! Różdżką kliknij pracownika, a potem łóżko."), true);
        c.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.wioska.plan"));
    }
}
