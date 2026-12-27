package pl.drogi;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Slupek szlabanu albo platnej bramki. Ramie wyrasta samo, do 5 blokow. */
public class GatePostBlock extends BaseEntityBlock {
    static final int LENGTH = 5;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    final boolean toll;

    public GatePostBlock(Properties p, boolean toll) {
        super(p);
        this.toll = toll;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new GatePostBlock(p, toll));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return toll ? new TollBlockEntity(p, s) : null;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(4, 0, 4, 12, 16, 12);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getClockWise());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity who, ItemStack stack) {
        if (level.isClientSide) return;
        growArm(level, pos, s);
        if (who instanceof Player p && level.getBlockEntity(pos) instanceof TollBlockEntity be) {
            be.setOwner(p.getUUID());
            Drogi.say(p, "To Twoja bramka. Kliknij, żeby zmienić cenę. Kucnij i kliknij pustą ręką, żeby zabrać pieniądze.");
        }
    }

    static void growArm(Level level, BlockPos pos, BlockState s) {
        Direction d = s.getValue(FACING);
        for (int i = 1; i <= LENGTH; i++) {
            BlockPos p = pos.relative(d, i);
            if (!level.getBlockState(p).canBeReplaced()) return;
            level.setBlock(p, Drogi.ARM.get().defaultBlockState().setValue(GateArmBlock.FACING, d), Block.UPDATE_ALL);
        }
    }

    static void setOpen(Level level, BlockPos post, boolean open) {
        BlockState s = level.getBlockState(post);
        if (!(s.getBlock() instanceof GatePostBlock) || s.getValue(OPEN) == open) return;
        level.setBlock(post, s.setValue(OPEN, open), Block.UPDATE_ALL);
        for (int i = 1; i <= LENGTH; i++) {
            BlockPos p = post.relative(s.getValue(FACING), i);
            BlockState arm = level.getBlockState(p);
            if (!(arm.getBlock() instanceof GateArmBlock)) break;
            level.setBlock(p, arm.setValue(GateArmBlock.OPEN, open), Block.UPDATE_ALL);
        }
        level.levelEvent(null, open ? 1037 : 1036, post, 0);
    }

    /** Otwiera na chwile; zamknie sie samo, gdy auta odjada. */
    static void openFor(Level level, BlockPos post, int ticks) {
        setOpen(level, post, true);
        level.scheduleTick(post, level.getBlockState(post).getBlock(), ticks);
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
        if (!s.getValue(OPEN) || level.hasNeighborSignal(pos)) return;
        AABB zone = new AABB(pos).minmax(new AABB(pos.relative(s.getValue(FACING), LENGTH))).inflate(1.5);
        if (level.getEntitiesOfClass(Vehicle.class, zone).isEmpty() && level.getEntitiesOfClass(Player.class, zone.deflate(1)).isEmpty()) {
            setOpen(level, pos, false);
        } else {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    protected void neighborChanged(BlockState s, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moved) {
        if (level.isClientSide || toll) return;
        if (level.hasNeighborSignal(pos)) setOpen(level, pos, true);
        else if (s.getValue(OPEN)) level.scheduleTick(pos, this, 20);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof TollBlockEntity be)) {
            openFor(level, pos, 80);
            return InteractionResult.CONSUME;
        }
        if (be.isOwner(player)) {
            if (player.getVehicle() instanceof Vehicle) openFor(level, pos, 80);
            else if (player.isSecondaryUseActive()) be.collect(player);
            else be.nextPrice(player);
        } else {
            pay(level, pos, be, player);
        }
        return InteractionResult.CONSUME;
    }

    static boolean pay(Level level, BlockPos pos, TollBlockEntity be, Player player) {
        int price = be.price();
        if (level.getBlockState(pos).getValue(OPEN)) return false;
        if (!player.hasInfiniteMaterials()) {
            if (player.getInventory().countItem(Items.EMERALD) < price) {
                Drogi.say(player, "§cPrzejazd kosztuje " + price + " szmaragdów, a tyle nie masz.");
                return false;
            }
            player.getInventory().clearOrCountMatchingItems(i -> i.is(Items.EMERALD), price, player.inventoryMenu.getCraftSlots());
            be.add(price);
        }
        Drogi.say(player, "§aZapłacono " + price + " szmaragdów. Szerokiej drogi!");
        openFor(level, pos, 100);
        return true;
    }
}
