package pl.datacenter.client;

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
import pl.datacenter.Technician;

/** Zwykly villager w stroju zawodu, z narzedziem w rekach. */
final class TechnicianRenderer extends MobRenderer<Technician, VillagerModel<Technician>> {
    private static final ResourceLocation BASE = villager("villager");
    private static final ResourceLocation LOADER = skin("magazynier");
    private static final ResourceLocation JOB = skin("technik");

    TechnicianRenderer(EntityRendererProvider.Context c) {
        super(c, new VillagerModel<>(c.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new Clothes(this));
        addLayer(new CrossedArmsItemLayer<>(this, c.getItemInHandRenderer()));
    }

    /** Wlasne stroje, bez grafik z gry. */
    private static ResourceLocation skin(String name) {
        return ResourceLocation.fromNamespaceAndPath("datacenter", "textures/entity/" + name + ".png");
    }

    private static ResourceLocation villager(String name) {
        return ResourceLocation.withDefaultNamespace("textures/entity/villager/" + name + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Technician w) {
        return BASE;
    }

    @Override
    protected void scale(Technician w, PoseStack pose, float partial) {
        pose.scale(0.9375F, 0.9375F, 0.9375F);
    }

    private static final class Clothes extends RenderLayer<Technician, VillagerModel<Technician>> {
        Clothes(RenderLayerParent<Technician, VillagerModel<Technician>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, Technician w, float limbSwing, float limbAmount,
                           float partial, float age, float yaw, float pitch) {
            if (w.isInvisible()) return;
            renderColoredCutoutModel(getParentModel(), w.loader() ? LOADER : JOB, pose, buf, light, w, -1);
        }
    }
}
