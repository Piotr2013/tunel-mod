package pl.wioska.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import pl.wioska.HiddenChestBlockEntity;

/** Rysuje skrzynke jako blok, ktory udaje. */
final class HiddenChestRenderer implements BlockEntityRenderer<HiddenChestBlockEntity> {
    private final BlockRenderDispatcher blocks;

    HiddenChestRenderer(BlockEntityRendererProvider.Context c) {
        blocks = c.getBlockRenderDispatcher();
    }

    @Override
    public void render(HiddenChestBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        BlockState look = be.look();
        if (look == null || be.getLevel() == null) return;
        blocks.renderBatched(look, be.getBlockPos(), be.getLevel(), pose,
                buf.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(look)), true, RandomSource.create());
    }
}
