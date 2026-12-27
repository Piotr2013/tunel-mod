package pl.drogi;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Brama z dowolnej liczby blokow: polaczone otwieraja sie razem. */
public class GarageDoorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty TOP = BooleanProperty.create("gora");
    private static final int MAX = 100;

    public GarageDoorBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(TOP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN, TOP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
        for (Direction d : Direction.values()) { // dopasuj sie do sasiadow
            BlockState n = c.getLevel().getBlockState(c.getClickedPos().relative(d));
            if (n.is(this)) s = s.setValue(FACING, n.getValue(FACING)).setValue(OPEN, n.getValue(OPEN));
        }
        return s.setValue(TOP, !c.getLevel().getBlockState(c.getClickedPos().above()).is(this));
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction side, BlockState other, LevelAccessor l, BlockPos p, BlockPos op) {
        return side == Direction.UP ? s.setValue(TOP, !other.is(this)) : s;
    }

    @Override
    protected BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return s.getValue(OPEN) && !s.getValue(TOP) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        boolean x = s.getValue(FACING).getAxis() == Direction.Axis.Z;
        if (s.getValue(OPEN)) return s.getValue(TOP) ? (x ? Block.box(0, 11, 5, 16, 16, 11) : Block.box(5, 11, 0, 11, 16, 16)) : Shapes.empty();
        return x ? Block.box(0, 0, 6, 16, 16, 10) : Block.box(6, 0, 0, 10, 16, 16);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(OPEN) ? Shapes.empty() : getShape(s, l, p, c);
    }

    private static Set<BlockPos> connected(Level level, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        q.add(start.immutable());
        seen.add(start.immutable());
        while (!q.isEmpty() && seen.size() < MAX) {
            BlockPos p = q.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (!seen.contains(n) && level.getBlockState(n).getBlock() instanceof GarageDoorBlock) {
                    seen.add(n);
                    q.add(n);
                }
            }
        }
        return seen;
    }

    static void setOpen(Level level, BlockPos pos, boolean open) {
        for (BlockPos p : connected(level, pos)) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof GarageDoorBlock) level.setBlock(p, s.setValue(OPEN, open), Block.UPDATE_CLIENTS);
        }
        level.levelEvent(null, open ? 1037 : 1036, pos, 0);
    }

    static void openFor(Level level, BlockPos pos, int ticks) {
        setOpen(level, pos, true);
        level.scheduleTick(pos, level.getBlockState(pos).getBlock(), ticks);
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
        if (!s.getValue(OPEN) || level.hasNeighborSignal(pos)) return;
        for (BlockPos p : connected(level, pos)) {
            if (!level.getEntitiesOfClass(Vehicle.class, new AABB(p).inflate(2)).isEmpty()) {
                level.scheduleTick(pos, this, 10);
                return;
            }
        }
        setOpen(level, pos, false);
    }

    @Override
    protected void neighborChanged(BlockState s, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moved) {
        if (level.isClientSide || from == this) return;
        if (level.hasNeighborSignal(pos)) {
            if (!s.getValue(OPEN)) setOpen(level, pos, true);
        } else if (s.getValue(OPEN) && from.defaultBlockState().isSignalSource()) level.scheduleTick(pos, this, 5);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) setOpen(level, pos, !s.getValue(OPEN));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
