package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Cwiartka rampy: cztery z rzedu podnosza droge o blok. FACING pokazuje, w ktora strone sie wjezdza pod gore. */
public class RampBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("czesc", 0, 3);
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][4];

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) for (int part = 0; part < 4; part++) {
            VoxelShape s = Shapes.empty();
            for (int i = 0; i < 4; i++) { // co 4 piksele o piksel wyzej
                int a = i * 4, b = a + 4, h = part * 4 + i + 1;
                s = Shapes.or(s, switch (d) {
                    case SOUTH -> Block.box(0, 0, a, 16, h, b);
                    case NORTH -> Block.box(0, 0, 16 - b, 16, h, 16 - a);
                    case EAST -> Block.box(a, 0, 0, b, h, 16);
                    default -> Block.box(16 - b, 0, 0, 16 - a, h, 16);
                });
            }
            SHAPES[d.get2DDataValue()][part] = s;
        }
    }

    public RampBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, PART);
    }

    /** Kolejny kawalek polozony za poprzednim jest od razu wyzszy. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction d = c.getHorizontalDirection();
        BlockState back = c.getLevel().getBlockState(c.getClickedPos().relative(d.getOpposite()));
        int part = back.is(this) && back.getValue(FACING) == d ? (back.getValue(PART) + 1) % 4 : 0;
        for (Direction side : new Direction[] {d.getClockWise(), d.getCounterClockWise()}) {
            BlockState n = c.getLevel().getBlockState(c.getClickedPos().relative(side));
            if (n.is(this) && n.getValue(FACING) == d) part = n.getValue(PART);
        }
        return defaultBlockState().setValue(FACING, d).setValue(PART, part);
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPES[s.getValue(FACING).get2DDataValue()][s.getValue(PART)];
    }
}
