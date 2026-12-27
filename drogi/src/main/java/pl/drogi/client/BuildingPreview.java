package pl.drogi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import pl.drogi.Building;
import pl.drogi.BuildingItem;

/** Zielona albo czerwona ramka przyszlego budynku. */
final class BuildingPreview {
    private Map<BlockPos, BlockState> plan = Map.of();
    private boolean ok;

    BuildingPreview() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
    }

    private void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        plan = Map.of();
        if (mc.player == null || mc.level == null || !(mc.player.getMainHandItem().getItem() instanceof BuildingItem item)) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos ground = BuildingItem.ground(mc.level, hit.getBlockPos());
        plan = item.building.plan(ground, mc.player.getDirection());
        ok = Building.canBuild(mc.level, ground, plan);
    }

    private void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || plan.isEmpty()) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        float r = ok ? 0.2F : 1.0F, g = ok ? 1.0F : 0.2F;
        AABB all = null;
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        for (var x : plan.entrySet()) {
            AABB box = new AABB(x.getKey());
            all = all == null ? box : all.minmax(box);
            if (!x.getValue().isAir()) LevelRenderer.renderLineBox(pose, lines, box.deflate(0.05), r, g, 0.2F, 0.18F);
        }
        LevelRenderer.renderLineBox(pose, lines, all.inflate(0.02), r, g, 0.2F, 1.0F);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }
}
