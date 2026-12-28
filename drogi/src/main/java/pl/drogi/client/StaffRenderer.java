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
    private static final ResourceLocation CLERK = skin("kasjer");
    private static final ResourceLocation DOCTOR = skin("lekarz");
    private static final ResourceLocation INJURED = skin("poszkodowany");
    private static final ResourceLocation PATIENT = skin("pacjent");
    private static final ResourceLocation SELLER = skin("sprzedawca");
    private static final ResourceLocation DEALER = skin("sprzedawca_aut");
    private static final ResourceLocation MECHANIC = skin("mechanik");
    private static final ResourceLocation GUARD = skin("ochroniarz");
    private static final ResourceLocation THIEF = skin("zlodziej");
    private static final ResourceLocation JAILED = skin("aresztowany");
    private static final ResourceLocation POSTAL = skin("pocztowiec"), TEACHER = skin("nauczyciel"), COOK = skin("kucharz"), OFFICIAL = skin("urzednik"), RACER = skin("rajdowiec"), TAXI = skin("kierowca"), JUDGE = skin("sedzia");
    private static final ResourceLocation PRINTER = skin("drukarz");

    StaffRenderer(EntityRendererProvider.Context c) {
        super(c, new VillagerModel<>(c.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new Clothes(this));
        addLayer(new CrossedArmsItemLayer<>(this, c.getItemInHandRenderer()));
    }

    /** Wlasne stroje, bez grafik z gry. */
    private static ResourceLocation skin(String name) {
        return ResourceLocation.fromNamespaceAndPath("drogi", "textures/entity/" + name + ".png");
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
            renderColoredCutoutModel(getParentModel(), switch (w.role()) {
                case CLERK -> CLERK;
                case PRINTER -> PRINTER;
                case GUARD -> GUARD;
                case THIEF -> THIEF;
                case JAILED -> JAILED;
                case DOCTOR -> DOCTOR;
                case INJURED -> INJURED;
                case PATIENT -> PATIENT;
                case SELLER -> SELLER;
                case DEALER -> DEALER;
                case MECHANIC -> MECHANIC;
                case POSTAL -> POSTAL;
                case TEACHER -> TEACHER;
                case COOK -> COOK;
                case OFFICIAL -> OFFICIAL;
                case RACER -> RACER;
                case TAXI -> TAXI;
                case JUDGE -> JUDGE;
            }, pose, buf, light, w, -1);
        }
    }
}
