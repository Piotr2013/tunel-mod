package pl.drogi.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import pl.drogi.Drogi;

/** Klocki pojazdow w pikselach: y w gore, przod w strone +z. Kolory nadaje VehicleRenderer. */
final class VehicleModel {
    static final ModelLayerLocation CAR = layer("auto");
    static final ModelLayerLocation TRUCK = layer("ciezarowka");

    static final ModelLayerLocation SPORT = layer("auto_sportowe");
    static final ModelLayerLocation SUV = layer("auto_terenowe");
    static final ModelLayerLocation FIRETRUCK = layer("woz_strazacki");
    static final ModelLayerLocation AMBULANCE = layer("karetka");
    static final ModelLayerLocation VAN = layer("furgonetka");
    static final ModelLayerLocation BUS = layer("autobus");

    private static ModelLayerLocation layer(String n) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Drogi.ID, n), "main");
    }

    private static void part(PartDefinition root, String name, float[]... boxes) {
        CubeListBuilder b = CubeListBuilder.create();
        for (float[] c : boxes) b.texOffs(0, 0).addBox(c[0], c[1], c[2], c[3], c[4], c[5]);
        root.addOrReplaceChild(name, b, PartPose.ZERO);
    }

    private static float[] box(float x, float y, float z, float w, float h, float d) {
        return new float[] {x, y, z, w, h, d};
    }

    private static void wheels(PartDefinition root, float x, float r, float... zs) {
        for (int i = 0; i < 6; i++) {
            CubeListBuilder b = CubeListBuilder.create();
            float z = 0;
            if (i < zs.length * 2) {
                z = zs[i / 2];
                b.texOffs(0, 0).addBox(-2.5F, -r, -r * 0.6F, 5, r * 2, r * 1.2F).texOffs(0, 0).addBox(-2.4F, -r * 0.6F, -r, 4.8F, r * 1.2F, r * 2);
            }
            root.addOrReplaceChild("wheel" + i, b, PartPose.offset(i % 2 == 0 ? x : -x, r, z));
        }
    }

    static LayerDefinition car() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", box(-15, 5, -25, 30, 5, 50), box(-15, 10, 13, 30, 5, 12), box(-15, 10, -25, 30, 6, 10), box(-15, 10, -15, 2, 6, 28), box(13, 10, -15, 2, 6, 28),
                box(-14, 28, -14, 28, 2, 25), box(-14, 16, -15, 2, 12, 2), box(12, 16, -15, 2, 12, 2), box(-14, 15, 11, 2, 13, 2), box(12, 15, 11, 2, 13, 2));
        part(r, "glass", box(-13, 16, -14, 26, 12, 25));
        part(r, "dark", box(-15.5F, 4, 23, 31, 4, 3), box(-15.5F, 4, -26, 31, 4, 3), box(-12, 10, -13, 24, 1, 24));
        part(r, "front", box(-14, 10, 24.5F, 6, 3, 1), box(8, 10, 24.5F, 6, 3, 1));
        part(r, "rear", box(-14, 11, -25.5F, 5, 3, 1), box(9, 11, -25.5F, 5, 3, 1));
        part(r, "stripe", box(-15.2F, 9, -20, 30.4F, 3, 38));
        part(r, "sirenL", box(1, 30, -4, 8, 3, 4));
        part(r, "sirenR", box(-9, 30, -4, 8, 3, 4));
        part(r, "cargo");
        wheels(r, 13.5F, 5, 16, -16);
        return LayerDefinition.create(m, 64, 64);
    }

    static LayerDefinition truck() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", box(-18, 10, 14, 36, 13, 24), box(-17, 42, 15, 34, 3, 21), box(-17, 23, 14, 34, 19, 3),
                box(-17, 23, 34, 2, 19, 2), box(15, 23, 34, 2, 19, 2));
        part(r, "glass", box(-16, 23, 17, 32, 19, 18));
        part(r, "dark", box(-13, 7, -52, 26, 5, 88), box(-18.5F, 6, 36, 37, 5, 3), box(-18, 6, -54, 36, 4, 2));
        part(r, "front", box(-16, 13, 37.5F, 6, 4, 1), box(10, 13, 37.5F, 6, 4, 1));
        part(r, "rear", box(-16, 12, -54.5F, 5, 3, 1), box(11, 12, -54.5F, 5, 3, 1));
        part(r, "stripe");
        part(r, "sirenL");
        part(r, "sirenR");
        part(r, "cargo", box(-19, 12, -53, 38, 38, 64));
        wheels(r, 16, 7, 26, -26, -42);
        return LayerDefinition.create(m, 64, 64);
    }

    /** Kabriolet: niski, z pasem na masce i spojlerem. */
    static LayerDefinition sport() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", box(-15, 4, -27, 30, 5, 54), box(-15, 9, 10, 30, 4, 10), box(-15, 9, 20, 30, 2, 7), box(-15, 9, -27, 30, 5, 13),
                box(-15, 9, -14, 2, 4, 24), box(13, 9, -14, 2, 4, 24), box(-14, 14, -26, 2, 4, 3), box(12, 14, -26, 2, 4, 3), box(-15, 18, -27, 30, 1.5F, 6));
        part(r, "glass", box(-13, 13, 11, 26, 8, 1.5F));
        part(r, "dark", box(-15.5F, 3, 25, 31, 3, 3), box(-15.5F, 3, -28, 31, 4, 3), box(-13, 9, -13, 26, 1, 23), box(-13, 13, 10.5F, 1, 8.5F, 2.5F), box(12, 13, 10.5F, 1, 8.5F, 2.5F));
        part(r, "front", box(-14, 8.5F, 26.5F, 7, 2, 1), box(7, 8.5F, 26.5F, 7, 2, 1));
        part(r, "rear", box(-14, 10, -27.5F, 10, 2, 1), box(4, 10, -27.5F, 10, 2, 1));
        part(r, "stripe", box(-3, 9, 9.8F, 6, 4.2F, 10.3F), box(-3, 9, 20, 6, 2.2F, 7.2F), box(-3, 9, -27.2F, 6, 5.2F, 13));
        part(r, "sirenL");
        part(r, "sirenR");
        part(r, "cargo");
        wheels(r, 13.5F, 5, 17, -17);
        return LayerDefinition.create(m, 64, 64);
    }

    /** Terenowka: wysoka, z bagaznikiem dachowym i kolem zapasowym. */
    static LayerDefinition suv() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", box(-16, 9, -27, 32, 6, 54), box(-16, 15, 13, 32, 6, 13), box(-16, 15, -27, 32, 5, 3), box(-16, 15, -24, 2, 6, 37), box(14, 15, -24, 2, 6, 37),
                box(-15, 34, -26, 30, 2, 38), box(-15, 21, -26, 2, 13, 2), box(13, 21, -26, 2, 13, 2), box(-15, 21, 10, 2, 13, 2), box(13, 21, 10, 2, 13, 2),
                box(-15, 21, -8, 2, 13, 2), box(13, 21, -8, 2, 13, 2));
        part(r, "glass", box(-14, 21, -25, 28, 13, 36));
        part(r, "dark", box(-16.5F, 7, 25, 33, 5, 4), box(-16.5F, 7, -29, 33, 5, 3), box(-13, 15, -23, 26, 1, 35), box(-6, 15, -31, 12, 12, 4));
        part(r, "front", box(-15, 15, 25.5F, 6, 4, 1), box(9, 15, 25.5F, 6, 4, 1));
        part(r, "rear", box(-15.5F, 15, -27.5F, 4, 4, 1), box(11.5F, 15, -27.5F, 4, 4, 1));
        part(r, "stripe");
        part(r, "sirenL");
        part(r, "sirenR");
        part(r, "cargo", box(-13, 36.5F, -23, 1.5F, 1.5F, 32), box(11.5F, 36.5F, -23, 1.5F, 1.5F, 32), box(-13, 36.5F, -18, 26, 1.5F, 1.5F), box(-13, 36.5F, 4, 26, 1.5F, 1.5F), box(-8, 38, -15, 16, 5, 13));
        wheels(r, 14.5F, 7, 17, -17);
        return LayerDefinition.create(m, 64, 64);
    }

    /** Woz strazacki: kabina jak w ciezarowce, zabudowa z roletami i drabina na dachu. */
    static LayerDefinition firetruck() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", box(-18, 10, 14, 36, 13, 24), box(-17, 42, 15, 34, 3, 21), box(-17, 23, 14, 34, 19, 3),
                box(-17, 23, 34, 2, 19, 2), box(15, 23, 34, 2, 19, 2), box(-19, 12, -53, 38, 30, 64));
        part(r, "glass", box(-16, 23, 17.3F, 32, 19, 17.5F));
        part(r, "dark", box(-13, 7, -52, 26, 5, 88), box(-18.5F, 6, 36, 37, 5, 3), box(-18, 6, -54, 36, 4, 2), box(-14, 16, -53.6F, 28, 20, 1));
        part(r, "front", box(-16, 13, 37.5F, 6, 4, 1), box(10, 13, 37.5F, 6, 4, 1));
        part(r, "rear", box(-18, 12, -54.5F, 4, 5, 1), box(14, 12, -54.5F, 4, 5, 1));
        part(r, "stripe", box(-19.3F, 17, -52.8F, 38.6F, 4, 63.6F), box(-18.3F, 17, 11, 36.6F, 4, 27.2F));
        part(r, "sirenL", box(2, 45, 24, 13, 4, 6));
        part(r, "sirenR", box(-15, 45, 24, 13, 4, 6));
        float[][] ladder = new float[17][];
        ladder[0] = box(-10, 44, -52, 3, 3, 72);
        ladder[1] = box(7, 44, -52, 3, 3, 72);
        for (int i = 0; i < 11; i++) ladder[2 + i] = box(-7, 45, -49 + i * 6.5F, 14, 1.5F, 1.5F);
        for (int i = 0; i < 4; i++) ladder[13 + i] = box(i % 2 == 0 ? -19.5F : 19, 23, i < 2 ? -48 : -18, 0.5F, 15, 26);
        part(r, "cargo", ladder);
        wheels(r, 16, 7, 26, -26, -42);
        return LayerDefinition.create(m, 64, 64);
    }

    /** Karetka: furgon z zielonym krzyzem i sygnalami. */
    static LayerDefinition ambulance() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", box(-16, 6, -30, 32, 12, 60), box(-16, 18, -30, 32, 20, 36), box(-15, 34, 6, 30, 2, 18),
                box(-15, 18, 22, 2, 16, 2), box(13, 18, 22, 2, 16, 2));
        part(r, "glass", box(-14, 18, 6.5F, 28, 15.5F, 16.5F));
        part(r, "dark", box(-16.5F, 5, 28, 33, 4, 3), box(-16.5F, 5, -31, 33, 4, 3), box(-14, 22, -30.6F, 28, 11, 1));
        part(r, "front", box(-14, 12, 29.5F, 6, 3, 1), box(8, 12, 29.5F, 6, 3, 1));
        part(r, "rear", box(-15, 12, -30.7F, 4, 4, 1), box(11, 12, -30.7F, 4, 4, 1));
        part(r, "stripe", box(-16.3F, 13, -29.8F, 32.6F, 4, 59));
        part(r, "sirenL", box(1, 36, 9, 13, 4, 5));
        part(r, "sirenR", box(-14, 36, 9, 13, 4, 5));
        part(r, "cargo", box(-16.4F, 21, -14, 0.5F, 13, 5), box(-16.4F, 25, -18, 0.5F, 5, 13), box(15.9F, 21, -14, 0.5F, 13, 5), box(15.9F, 25, -18, 0.5F, 5, 13));
        wheels(r, 14, 6, 20, -20);
        return LayerDefinition.create(m, 64, 64);
    }

    static LayerDefinition van() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", box(-16, 6, -30, 32, 12, 60), box(-16, 18, -30, 32, 18, 36), box(-15, 34, 6, 30, 2, 18),
                box(-15, 18, 22, 2, 16, 2), box(13, 18, 22, 2, 16, 2));
        part(r, "glass", box(-14, 18, 6.5F, 28, 15.5F, 16.5F));
        part(r, "dark", box(-16.5F, 5, 28, 33, 4, 3), box(-16.5F, 5, -31, 33, 4, 3), box(-14, 20, -30.6F, 28, 13, 1));
        part(r, "front", box(-14, 12, 29.5F, 6, 3, 1), box(8, 12, 29.5F, 6, 3, 1));
        part(r, "rear", box(-15, 12, -30.7F, 4, 4, 1), box(11, 12, -30.7F, 4, 4, 1));
        part(r, "stripe", box(-16.3F, 21, -29, 32.6F, 4, 34));
        part(r, "sirenL");
        part(r, "sirenR");
        part(r, "cargo", box(-16.4F, 26, -16, 0.5F, 6, 8), box(15.9F, 26, -16, 0.5F, 6, 8));
        wheels(r, 14, 6, 20, -20);
        return LayerDefinition.create(m, 64, 64);
    }

    /** Autobus: duze okna, cztery rzedy siedzen i wyswietlacz nad szyba. */
    static LayerDefinition bus() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        float[][] body = new float[18][];
        body[0] = box(-20, 8, -56, 2, 14, 100);
        body[1] = box(18, 8, -56, 2, 14, 100);
        body[2] = box(-18, 8, 42, 36, 14, 2);
        body[3] = box(-18, 8, -56, 36, 20, 2);
        body[4] = box(-20, 43, -56, 40, 4, 100);
        body[5] = box(-18, 39, -56, 36, 4, 2);
        for (int i = 0; i < 6; i++) {
            float z = i == 5 ? 42 : -56 + i * 19.6F;
            body[6 + i] = box(-20, 22, z, 2, 21, 2);
            body[12 + i] = box(18, 22, z, 2, 21, 2);
        }
        part(r, "body", body);
        part(r, "glass", box(-19, 22, -55, 38, 21, 98));
        part(r, "dark", box(-18, 7, -54, 36, 2, 96), box(-20.5F, 6, 42, 41, 5, 3), box(-20.5F, 6, -57, 41, 5, 3), box(-20.2F, 9, 27, 0.5F, 33, 11), box(-9, 47, -40, 18, 3, 30), box(-14, 42, 43.6F, 28, 5, 0.6F));
        part(r, "front", box(-17, 12, 43.6F, 7, 4, 1), box(10, 12, 43.6F, 7, 4, 1), box(-11, 43.5F, 44, 22, 2, 0.6F));
        part(r, "rear", box(-19, 14, -56.6F, 4, 6, 1), box(15, 14, -56.6F, 4, 6, 1));
        part(r, "stripe", box(-20.3F, 17, -55.5F, 40.6F, 3, 82), box(-20.3F, 17, 38.5F, 40.6F, 3, 5.8F));
        part(r, "sirenL");
        part(r, "sirenR");
        float[][] seats = new float[18][];
        for (int i = 0; i < 4; i++) for (int s = 0; s < 2; s++) {
            float x = s == 0 ? 6 : -17, z = 8 - i * 16.8F;
            seats[i * 4 + s * 2] = box(x, 9, z, 11, 7, 10);
            seats[i * 4 + s * 2 + 1] = box(x, 16, z, 11, 14, 2);
        }
        seats[16] = box(1.5F, 9, 27, 11, 7, 9);
        seats[17] = box(1.5F, 16, 26, 11, 14, 2);
        part(r, "cargo", seats);
        wheels(r, 17.5F, 7, 27, -32);
        return LayerDefinition.create(m, 64, 64);
    }

    private VehicleModel() {}
}
