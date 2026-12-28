package pl.drogi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pl.drogi.Drogi;
import pl.drogi.Kind;
import pl.drogi.Vehicle;

/** Samolot i helikoptery: przechylaja sie w locie, a smiglo rozpedza sie po starcie silnika. */
final class AircraftRenderer extends EntityRenderer<Vehicle> {
    private static final ResourceLocation PAINT = ResourceLocation.fromNamespaceAndPath(Drogi.ID, "textures/entity/lakier.png");
    private final ModelPart root;
    private final Kind kind;

    AircraftRenderer(EntityRendererProvider.Context c, Kind kind) {
        super(c);
        this.kind = kind;
        root = c.bakeLayer(kind == Kind.PLANE ? AircraftModel.PLANE : AircraftModel.HELI);
        shadowRadius = 1.6F;
    }

    @Override
    public ResourceLocation getTextureLocation(Vehicle v) {
        return PAINT;
    }

    @Override
    public boolean shouldRender(Vehicle v, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        return v.shouldRender(x, y, z) && f.isVisible(v.getBoundingBoxForCulling().inflate(4));
    }

    @Override
    public void render(Vehicle v, float yaw, float partial, PoseStack pose, MultiBufferSource buf, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.translate(0, 1.2, 0);
        pose.mulPose(Axis.XP.rotationDegrees(v.tilt));
        pose.mulPose(Axis.ZP.rotationDegrees(v.roll));
        pose.translate(0, -1.2, 0);
        if (v.getHurtTime() > 0) pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(v.getHurtTime()) * 2));
        VertexConsumer solid = buf.getBuffer(RenderType.entityCutoutNoCull(PAINT));
        int body = kind == Kind.FIRE_HELI ? 0xD02A1E : kind == Kind.MED_HELI ? 0xF4C81E : kind == Kind.CARGO_HELI ? 0xE0761A : kind == Kind.BANK_HELI ? 0x24384E : v.color();
        draw("body", pose, solid, light, body);
        draw("dark", pose, solid, light, 0x2A2A30);
        draw("seats", pose, solid, light, 0x5A4634);
        draw("stripe", pose, solid, light, kind == Kind.MED_HELI ? 0xD02828 : kind == Kind.PLANE ? 0xC8323C : kind == Kind.CARGO_HELI ? 0x2A2A30 : kind == Kind.BANK_HELI ? 0xE8B830 : 0xF4F4F0);
        if (kind == Kind.FIRE_HELI) draw("tank", pose, solid, light, 0xE8E8EC);
        if (kind == Kind.CARGO_HELI || kind == Kind.BANK_HELI) draw("hold", pose, solid, light, kind == Kind.BANK_HELI ? 0x8C98A4 : 0x565C66);
        if (kind == Kind.CARGO_HELI) draw("crates", pose, solid, light, 0x9A6B3C);
        if (kind == Kind.BANK_HELI) draw("sign", pose, solid, light, 0xE8B830);
        if (kind == Kind.MED_HELI) draw("cross", pose, solid, light, 0xF4F4F0);
        draw("front", pose, solid, LightTexture.FULL_BRIGHT, 0xFFF6C8);
        boolean blink = v.tickCount / 8 % 2 == 0;
        draw("beacon", pose, solid, v.siren() && blink ? LightTexture.FULL_BRIGHT : light, kind == Kind.MED_HELI ? 0x4080FF : 0xFF3030);
        float spin = v.rotor + v.rotorSpeed * partial * (kind == Kind.PLANE ? 1.3F : 0.9F);
        ModelPart main = root.getChild("rotor"), tail = root.getChild("tail");
        if (kind == Kind.PLANE) main.zRot = spin;
        else {
            main.yRot = spin;
            tail.xRot = spin * 1.7F;
            draw("tail", pose, solid, light, 0x2A2A30);
        }
        draw("rotor", pose, solid, light, 0x34343A);
        root.getChild("glass").render(pose, buf.getBuffer(RenderType.entityTranslucentEmissive(PAINT)), light, OverlayTexture.NO_OVERLAY, 0x409CC4DC);
        pose.popPose();
        super.render(v, yaw, partial, pose, buf, light);
    }

    private void draw(String part, PoseStack pose, VertexConsumer out, int light, int rgb) {
        root.getChild(part).render(pose, out, light, OverlayTexture.NO_OVERLAY, 0xFF000000 | rgb);
    }
}
