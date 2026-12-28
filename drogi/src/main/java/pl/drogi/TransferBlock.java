package pl.drogi;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Punkt przeladunku miedzy helikopterem a autem. Klik zmienia kierunek, Shift + klik otwiera magazyn. */
public class TransferBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** true = z auta do helikoptera. */
    public static final BooleanProperty TO_AIR = BooleanProperty.create("do_helikoptera");

    public TransferBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(TO_AIR, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, TO_AIR);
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
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new TransferBlockEntity(p, s);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof TransferBlockEntity be)) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive()) {
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.sixRows(id, inv, be.goods), Component.translatable(getDescriptionId())));
            return InteractionResult.CONSUME;
        }
        BlockState next = s.cycle(TO_AIR);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        Drogi.say(p, next.getValue(TO_AIR) ? "§6Przeładunek: z AUTA do HELIKOPTERA. §fAuto tu przywozi, helikopter zabiera." : "§6Przeładunek: z HELIKOPTERA do AUTA. §fHelikopter tu przywozi, auto zabiera.");
        Drogi.say(p, "Czeka tu: §6" + be.cash + " zł§f. Shift + klik pustą ręką otwiera magazyn na towar.");
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && level.getBlockEntity(pos) instanceof TransferBlockEntity be) {
            Containers.dropContents(level, pos, be.goods);
            Money.stacks(be.cash).forEach(x -> popResource(level, pos, x));
            be.cash = 0;
        }
        super.onRemove(s, level, pos, now, moved);
    }

    @Override
    public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.przeladunek"));
    }

    /** Czy w tym miejscu dany pojazd oddaje ladunek (a nie zabiera). */
    static boolean drops(BlockState s, @Nullable Kind k) {
        return k != null && s.getValue(TO_AIR) != k.air();
    }
}
