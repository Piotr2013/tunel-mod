package pl.drogi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;
import pl.drogi.Drogi;
import pl.drogi.Kind;
import pl.drogi.Vehicle;

/** Mundury policjantow, kierowcow i konwojentow. To dalej zwykli villagerzy, wiec stroj nakladamy na nich. */
final class Uniforms {
    private static final ResourceLocation POLICE = skin("policjant"), DRIVER = skin("kierowca"), COURIER = skin("konwojent"),
            FIREMAN = skin("strazak"), MEDIC = skin("ratownik"), POSTMAN = skin("listonosz"), BUSMAN = skin("kierowca_autobusu"), PILOT = skin("pilot");
    private static final Map<Villager, VillagerData> HIDDEN = new IdentityHashMap<>();

    private static ResourceLocation skin(String n) {
        return ResourceLocation.fromNamespaceAndPath(Drogi.ID, "textures/entity/" + n + ".png");
    }

    /** Stroj po aucie, a na piechote po imieniu, ktore nadaje odznaka albo prawo jazdy. */
    @Nullable
    static ResourceLocation of(LivingEntity e) {
        if (e.getVehicle() instanceof Vehicle v && v.mobDriver() == e) {
            return v.kind == Kind.POLICE ? POLICE : v.kind == Kind.FIRETRUCK ? FIREMAN : v.kind == Kind.AMBULANCE ? MEDIC : v.kind == Kind.VAN ? COURIER : v.kind == Kind.MAIL ? POSTMAN : v.kind == Kind.BUS ? BUSMAN : v.kind.rescue() ? PILOT : v.isCivil() ? null : DRIVER;
        }
        if (e.getCustomName() == null) return null;
        String n = e.getCustomName().getString();
        return n.startsWith("Policjant ") ? POLICE : n.startsWith("Strażak ") ? FIREMAN : n.startsWith("Ratownik ") ? MEDIC : n.startsWith("Listonosz ") ? POSTMAN : n.startsWith("Pilot ") ? PILOT : n.startsWith("Kierowca autobusu ") ? BUSMAN : n.startsWith("Kierowca ") ? DRIVER : null;
    }

    /** Pod mundurem nie moze wystawac stroj zawodu, np. kapelusz rolnika. */
    static void init() {
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Pre<?, ?> e) -> {
            if (!(e.getEntity() instanceof Villager v) || v.isBaby() || of(v) == null) return;
            HIDDEN.put(v, v.getVillagerData());
            v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.NONE, 1));
        });
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> e) -> {
            if (e.getEntity() instanceof Villager v && HIDDEN.remove(v) instanceof VillagerData d) v.setVillagerData(d);
        });
    }

    private static final Map<Villager, net.minecraft.world.item.ItemStack> SIGNS = new IdentityHashMap<>();

    /** Transparent widac nad glowa, a nie w zalozonych rekach. */
    static void initSigns() {
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Pre<?, ?> e) -> {
            if (!(e.getEntity() instanceof Villager v) || !v.getMainHandItem().is(Drogi.BANNER.get())) return;
            SIGNS.put(v, v.getMainHandItem());
            v.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        });
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> e) -> {
            if (!(e.getEntity() instanceof Villager v) || !(SIGNS.remove(v) instanceof net.minecraft.world.item.ItemStack s)) return;
            v.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
            var pose = e.getPoseStack();
            pose.pushPose();
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - v.yBodyRot));
            pose.translate(0, 2.35 + net.minecraft.util.Mth.sin((v.tickCount + e.getPartialTick()) * 0.25F + v.getId()) * 0.06, -0.28);
            pose.scale(1.35F, 1.35F, 1.35F);
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(s, net.minecraft.world.item.ItemDisplayContext.FIXED, e.getPackedLight(),
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, pose, e.getMultiBufferSource(), v.level(), v.getId());
            pose.popPose();
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void addLayers(EntityRenderersEvent.AddLayers e) {
        add(e, EntityType.VILLAGER);
        BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("wioska", "pracownik")).ifPresent(t -> add(e, t));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(EntityRenderersEvent.AddLayers e, EntityType type) {
        Object r = e.getRenderer(type);
        if (r instanceof LivingEntityRenderer l) l.addLayer(new Layer(l));
    }

    private static final class Layer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        Layer(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, T e, float limbSwing, float limbAmount, float partial, float age, float yaw, float pitch) {
            ResourceLocation skin = e.isInvisible() || e.isBaby() ? null : of(e);
            if (skin != null) renderColoredCutoutModel(getParentModel(), skin, pose, buf, light, e, -1);
        }
    }

    private Uniforms() {}
}
