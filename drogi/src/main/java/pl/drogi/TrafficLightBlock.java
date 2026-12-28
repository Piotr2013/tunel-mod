package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sygnalizator. Wszystkie swiatla ida wedlug czasu swiata, wiec skrzyzowanie zgrywa sie samo:
 * gdy polnoc-poludnie ma zielone, wschod-zachod ma czerwone. Redstone przelacza na migajace zolte.
 */
public class TrafficLightBlock extends Block {
    static final int RED = 0, READY = 1, GREEN = 2, YELLOW = 3, OFF = 4;
    static final int CYCLE = 400;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PHASE = IntegerProperty.create("faza", 0, 4);

    public TrafficLightBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PHASE, RED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, PHASE);
    }

    static int phase(long time, Direction.Axis axis) {
        int t = (int) Math.floorMod(axis == Direction.Axis.X ? time + CYCLE / 2 : time, (long) CYCLE);
        return t < 150 ? GREEN : t < 180 ? YELLOW : t < 385 ? RED : READY;
    }

    /** Co teraz obowiazuje kierowce. Migajace zolte (OFF) znaczy: jedz ostroznie. */
    static int now(Level level, BlockPos p, BlockState s) {
        if (s.getBlock() instanceof AlarmLightBlock) return s.getValue(PHASE);
        return level.hasNeighborSignal(p) ? OFF : phase(level.getGameTime(), s.getValue(FACING).getAxis());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    protected void onPlace(BlockState s, Level level, BlockPos p, BlockState old, boolean moved) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(p, this, 1);
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
        int want = now(level, p, s);
        if (want == OFF) want = level.getGameTime() % 20 < 10 ? YELLOW : OFF;
        if (want != s.getValue(PHASE)) level.setBlock(p, s.setValue(PHASE, want), Block.UPDATE_CLIENTS);
        level.scheduleTick(p, this, 5);
    }

    /** Gdyby zgubil sie zaplanowany krok, np. po kopiowaniu swiata. */
    @Override
    protected void randomTick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
        if (!level.getBlockTicks().hasScheduledTick(p, this)) level.scheduleTick(p, this, 1);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(5, 0, 5, 11, 16, 11);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(7, 0, 7, 9, 16, 9);
    }

    @Override
    public void appendHoverText(ItemStack s, Item.TooltipContext c, java.util.List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.sygnalizator"));
    }
}
