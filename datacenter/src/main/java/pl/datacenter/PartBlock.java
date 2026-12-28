package pl.datacenter;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Czesc duzego generatora. Klik, kabel i lejek dzialaja na niej tak samo jak na sterowaniu. */
public class PartBlock extends BaseEntityBlock {
    enum Look implements StringRepresentable {
        CASING("obudowa"), WINDOW("okno"), VENT("kratka"), CHIMNEY("komin");

        private final String name;

        Look(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Look> LOOK = EnumProperty.create("czesc", Look.class);
    public static final BooleanProperty LIT = BooleanProperty.create("dziala");

    public PartBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(LOOK, Look.CASING).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(PartBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LOOK, LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new PartBlockEntity(p, s);
    }

    @Nullable
    private static GeneratorBlockEntity generator(BlockGetter level, BlockPos p) {
        return level.getBlockEntity(p) instanceof PartBlockEntity part ? part.generator() : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (!level.isClientSide && generator(level, pos) instanceof GeneratorBlockEntity g) g.clicked(p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player p) {
        if (!level.isClientSide && p.isCreative() && generator(level, pos) instanceof GeneratorBlockEntity g) level.removeBlock(g.getBlockPos(), false);
        return super.playerWillDestroy(level, pos, s, p);
    }

    /** Rozbicie jednej czesci rozbiera caly generator i oddaje go jako przedmiot. */
    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        GeneratorBlockEntity g = s.is(now.getBlock()) ? null : generator(level, pos);
        super.onRemove(s, level, pos, now, moved);
        if (g != null && !level.isClientSide) level.destroyBlock(g.getBlockPos(), true);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState s, HitResult hit, LevelReader level, BlockPos pos, Player p) {
        GeneratorBlockEntity g = generator(level, pos);
        return g == null ? ItemStack.EMPTY : new ItemStack(g.getBlockState().getBlock());
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
        if (s.getValue(LIT) && s.getValue(LOOK) == Look.CHIMNEY) {
            for (int i = 0; i < 2; i++) level.addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 2, pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.07, 0);
        }
    }
}
