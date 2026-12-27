package pl.drogi;

import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Elektronika ochrony. Wszystko laczy sie samo z najblizszym panelem. */
public class SecurityBlock extends BaseEntityBlock {
    public enum Kind {
        PANEL("Panel"), CAMERA("Kamera"), LASER("Laser"), SIREN("Syrena"), READER("Czytnik kart"), DETECTOR("Wykrywacz broni"), LOCKER("Szafka dowodów"), SPIKES("Kolczatka");

        public final String label;

        Kind(String label) {
            this.label = label;
        }
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Uzbrojone, alarm albo otwarte, zaleznie od urzadzenia. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("dziala");
    /** Okno panelu otwiera klient. */
    public static Consumer<PanelState> screen = s -> { };
    public final Kind kind;

    public SecurityBlock(Properties p, Kind kind) {
        super(p);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new SecurityBlock(p, kind));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction side = c.getClickedFace();
        boolean floor = kind == Kind.LOCKER || kind == Kind.SPIKES || kind == Kind.DETECTOR;
        return defaultBlockState().setValue(FACING, floor || side.getAxis().isVertical() ? c.getHorizontalDirection().getOpposite() : side);
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    private static VoxelShape wall(Direction d, double x0, double y0, double x1, double y1, double deep) {
        return switch (d) {
            case SOUTH -> Block.box(16 - x1, y0, 0, 16 - x0, y1, deep);
            case EAST -> Block.box(0, y0, x0, deep, y1, x1);
            case WEST -> Block.box(16 - deep, y0, 16 - x1, 16, y1, 16 - x0);
            default -> Block.box(x0, y0, 16 - deep, x1, y1, 16);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        Direction d = s.getValue(FACING);
        return switch (kind) {
            case PANEL -> wall(d, 1, 2, 15, 14, 2);
            case READER -> wall(d, 5, 3, 11, 13, 2);
            case CAMERA -> wall(d, 5, 6, 11, 12, 12);
            case LASER, SIREN -> wall(d, 5, 5, 11, 11, 4);
            case DETECTOR, SPIKES -> Block.box(0, 0, 0, 16, 1, 16);
            case LOCKER -> Shapes.block();
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return kind == Kind.LOCKER ? Shapes.block() : Shapes.empty();
    }

    // ---- czytnik i syrena daja sygnal redstone ----

    @Override
    protected boolean isSignalSource(BlockState s) {
        return kind == Kind.READER || kind == Kind.SIREN;
    }

    @Override
    protected int getSignal(BlockState s, BlockGetter l, BlockPos p, Direction side) {
        return isSignalSource(s) && s.getValue(ACTIVE) ? 15 : 0;
    }

    @Override
    protected int getDirectSignal(BlockState s, BlockGetter l, BlockPos p, Direction side) {
        return kind == Kind.READER && s.getValue(ACTIVE) && s.getValue(FACING) == side ? 15 : 0;
    }

    static void setActive(Level level, BlockPos p, boolean on) {
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof SecurityBlock b) || s.getValue(ACTIVE) == on) return;
        level.setBlock(p, s.setValue(ACTIVE, on), Block.UPDATE_ALL);
        if (b.kind == Kind.READER) level.updateNeighborsAt(p.relative(s.getValue(FACING).getOpposite()), b);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return kind == Kind.SPIKES ? null : new DeviceBlockEntity(p, s);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide ? null : (l, p, st, be) -> ((DeviceBlockEntity) be).serverTick();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
        if (by != null && level.getBlockEntity(pos) instanceof DeviceBlockEntity d) d.owner = by.getUUID();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (kind == Kind.SPIKES) {
            level.setBlock(pos, s.cycle(ACTIVE), Block.UPDATE_ALL);
            Drogi.say(p, s.getValue(ACTIVE) ? "Kolczatka złożona." : "§eKolczatka rozłożona! §fKażde auto poza radiowozem przebije na niej opony.");
        } else if (level.getBlockEntity(pos) instanceof DeviceBlockEntity d) d.use(p);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        Containers.dropContentsOnDestroy(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
        if (!s.is(now.getBlock()) && isSignalSource(s) && s.getValue(ACTIVE)) level.updateNeighborsAt(pos.relative(s.getValue(FACING).getOpposite()), this);
    }
}
