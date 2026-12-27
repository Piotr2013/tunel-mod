package pl.drogi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import pl.drogi.DeviceBlockEntity;
import pl.drogi.SecurityBlock;

/** Czerwony promien uzbrojonego lasera. */
final class LaserRenderer implements BlockEntityRenderer<DeviceBlockEntity> {
    @Override
    public void render(DeviceBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.kind() != SecurityBlock.Kind.LASER || !be.getBlockState().getValue(SecurityBlock.ACTIVE) || be.getLevel() == null) return;
        Direction d = be.getBlockState().getValue(SecurityBlock.FACING);
        AABB b = DeviceBlockEntity.beam(be.getLevel(), be.getBlockPos(), d).move(-be.getBlockPos().getX(), -be.getBlockPos().getY(), -be.getBlockPos().getZ());
        VertexConsumer v = buf.getBuffer(RenderType.debugFilledBox());
        LevelRenderer.addChainedFilledBoxVertices(pose, v, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, 1, 0.1F, 0.08F, 0.95F);
        AABB glow = b.inflate(0.03);
        LevelRenderer.addChainedFilledBoxVertices(pose, v, glow.minX, glow.minY, glow.minZ, glow.maxX, glow.maxY, glow.maxZ, 1, 0.15F, 0.1F, 0.25F);
    }

    @Override
    public AABB getRenderBoundingBox(DeviceBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(be.kind() == SecurityBlock.Kind.LASER ? DeviceBlockEntity.BEAM : 0);
    }
}
