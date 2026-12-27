package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Przystanek przy drodze. Skrzynia ma stac tuz obok niego (tez pod nim). */
public class StopBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public static final BooleanProperty UNLOAD = BooleanProperty.create("rozladunek");

    public StopBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(UNLOAD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(UNLOAD);
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new StopBlockEntity(p, s);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(3, 0, 3, 13, 16, 13);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockState next = s.cycle(UNLOAD);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            player.displayClientMessage(Component.literal(next.getValue(UNLOAD) ? "Rozładunek: z auta do skrzyni" : "Załadunek: ze skrzyni do auta"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Przeklada, ile sie da, miedzy skrzyniami przy przystanku a bagaznikiem. */
    static void transfer(Level level, BlockPos stop, SimpleContainer trunk) {
        BlockState s = level.getBlockState(stop);
        if (!(s.getBlock() instanceof StopBlock)) return;
        StopBlockEntity be = level.getBlockEntity(stop) instanceof StopBlockEntity b ? b : null;
        java.util.List<BlockPos> chests = new java.util.ArrayList<>();
        if (be != null && be.goods != null) chests.add(be.goods);
        else for (Direction d : Direction.values()) if (be == null || !stop.relative(d).equals(be.pay)) chests.add(stop.relative(d));
        for (BlockPos at : chests) {
            Container chest = HopperBlockEntity.getContainerAt(level, at);
            if (chest == null) continue;
            Container from = s.getValue(UNLOAD) ? trunk : chest, to = s.getValue(UNLOAD) ? chest : trunk;
            for (int i = 0; i < from.getContainerSize(); i++) {
                ItemStack stack = from.getItem(i);
                if (stack.isEmpty()) continue;
                ItemStack left = HopperBlockEntity.addItem(null, to, stack.copy(), null);
                if (left.getCount() != stack.getCount()) from.setItem(i, left);
            }
            from.setChanged();
            to.setChanged();
        }
    }
}
