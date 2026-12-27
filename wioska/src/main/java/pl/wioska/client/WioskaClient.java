package pl.wioska.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import pl.wioska.HouseBuilder;
import pl.wioska.HousePlanItem;
import pl.wioska.MarkerBlock;
import pl.wioska.Wioska;

@Mod(value = Wioska.ID, dist = Dist.CLIENT)
public final class WioskaClient {
    private static final int RANGE = 20;
    private final List<BlockPos> markers = new ArrayList<>();
    private AABB mine;
    private Map<BlockPos, BlockState> preview = Map.of();
    private boolean previewOk;
    private int ticks;

    public WioskaClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(Wioska.WORKER.get(), WorkerRenderer::new);
            e.registerBlockEntityRenderer(Wioska.HIDDEN_CHEST_BE.get(), HiddenChestRenderer::new);
        });
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
        if (Boolean.getBoolean("wioska.fotki")) { // tylko przy budowaniu na GitHubie
            try {
                Class.forName("pl.wioska.client.Fotki").getConstructor().newInstance();
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }

    private static boolean showsMarkers(ItemStack s) {
        return s.is(Wioska.WAND.get()) || s.is(Wioska.ENTRANCE.asItem()) || s.is(Wioska.GARAGE.asItem());
    }

    private void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            markers.clear();
            preview = Map.of();
            mine = null;
            return;
        }
        ItemStack held = p.getMainHandItem();
        if (!showsMarkers(held)) markers.clear();
        else if (ticks++ % 10 == 0) {
            markers.clear();
            BlockPos c = p.blockPosition();
            for (BlockPos b : BlockPos.betweenClosed(c.offset(-RANGE, -10, -RANGE), c.offset(RANGE, 10, RANGE))) {
                if (mc.level.getBlockState(b).getBlock() instanceof MarkerBlock) markers.add(b.immutable());
            }
        }
        mine = held.is(Wioska.MINE_WAND.get()) ? pl.wioska.MineWandItem.frame(mc.level, held,
                mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h.getBlockPos() : null) : null;
        preview = Map.of();
        if (held.getItem() instanceof HousePlanItem plan && mc.hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos ground = HousePlanItem.ground(mc.level, hit.getBlockPos());
            preview = HouseBuilder.plan(plan.size, ground, p.getDirection());
            previewOk = HouseBuilder.canBuild(mc.level, ground, preview);
        }
    }

    private void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || markers.isEmpty() && preview.isEmpty() && mine == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        for (BlockPos b : markers) {
            BlockState s = mc.level.getBlockState(b);
            if (!(s.getBlock() instanceof MarkerBlock)) continue;
            boolean garage = s.is(Wioska.GARAGE.get());
            float r = garage ? 0.65F : 0.2F, g = garage ? 0.4F : 1.0F, bl = garage ? 1.0F : 0.4F;
            LevelRenderer.renderLineBox(pose, lines, new AABB(b).deflate(0.03), r, g, bl, 1.0F);
            if (garage) { // dziobek pokazuje strone wyjazdu
                Direction d = s.getValue(MarkerBlock.FACING);
                Vec3 tip = Vec3.atCenterOf(b).add(d.getStepX() * 0.8, 0, d.getStepZ() * 0.8);
                LevelRenderer.renderLineBox(pose, lines, AABB.ofSize(tip, 0.3, 0.3, 0.3), r, g, bl, 1.0F);
            }
        }
        if (mine != null) {
            LevelRenderer.renderLineBox(pose, lines, mine.inflate(0.03), 1.0F, 0.75F, 0.1F, 1.0F);
            AABB roof = new AABB(mine.minX, mine.maxY, mine.minZ, mine.maxX, mine.maxY + 1.5, mine.maxZ); // plotek widoczny nad ziemia
            LevelRenderer.renderLineBox(pose, lines, roof, 1.0F, 0.75F, 0.1F, 1.0F);
        }
        if (!preview.isEmpty()) {
            float r = previewOk ? 0.2F : 1.0F, g = previewOk ? 1.0F : 0.2F;
            AABB all = null;
            for (Map.Entry<BlockPos, BlockState> x : preview.entrySet()) {
                AABB box = new AABB(x.getKey());
                all = all == null ? box : all.minmax(box);
                if (!x.getValue().isAir()) LevelRenderer.renderLineBox(pose, lines, box.deflate(0.05), r, g, 0.2F, 0.25F);
            }
            LevelRenderer.renderLineBox(pose, lines, all.inflate(0.02), r, g, 0.2F, 1.0F);
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }
}
