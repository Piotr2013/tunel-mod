package pl.wioska.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import pl.wioska.Worker;

/** Zwykly villager w stroju zawodu, z narzedziem w rekach. */
final class WorkerRenderer extends MobRenderer<Worker, VillagerModel<Worker>> {
    private static final ResourceLocation BASE = villager("villager");
    private static final ResourceLocation PLAINS = villager("type/plains");
    private static final ResourceLocation LUMBERJACK = villager("profession/fletcher");
    private static final ResourceLocation MINER = villager("profession/mason");
    private static final ResourceLocation FARMER = villager("profession/farmer");

    WorkerRenderer(EntityRendererProvider.Context c) {
        super(c, new VillagerModel<>(c.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new Clothes(this));
        addLayer(new CrossedArmsItemLayer<>(this, c.getItemInHandRenderer()));
    }

    private static ResourceLocation villager(String name) {
        return ResourceLocation.withDefaultNamespace("textures/entity/villager/" + name + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Worker w) {
        return BASE;
    }

    @Override
    protected void scale(Worker w, PoseStack pose, float partial) {
        pose.scale(0.9375F, 0.9375F, 0.9375F);
    }

    private static final class Clothes extends RenderLayer<Worker, VillagerModel<Worker>> {
        Clothes(RenderLayerParent<Worker, VillagerModel<Worker>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, Worker w, float limbSwing, float limbAmount,
                           float partial, float age, float yaw, float pitch) {
            if (w.isInvisible()) return;
            renderColoredCutoutModel(getParentModel(), PLAINS, pose, buf, light, w, -1);
            renderColoredCutoutModel(getParentModel(), switch (w.job()) {
                case LUMBERJACK -> LUMBERJACK;
                case FARMER -> FARMER;
                case MINER -> MINER;
            }, pose, buf, light, w, -1);
        }
    }
}
