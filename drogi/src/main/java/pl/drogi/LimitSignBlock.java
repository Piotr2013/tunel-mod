package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LimitSignBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty LIMIT = IntegerProperty.create("limit", 0, 3);
    static final int[] KMH = {30, 50, 70, 90};
    static final int DEFAULT = 50;
    private static final int RANGE = 40;

    public LimitSignBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIMIT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, LIMIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(2, 0, 2, 14, 16, 14);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(7, 0, 7, 9, 16, 9);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockState next = s.cycle(LIMIT);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            player.displayClientMessage(Component.literal("Ograniczenie: " + KMH[next.getValue(LIMIT)] + " km/h"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Ograniczenie z najblizszego znaku, a bez znaku 50. */
    static int limitAt(Level level, BlockPos at) {
        double best = Double.MAX_VALUE;
        int limit = DEFAULT;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-RANGE, -6, -RANGE), at.offset(RANGE, 6, RANGE))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof LimitSignBlock && p.distSqr(at) < best && level.isLoaded(p)) {
                best = p.distSqr(at);
                limit = KMH[s.getValue(LIMIT)];
            }
        }
        return limit;
    }
}
