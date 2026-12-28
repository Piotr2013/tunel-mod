package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Znak przy drodze. Przodem stoi do kierowcy, ktorego dotyczy. */
public class RoadSignBlock extends Block implements EntityBlock {
    enum Kind { STOP, YIELD, NO_ENTRY, CROSSING, ONE_WAY, FIRE_EXIT, CHILDREN, ROUNDABOUT, WORKS, DEAD_END, PARKING }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    final Kind kind;

    public RoadSignBlock(Properties p, Kind kind) {
        super(p);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    /** Zakaz wjazdu i droga jednokierunkowa musza byc widoczne z daleka dla szukania trasy, dlatego maja swoj wpis w chunku. */
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return kind == Kind.NO_ENTRY || kind == Kind.ONE_WAY ? new NoEntryBlockEntity(p, s) : null;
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
        t.add(Component.translatable("tooltip." + getDescriptionId().substring("block.".length())));
    }
}
