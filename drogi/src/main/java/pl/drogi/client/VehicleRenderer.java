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

final class VehicleRenderer extends EntityRenderer<Vehicle> {
    private static final ResourceLocation PAINT = ResourceLocation.fromNamespaceAndPath(Drogi.ID, "textures/entity/lakier.png");
    private final ModelPart root;
    private final Kind kind;

    VehicleRenderer(EntityRendererProvider.Context c, Kind kind) {
        super(c);
        this.kind = kind;
        root = c.bakeLayer(switch (kind) {
            case TRUCK -> VehicleModel.TRUCK;
            case VAN, MAIL -> VehicleModel.VAN;
            case BUS -> VehicleModel.BUS;
            case SPORT -> VehicleModel.SPORT;
            case SUV -> VehicleModel.SUV;
            case FIRETRUCK -> VehicleModel.FIRETRUCK;
            case AMBULANCE -> VehicleModel.AMBULANCE;
            default -> VehicleModel.CAR;
        });
        shadowRadius = kind.big() ? 1.6F : 1.2F;
    }

    @Override
    public ResourceLocation getTextureLocation(Vehicle v) {
        return PAINT;
    }

    @Override
    public void render(Vehicle v, float yaw, float partial, PoseStack pose, MultiBufferSource buf, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (v.getHurtTime() > 0) pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(v.getHurtTime()) * 2));
        VertexConsumer solid = buf.getBuffer(RenderType.entityCutoutNoCull(PAINT));
        boolean police = kind.service();
        int body = kind == Kind.FIRETRUCK ? 0xC4161C : kind == Kind.AMBULANCE ? 0xF4F4EE : 0xF2F2F2;
        draw("body", pose, solid, light, police ? body : kind == Kind.MAIL ? 0xF2C230 : kind == Kind.BUS ? 0x2FA45C : v.color());
        draw("dark", pose, solid, light, 0x26262A);
        draw("cargo", pose, solid, light, kind == Kind.VAN ? 0xE8B830 : kind == Kind.MAIL ? 0xF6F6F0 : kind == Kind.BUS ? 0x2A4C9E : kind == Kind.SUV ? 0x3A3A40 : kind == Kind.FIRETRUCK ? 0xB4BAC4 : kind == Kind.AMBULANCE ? 0x1E9E5A : 0xE4E4E0);
        if (kind == Kind.SPORT) draw("stripe", pose, solid, light, 0xF4F4F4);
        if (kind == Kind.MAIL) draw("stripe", pose, solid, light, 0x1E3C82);
        if (kind == Kind.BUS) draw("stripe", pose, solid, light, 0xF4F1E4);
        if (kind == Kind.VAN) draw("stripe", pose, solid, light, 0xE8B830);
        draw("front", pose, solid, LightTexture.FULL_BRIGHT, 0xFFF6C8);
        draw("rear", pose, solid, light, 0xD02020);
        for (int i = 0; i < 6; i++) {
            ModelPart w = root.getChild("wheel" + i);
            w.xRot = v.wheels / (kind.big() ? 0.44F : 0.31F);
            draw("wheel" + i, pose, solid, light, 0x1A1A1C);
        }
        if (police) {
            draw("stripe", pose, solid, light, kind == Kind.POLICE ? 0x1E50C8 : kind == Kind.FIRETRUCK ? 0xF4F4F4 : 0xD8E84A);
            boolean on = v.siren(), left = v.tickCount / 5 % 2 == 0;
            draw("sirenL", pose, solid, on && left ? LightTexture.FULL_BRIGHT : light, kind != Kind.POLICE ? on && left ? 0x4080FF : 0x182870 : on && left ? 0xFF3030 : 0x701818);
            draw("sirenR", pose, solid, on && !left ? LightTexture.FULL_BRIGHT : light, on && !left ? 0x4080FF : 0x182870);
        }
        // szyba bez zapisu glebi, zeby nie zaslaniala kierowcy
        root.getChild("glass").render(pose, buf.getBuffer(RenderType.entityTranslucentEmissive(PAINT)), light, OverlayTexture.NO_OVERLAY, 0x409CC4DC);
        pose.popPose();
        super.render(v, yaw, partial, pose, buf, light);
    }

    private void draw(String part, PoseStack pose, VertexConsumer out, int light, int rgb) {
        root.getChild(part).render(pose, out, light, OverlayTexture.NO_OVERLAY, 0xFF000000 | rgb);
    }
}
