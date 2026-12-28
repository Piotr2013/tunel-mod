package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Skrzynka pocztowa. Kazdy moze wrzucic do niej list, a wlasciciel odbiera swoje. Choragiewka stoi, gdy cos czeka. */
public class MailboxBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FULL = BooleanProperty.create("listy");

    public MailboxBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FULL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, FULL);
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
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(3, 0, 3, 13, 20, 13);
    }

    @Nullable
    private static java.util.UUID owner(Level level, BlockPos p) {
        if (level.dimension() != Level.OVERWORLD) return null;
        for (var e : MailData.get(level).boxes.entrySet()) if (e.getValue().equals(p)) return e.getKey();
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
        if (!(level instanceof ServerLevel server) || !(by instanceof Player p)) return;
        level.scheduleTick(pos, this, 20);
        if (level.dimension() != Level.OVERWORLD) return;
        MailData d = MailData.get(server);
        if (d.boxes.containsKey(p.getUUID())) {
            Drogi.say(p, "Skrzynka publiczna gotowa. Każdy może tu wrzucić list, a Twoje dalej przychodzą do pierwszej skrzynki.");
            return;
        }
        d.boxes.put(p.getUUID(), pos.immutable());
        d.setDirty();
        Drogi.say(p, "§aTo Twoja skrzynka! §fListy do Ciebie będą przychodzić tutaj.");
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && !level.isClientSide && owner(level, pos) instanceof java.util.UUID id) {
            MailData.get(level).boxes.remove(id);
            MailData.get(level).setDirty();
        }
        super.onRemove(s, level, pos, now, moved);
    }

    /** Podnosi i opuszcza choragiewke. */
    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
        java.util.UUID id = owner(level, pos);
        boolean full = id != null && MailData.get(level).waiting(id) > 0;
        if (full != s.getValue(FULL)) level.setBlock(pos, s.setValue(FULL, full), Block.UPDATE_CLIENTS);
        level.scheduleTick(pos, this, 20);
    }

    @Override
    protected void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack held = p.getMainHandItem();
        if (held.getItem() instanceof LetterItem && !LetterItem.data(held).getBoolean("odebrany")) {
            LetterItem.send(p, held);
            return InteractionResult.CONSUME;
        }
        java.util.UUID id = owner(level, pos);
        if (!p.getUUID().equals(id)) Drogi.say(p, "Skrzynka pocztowa. Kliknij ją gotowym listem, żeby go wysłać. Znaczek: " + MailData.STAMP + " zł.");
        else {
            int n = MailData.get(level).collect(p);
            Drogi.say(p, n > 0 ? "§aWyjęto listów: " + n + "." : "Skrzynka jest pusta.");
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, Item.TooltipContext c, java.util.List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.skrzynka_pocztowa"));
    }
}
