package pl.datacenter;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public class MachineBlock extends BaseEntityBlock {
    public enum Kind { GENERATOR, RACK, TERMINAL, PUMP }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Status> STATUS = EnumProperty.create("stan", Status.class);
    final Kind kind;
    /** Wielkosc generatora, dla innych maszyn zawsze SMALL. */
    final Tier tier;

    public MachineBlock(Properties p, Kind kind) {
        this(p, kind, Tier.SMALL);
    }

    public MachineBlock(Properties p, Kind kind, Tier tier) {
        super(p);
        this.kind = kind;
        this.tier = tier;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(STATUS, Status.OFF));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new MachineBlock(p, kind, tier));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, STATUS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction front = c.getHorizontalDirection().getOpposite();
        for (BlockPos p : tier.cells(c.getClickedPos(), front)) {
            if (!p.equals(c.getClickedPos()) && (!c.getLevel().getBlockState(p).canBeReplaced() || c.getLevel().isOutsideBuildHeight(p))) {
                if (c.getPlayer() != null && !c.getLevel().isClientSide) DataCenter.say(c.getPlayer(), "§eZa mało miejsca. Ten generator zajmuje " + tier.size + "x" + tier.size + "x" + tier.size + " bloków, za tym miejscem i nad nim.");
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, front);
    }

    /** Stawia pozostale czesci duzego generatora. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable net.minecraft.world.entity.LivingEntity by, ItemStack stack) {
        if (!level.isClientSide) assemble(level, pos, s);
    }

    static void assemble(Level level, BlockPos pos, BlockState s) {
        Tier t = ((MachineBlock) s.getBlock()).tier;
        java.util.List<BlockPos> cells = t.cells(pos, s.getValue(FACING));
        if (cells.size() == 1) return;
        for (int i = 0; i < cells.size(); i++) {
            BlockPos p = cells.get(i);
            if (p.equals(pos)) continue;
            level.setBlock(p, DataCenter.PART.get().defaultBlockState().setValue(PartBlock.LOOK, t.look(i)), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(p) instanceof PartBlockEntity part) {
                part.main = pos;
                part.setChanged();
            }
        }
        for (BlockPos p : cells) level.getBlockState(p).updateNeighbourShapes(level, p, 3); // kable obok sie podlacza
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext c, java.util.List<net.minecraft.network.chat.Component> t, net.minecraft.world.item.TooltipFlag f) {
        if (kind == Kind.GENERATOR) t.add(net.minecraft.network.chat.Component.literal("§7Moc " + tier.power + " na tick, rozmiar " + tier.size + "x" + tier.size + "x" + tier.size));
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState s, Mirror m) {
        return s.rotate(m.getRotation(s.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return switch (kind) {
            case GENERATOR -> new GeneratorBlockEntity(p, s);
            case RACK -> new RackBlockEntity(p, s);
            case TERMINAL -> new TerminalBlockEntity(p, s);
            case PUMP -> new PumpBlockEntity(p, s);
        };
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide ? null : (l, p, st, be) -> {
            if (be instanceof Machine m) m.serverTick();
        };
    }

    static void setStatus(BlockEntity be, Status status) {
        BlockState s = be.getBlockState();
        if (be.getLevel() != null && s.getValue(STATUS) != status) be.getLevel().setBlock(be.getBlockPos(), s.setValue(STATUS, status), Block.UPDATE_ALL);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (held.is(DataCenter.WRENCH.get()) && level.getBlockEntity(pos) instanceof RackBlockEntity rack) {
            if (!level.isClientSide) {
                rack.service();
                DataCenter.say(p, "§aSerwer naprawiony i sprawdzony.");
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Machine m) m.clicked(p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        Containers.dropContentsOnDestroy(s, now, level, pos);
        java.util.List<BlockPos> parts = new java.util.ArrayList<>();
        if (tier.size > 1 && !s.is(now.getBlock()) && !level.isClientSide) for (BlockPos p : tier.cells(pos, s.getValue(FACING))) {
            if (level.getBlockEntity(p) instanceof PartBlockEntity part && pos.equals(part.main)) parts.add(p);
        }
        super.onRemove(s, level, pos, now, moved);
        for (BlockPos p : parts) level.removeBlock(p, false);
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
        double x = pos.getX() + r.nextDouble(), y = pos.getY() + 1.02, z = pos.getZ() + r.nextDouble();
        if (kind == Kind.GENERATOR && s.getValue(STATUS) == Status.ON) level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 0, 0.06, 0);
        if (kind == Kind.RACK && s.getValue(STATUS) == Status.BROKEN) level.addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, 0, 0.03, 0);
    }
}
