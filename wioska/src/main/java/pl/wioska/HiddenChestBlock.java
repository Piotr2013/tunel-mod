package pl.wioska;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Skrzynka udajaca dowolny pelny blok. Dziala z hopperami i maszynami. */
public class HiddenChestBlock extends BaseEntityBlock {
    public static final BooleanProperty DISGUISED = BooleanProperty.create("ukryta");
    private static final MapCodec<HiddenChestBlock> CODEC = simpleCodec(HiddenChestBlock::new);

    public HiddenChestBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(DISGUISED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(DISGUISED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return s.getValue(DISGUISED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new HiddenChestBlockEntity(p, s);
    }

    static boolean canPretend(BlockState look, Level level, BlockPos pos) {
        return !look.hasBlockEntity() && look.canOcclude() && look.getRenderShape() == RenderShape.MODEL
                && look.isCollisionShapeFullBlock(level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BlockItem item && level.getBlockEntity(pos) instanceof HiddenChestBlockEntity be) {
            BlockState look = item.getBlock().defaultBlockState();
            if (canPretend(look, level, pos) && look != be.look()) {
                if (!level.isClientSide) {
                    be.setLook(look);
                    player.displayClientMessage(Component.literal("Skrzynka wygląda teraz jak: ").append(item.getDescription()), true);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HiddenChestBlockEntity be) player.openMenu(be);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        Containers.dropContentsOnDestroy(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState s) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState s, Level level, BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
