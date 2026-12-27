package pl.drogi;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Kladzie od razu 8 blokow drogi o szerokosci 5, z linia na srodku. */
public class RollerItem extends Item {
    static final int LENGTH = 8;

    public RollerItem(Properties p) {
        super(p);
    }

    static Map<BlockPos, BlockState> plan(Level level, BlockPos from, Direction dir) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        Direction side = dir.getClockWise();
        int y = from.getY();
        for (int i = 0; i < LENGTH; i++) {
            BlockPos mid = from.relative(dir, i).atY(y);
            if (!level.getBlockState(mid.above()).canBeReplaced()) y++;
            else if (level.getBlockState(mid).canBeReplaced()) y--;
            for (int w = -2; w <= 2; w++) {
                BlockPos p = from.relative(dir, i).relative(side, w).atY(y);
                BlockState now = level.getBlockState(p);
                if (now.hasBlockEntity() || now.getDestroySpeed(level, p) < 0 || now.is(Drogi.ROAD) && w != 0) continue;
                out.put(p, w == 0 ? Drogi.LINE.get().defaultBlockState().setValue(LineBlock.AXIS, dir.getAxis()) : Drogi.ASPHALT.get().defaultBlockState());
            }
        }
        return out;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Level level = c.getLevel();
        Player p = c.getPlayer();
        if (level.isClientSide || p == null) return InteractionResult.sidedSuccess(level.isClientSide);
        BlockPos from = level.getBlockState(c.getClickedPos()).canBeReplaced() ? c.getClickedPos().below() : c.getClickedPos();
        Map<BlockPos, BlockState> plan = plan(level, from, c.getHorizontalDirection());
        Item asphalt = Drogi.ASPHALT.asItem();
        if (!p.hasInfiniteMaterials()) {
            if (p.getInventory().countItem(asphalt) < plan.size()) {
                Drogi.say(p, "§cPotrzeba " + plan.size() + " bloków asfaltu.");
                return InteractionResult.FAIL;
            }
            p.getInventory().clearOrCountMatchingItems(i -> i.is(asphalt), plan.size(), p.inventoryMenu.getCraftSlots());
        }
        plan.forEach((pos, s) -> {
            level.setBlock(pos, s, Block.UPDATE_ALL);
            BlockState up = level.getBlockState(pos.above());
            if (!up.isAir() && up.canBeReplaced()) level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        level.playSound(null, from, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1.0F, 0.7F);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.walec"));
    }
}
