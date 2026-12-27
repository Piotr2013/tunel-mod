package pl.datacenter;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Kabel (prad) albo rura (woda). Laczy sie samo z tym, co stoi obok. */
public class ConduitBlock extends Block {
    static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;
    final boolean water;
    private final VoxelShape[] shapes = new VoxelShape[64];

    public ConduitBlock(Properties p, boolean water) {
        super(p);
        this.water = water;
        BlockState s = defaultBlockState();
        for (BooleanProperty b : SIDES.values()) s = s.setValue(b, false);
        registerDefaultState(s);
        double a = water ? 5 : 6, b = 16 - a;
        for (int i = 0; i < 64; i++) {
            VoxelShape v = Block.box(a, a, a, b, b, b);
            for (Direction d : Direction.values()) {
                if ((i >> d.ordinal() & 1) == 0) continue;
                v = Shapes.or(v, Block.box(d == Direction.WEST ? 0 : a, d == Direction.DOWN ? 0 : a, d == Direction.NORTH ? 0 : a,
                        d == Direction.EAST ? 16 : b, d == Direction.UP ? 16 : b, d == Direction.SOUTH ? 16 : b));
            }
            shapes[i] = v;
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        SIDES.values().forEach(b::add);
    }

    private boolean connects(LevelAccessor level, BlockPos pos, Direction d) {
        BlockPos n = pos.relative(d);
        BlockState s = level.getBlockState(n);
        if (s.getBlock() instanceof ConduitBlock c) return c.water == water;
        if (s.getBlock() instanceof MachineBlock m) {
            return m.kind == MachineBlock.Kind.RACK || m.kind == (water ? MachineBlock.Kind.PUMP : MachineBlock.Kind.GENERATOR);
        }
        if (!s.hasBlockEntity() || !(level instanceof Level l)) return false;
        return water ? l.getCapability(Capabilities.FluidHandler.BLOCK, n, d.getOpposite()) != null
                : l.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite()) != null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) s = s.setValue(SIDES.get(d), connects(c.getLevel(), c.getClickedPos(), d));
        return s;
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor l, BlockPos p, BlockPos op) {
        return s.setValue(SIDES.get(d), connects(l, p, d));
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        int i = 0;
        for (Direction d : Direction.values()) if (s.getValue(SIDES.get(d))) i |= 1 << d.ordinal();
        return shapes[i];
    }
}
