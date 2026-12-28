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

/** Gotowa rampa szerokosci 5 i dlugosci 4, wyzsza o blok. Kolejne klikniecia na koncu buduja coraz wyzszy podjazd. */
public class RampItem extends Item {
    static final int LENGTH = 4;

    public RampItem(Properties p) {
        super(p);
    }

    /** from = blok, na ktorym zaczyna sie rampa. */
    static Map<BlockPos, BlockState> plan(Level level, BlockPos from, Direction dir) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        Direction side = dir.getClockWise();
        for (int i = 0; i < LENGTH; i++) for (int w = -2; w <= 2; w++) {
            BlockPos p = from.above().relative(dir, i).relative(side, w);
            out.put(p, Drogi.RAMP.get().defaultBlockState().setValue(RampBlock.FACING, dir).setValue(RampBlock.PART, i));
            for (BlockPos q = p.below(); q.getY() > p.getY() - 5 && level.getBlockState(q).canBeReplaced(); q = q.below()) out.put(q, Blocks.SMOOTH_STONE.defaultBlockState()); // podpora
        }
        return out;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Level level = c.getLevel();
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Direction dir = c.getHorizontalDirection();
        BlockPos at = level.getBlockState(c.getClickedPos()).canBeReplaced() ? c.getClickedPos().below() : c.getClickedPos();
        BlockState on = level.getBlockState(at);
        if (on.is(Drogi.RAMP.get()) && on.getValue(RampBlock.FACING) == dir) { // klik gotowej rampy przedluza ja
            BlockPos side = at.relative(dir, 4 - on.getValue(RampBlock.PART));
            Direction r = dir.getClockWise();
            int left = 0;
            while (left < 4 && level.getBlockState(at.relative(r, left + 1)).is(Drogi.RAMP.get())) left++;
            at = side.relative(r, left - 2);
        }
        Map<BlockPos, BlockState> plan = plan(level, at, dir);
        for (BlockPos q : plan.keySet()) if (!level.getBlockState(q).canBeReplaced()) {
            p.displayClientMessage(Component.literal("§cRampa się tu nie zmieści. Potrzeba 5 na 4 wolnych bloków."), true);
            return InteractionResult.FAIL;
        }
        plan.forEach((q, s) -> level.setBlock(q, s, Block.UPDATE_ALL));
        level.playSound(null, at, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1, 0.7F);
        c.getItemInHand().consume(1, p);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.rampa_droga"));
    }
}
