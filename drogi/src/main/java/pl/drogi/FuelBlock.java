package pl.drogi;

import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Dystrybutor paliwa. Jeden szmaragd to 500 jednostek, czyli ok. 500 blokow jazdy. */
public class FuelBlock extends Block {
    static final int PER_EMERALD = 500;
    private static final int RANGE = 48;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public FuelBlock(Properties p) {
        super(p);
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
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(2, 0, 2, 14, 24, 14);
    }

    static int price(int units) {
        return (units + PER_EMERALD - 1) / PER_EMERALD;
    }

    @Nullable
    static BlockPos nearest(Level level, BlockPos at) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-RANGE, -6, -RANGE), at.offset(RANGE, 6, RANGE))) {
            if ((best == null || p.distSqr(at) < best.distSqr(at)) && level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof FuelBlock) best = p.immutable();
        }
        return best;
    }

    /** Kierowca tankuje do pelna, a rachunek doliczy do wyplaty. */
    static void fillOnBill(Vehicle v) {
        v.fuelCost += price(v.kind.tank - v.fuel());
        v.setFuel(v.kind.tank);
        v.level().playSound(null, v, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    static void sell(Vehicle v, Player p) {
        int missing = v.kind.tank - v.fuel();
        if (missing < 25) {
            Drogi.say(p, "Bak jest pełny.");
            return;
        }
        int price = price(missing);
        int pays = p.hasInfiniteMaterials() ? price : Math.min(price, p.getInventory().countItem(Items.EMERALD));
        if (pays == 0) {
            Drogi.say(p, "§cPotrzebujesz szmaragdów. 1 szmaragd = " + PER_EMERALD + " jednostek paliwa.");
            return;
        }
        if (!p.hasInfiniteMaterials()) p.getInventory().clearOrCountMatchingItems(i -> i.is(Items.EMERALD), pays, p.inventoryMenu.getCraftSlots());
        v.setFuel(Math.min(v.kind.tank, v.fuel() + pays * PER_EMERALD));
        v.level().playSound(null, v, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 0.8F);
        Drogi.say(p, "§aZatankowano za " + pays + " szmaragdów. Bak: " + v.fuel() * 100 / v.kind.tank + "%.");
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Vehicle v = p.getVehicle() instanceof Vehicle own ? own : level.getEntitiesOfClass(Vehicle.class, new AABB(pos).inflate(6), x -> x.mobDriver() == null)
                .stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(pos.getCenter()))).orElse(null);
        if (v == null) Drogi.say(p, "Podjedź autem do dystrybutora. 1 szmaragd = " + PER_EMERALD + " jednostek paliwa.");
        else sell(v, p);
        return InteractionResult.CONSUME;
    }
}
