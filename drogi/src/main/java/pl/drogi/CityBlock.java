package pl.drogi;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Miejsca pracy w miescie: okienko bankowe, skarbiec i prasa w fabryce pieniedzy. */
public class CityBlock extends BaseEntityBlock {
    public enum Kind { COUNTER, VAULT, PRESS, STATION, SHOP, DEALER, GARAGE, HOSPITAL, FIREHOUSE, POST, SCHOOL, RESTAURANT, TOWN_HALL, COURT }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    final Kind kind;

    public CityBlock(Properties p, Kind kind) {
        super(p);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new CityBlock(p, kind));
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

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return switch (kind) {
            case COUNTER -> null;
            case VAULT -> new VaultBlockEntity(p, s);
            case STATION -> new StationBlockEntity(p, s);
            case SHOP, DEALER, GARAGE, RESTAURANT -> new ShopBlockEntity(p, s);
            case HOSPITAL, FIREHOUSE -> new EmergencyBlockEntity(p, s);
            case PRESS -> new PressBlockEntity(p, s);
            case POST -> new PostBlockEntity(p, s);
            case SCHOOL -> new SchoolBlockEntity(p, s);
            case TOWN_HALL -> new TownHallBlockEntity(p, s);
            case COURT -> new CourtBlockEntity(p, s);
        };
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide || kind == Kind.STATION || kind == Kind.POST || kind == Kind.COURT ? null : (l, p, st, be) -> {
            if (be instanceof PressBlockEntity press) press.serverTick();
            else if (be instanceof ShopBlockEntity shop) shop.serverTick();
            else if (be instanceof EmergencyBlockEntity e) e.serverTick();
            else if (be instanceof TownHallBlockEntity hall) hall.serverTick();
            else if (be instanceof SchoolBlockEntity school) school.serverTick();
            else if (be instanceof VaultBlockEntity vault) vault.serverTick();
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        switch (kind) {
            case COUNTER -> Bank.open(level, pos, p);
            case STATION -> Drogi.say(p, "§9Komisariat. §fAresztowanych: " + level.getEntitiesOfClass(Staff.class, new net.minecraft.world.phys.AABB(pos).inflate(16), x -> x.role() == Staff.Role.JAILED).size() + ".");
            case VAULT -> {
                VaultBlockEntity v = (VaultBlockEntity) level.getBlockEntity(pos);
                if (Robbery.armed(p)) v.startRobbery(p);
                else Drogi.say(p, "Skarbiec: §6" + v.cash + " zł§f. Wypłaty tylko w okienku." + (Staff.striking(level, pos) ? " §eOchroniarz strajkuje, włóż wypłatę do skrzyni obok." : Staff.works(level, pos) ? "" : " §eBrak ochrony, zatrudnij ją umową o pracę."));
            }
            case SHOP, DEALER, GARAGE, RESTAURANT -> ((ShopBlockEntity) level.getBlockEntity(pos)).open(p);
            case HOSPITAL, FIREHOUSE -> ((EmergencyBlockEntity) level.getBlockEntity(pos)).describe(p);
            case TOWN_HALL -> ((TownHallBlockEntity) level.getBlockEntity(pos)).open(p);
            case COURT -> ((CourtBlockEntity) level.getBlockEntity(pos)).open(p);
            case SCHOOL -> ((SchoolBlockEntity) level.getBlockEntity(pos)).open(p);
            case POST -> ((PostBlockEntity) level.getBlockEntity(pos)).open(p);
            case PRESS -> p.openMenu((PressBlockEntity) level.getBlockEntity(pos));
        }
        if (kind == Kind.PRESS) ((PressBlockEntity) level.getBlockEntity(pos)).describe(p);
        return InteractionResult.CONSUME;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable net.minecraft.world.entity.LivingEntity by, net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof VaultBlockEntity v) v.add(BankData.get(level).firstVault());
        if (by != null && level.getBlockEntity(pos) instanceof ShopBlockEntity shop) shop.owner = by.getUUID();
        if (by instanceof Player p && !level.isClientSide && level.getBlockEntity(pos) instanceof TownHallBlockEntity hall) hall.setMayor(p);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && level.getBlockEntity(pos) instanceof VaultBlockEntity v) {
            BankData.get(level).store(v.cash); // rozbicie skarbca nic nie daje, pieniadze czekaja na nowy
        }
        if (!s.is(now.getBlock()) && kind == Kind.COURT && level instanceof net.minecraft.server.level.ServerLevel l) Court.get(l).demolish(pos);
        if (!s.is(now.getBlock()) && level.getBlockEntity(pos) instanceof ShopBlockEntity shop) {
            Money.stacks(Math.max(0, (shop.till - ShopBlockEntity.START) / 100)).forEach(x -> popResource(level, pos, x));
        }
        Containers.dropContentsOnDestroy(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
    }
}
