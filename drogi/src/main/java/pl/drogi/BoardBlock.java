package pl.drogi;

import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Szyld na budynek z wlasna nazwa albo stala tablica miasta Kablowo. Napis rysuje BoardRenderer. */
public class BoardBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Otwiera okno edycji. Ustawia to strona klienta. */
    public static Consumer<BoardBlockEntity> editor = be -> { };
    public final boolean city;

    public BoardBlock(Properties p, boolean city) {
        super(p);
        this.city = city;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new BoardBlock(p, city));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction side = c.getClickedFace();
        return defaultBlockState().setValue(FACING, city || side.getAxis().isVertical() ? c.getHorizontalDirection().getOpposite() : side);
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        boolean x = s.getValue(FACING).getAxis() == Direction.Axis.X;
        if (city) return x ? Block.box(6, 0, 0, 10, 16, 16) : Block.box(0, 0, 6, 16, 16, 10);
        return switch (s.getValue(FACING)) {
            case SOUTH -> Block.box(0, 0, 0, 16, 16, 3);
            case EAST -> Block.box(0, 0, 0, 3, 16, 16);
            case WEST -> Block.box(13, 0, 0, 16, 16, 16);
            default -> Block.box(0, 0, 13, 16, 16, 16);
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new BoardBlockEntity(p, s);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
        if (!city && level.isClientSide && level.getBlockEntity(pos) instanceof BoardBlockEntity be) editor.accept(be);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BoardBlockEntity be)) return InteractionResult.PASS;
        if (!city) {
            if (level.isClientSide) editor.accept(be);
        } else if (!level.isClientSide) {
            be.end = !be.end;
            be.changed();
            Drogi.say(p, be.end ? "Tablica: koniec miasta Kablowo." : "Tablica: witamy w Kablowie!");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
