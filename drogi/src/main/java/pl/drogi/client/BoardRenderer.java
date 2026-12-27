package pl.drogi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import pl.drogi.BoardBlock;
import pl.drogi.BoardBlockEntity;
import pl.drogi.BoardStyle;
import pl.drogi.Drogi;

/** Szeroka tablica, ktora dopasowuje sie do dlugosci napisu. */
final class BoardRenderer implements BlockEntityRenderer<BoardBlockEntity> {
    private static final ResourceLocation PAINT = ResourceLocation.fromNamespaceAndPath(Drogi.ID, "textures/entity/lakier.png");
    private static final float MAX_WIDTH = 7;
    private final Font font;

    BoardRenderer(BlockEntityRendererProvider.Context c) {
        font = c.getFont();
    }

    static ResourceLocation icon(BoardStyle s) {
        return ResourceLocation.fromNamespaceAndPath(Drogi.ID, "textures/block/" + s.icon + ".png");
    }

    @Override
    public void render(BoardBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-be.getBlockState().getValue(BoardBlock.FACING).toYRot()));
        if (((BoardBlock) be.getBlockState().getBlock()).city) city(be, pose, buf, light);
        else board(be, pose, buf, light);
        pose.popPose();
    }

    private void board(BoardBlockEntity be, PoseStack pose, MultiBufferSource buf, int light) {
        BoardStyle s = BoardStyle.of(be.style);
        int glow = be.lit ? LightTexture.FULL_BRIGHT : light;
        boolean icon = s.icon != null;
        float scale = 0.07F, left = icon ? 0.95F : 0.2F, w = left + 0.25F + font.width(be.text) * scale;
        if (w > MAX_WIDTH) {
            scale *= (MAX_WIDTH - left - 0.25F) / (w - left - 0.25F);
            w = MAX_WIDTH;
        }
        w = Math.max(w, 1.5F);
        float h = w / 2, back = -0.5F, front = -0.38F;
        box(pose, buf, -h, 0.02F, back, h, 0.98F, front - 0.03F, s.text, light);
        box(pose, buf, -h + 0.05F, 0.07F, back, h - 0.05F, 0.93F, front, s.board, glow);
        if (icon) quad(pose, buf, icon(s), -h + 0.14F, 0.14F, -h + 0.86F, 0.86F, front + 0.004F, glow);
        text(pose, buf, be.text, -h + left + (w - left - 0.25F - font.width(be.text) * scale) / 2 + (icon ? 0 : 0.025F), 0.5F, front + 0.008F, scale, s.text, glow);
    }

    private void city(BoardBlockEntity be, PoseStack pose, MultiBufferSource buf, int light) {
        for (int x = -1; x <= 1; x += 2) box(pose, buf, x * 0.95F - 0.05F, 0, -0.05F, x * 0.95F + 0.05F, 2.75F, 0.05F, 0x8A9096, light);
        box(pose, buf, -1.5F, 1.55F, 0.05F, 1.5F, 2.7F, 0.09F, 0xF4F6F4, light);
        box(pose, buf, -1.44F, 1.61F, 0.05F, 1.44F, 2.64F, 0.1F, 0x12754A, light);
        String name = "Kablowo";
        float scale = 0.058F;
        text(pose, buf, name, -font.width(name) * scale / 2, 2.125F, 0.108F, scale, 0xFFFFFF, light);
        if (!be.end) return;
        pose.pushPose(); // czerwona kreska: koniec miasta
        pose.translate(0, 2.125F, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(19));
        box(pose, buf, -1.46F, -0.055F, 0.1F, 1.46F, 0.055F, 0.115F, 0xD01C1C, light);
        pose.popPose();
    }

    private void text(PoseStack pose, MultiBufferSource buf, String t, float x, float midY, float z, float scale, int rgb, int light) {
        pose.pushPose();
        pose.translate(x, midY + 3.6F * scale, z);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(t, 0, 0, 0xFF000000 | rgb, false, pose.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    private static void quad(PoseStack pose, MultiBufferSource buf, ResourceLocation tex, float x0, float y0, float x1, float y1, float z, int light) {
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(tex));
        vertex(v, pose, x0, y0, z, 0, 1, 0xFFFFFF, light, 0, 0, 1);
        vertex(v, pose, x1, y0, z, 1, 1, 0xFFFFFF, light, 0, 0, 1);
        vertex(v, pose, x1, y1, z, 1, 0, 0xFFFFFF, light, 0, 0, 1);
        vertex(v, pose, x0, y1, z, 0, 0, 0xFFFFFF, light, 0, 0, 1);
    }

    private static void box(PoseStack pose, MultiBufferSource buf, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(PAINT));
        face(v, pose, rgb, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(v, pose, rgb, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(v, pose, rgb, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(v, pose, rgb, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(v, pose, rgb, light, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(v, pose, rgb, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private static void face(VertexConsumer v, PoseStack pose, int rgb, int light, float nx, float ny, float nz, float... p) {
        for (int i = 0; i < 4; i++) vertex(v, pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], i == 1 || i == 2 ? 0.1F : 0, i > 1 ? 0.1F : 0, rgb, light, nx, ny, nz);
    }

    private static void vertex(VertexConsumer v, PoseStack pose, float x, float y, float z, float u, float w, int rgb, int light, float nx, float ny, float nz) {
        v.addVertex(pose.last(), x, y, z).setColor(0xFF000000 | rgb).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(BoardBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(4, 3, 4);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
