package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Kawalek ramienia szlabanu. FACING = od slupka na zewnatrz. */
public class GateArmBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public GateArmBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return s.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    private static boolean alongX(BlockState s) {
        return s.getValue(FACING).getAxis() == Direction.Axis.X;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        if (s.getValue(OPEN)) return Shapes.empty();
        return alongX(s) ? Block.box(0, 11, 6, 16, 16, 10) : Block.box(6, 11, 0, 10, 16, 16);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        if (s.getValue(OPEN)) return Shapes.empty();
        return alongX(s) ? Block.box(0, 0, 6, 16, 24, 10) : Block.box(6, 0, 0, 10, 24, 16);
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction side, BlockState other, LevelAccessor l, BlockPos p, BlockPos op) {
        if (side != s.getValue(FACING).getOpposite()) return s;
        boolean held = (other.getBlock() instanceof GateArmBlock || other.getBlock() instanceof GatePostBlock)
                && other.getValue(FACING) == s.getValue(FACING);
        return held ? s : Blocks.AIR.defaultBlockState();
    }

    @Nullable
    static BlockPos post(LevelReader level, BlockPos arm) {
        BlockPos p = arm;
        for (int i = 0; i <= GatePostBlock.LENGTH; i++) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof GatePostBlock) return p;
            if (!(s.getBlock() instanceof GateArmBlock)) return null;
            p = p.relative(s.getValue(FACING).getOpposite());
        }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos post = post(level, pos);
        if (post == null) return InteractionResult.PASS;
        return level.getBlockState(post).useWithoutItem(level, player, hit.withPosition(post));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState s) {
        BlockPos post = post(level, pos);
        return post == null ? ItemStack.EMPTY : new ItemStack(level.getBlockState(post).getBlock());
    }
}
