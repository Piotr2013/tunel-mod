package pl.drogi.client;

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
import pl.drogi.Staff;

/** Zwykly villager w stroju zawodu, z narzedziem w rekach. */
final class StaffRenderer extends MobRenderer<Staff, VillagerModel<Staff>> {
    private static final ResourceLocation BASE = villager("villager");
    private static final ResourceLocation PLAINS = villager("type/plains");
    private static final ResourceLocation CLERK = villager("profession/librarian");
    private static final ResourceLocation SELLER = villager("profession/butcher");
    private static final ResourceLocation DEALER = villager("profession/leatherworker");
    private static final ResourceLocation MECHANIC = villager("profession/toolsmith");
    private static final ResourceLocation GUARD = villager("profession/armorer");
    private static final ResourceLocation THIEF = villager("profession/weaponsmith");
    private static final ResourceLocation JAILED = villager("profession/nitwit");
    private static final ResourceLocation PRINTER = villager("profession/cartographer");

    StaffRenderer(EntityRendererProvider.Context c) {
        super(c, new VillagerModel<>(c.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new Clothes(this));
        addLayer(new CrossedArmsItemLayer<>(this, c.getItemInHandRenderer()));
    }

    private static ResourceLocation villager(String name) {
        return ResourceLocation.withDefaultNamespace("textures/entity/villager/" + name + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Staff w) {
        return BASE;
    }

    @Override
    protected void scale(Staff w, PoseStack pose, float partial) {
        pose.scale(0.9375F, 0.9375F, 0.9375F);
    }

    private static final class Clothes extends RenderLayer<Staff, VillagerModel<Staff>> {
        Clothes(RenderLayerParent<Staff, VillagerModel<Staff>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, Staff w, float limbSwing, float limbAmount,
                           float partial, float age, float yaw, float pitch) {
            if (w.isInvisible()) return;
            renderColoredCutoutModel(getParentModel(), PLAINS, pose, buf, light, w, -1);
            renderColoredCutoutModel(getParentModel(), switch (w.role()) {
                case CLERK -> CLERK;
                case PRINTER -> PRINTER;
                case GUARD -> GUARD;
                case THIEF -> THIEF;
                case JAILED -> JAILED;
                case SELLER -> SELLER;
                case DEALER -> DEALER;
                case MECHANIC -> MECHANIC;
            }, pose, buf, light, w, -1);
        }
    }
}
