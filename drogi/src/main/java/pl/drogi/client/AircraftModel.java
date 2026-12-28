package pl.drogi.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import pl.drogi.Drogi;

/** Piksele: y w gore, przod w strone +z. */
final class AircraftModel {
    static final ModelLayerLocation HELI = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Drogi.ID, "helikopter"), "main");
    static final ModelLayerLocation PLANE = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Drogi.ID, "samolot"), "main");

    private static float[] box(float x, float y, float z, float w, float h, float d) {
        return new float[] {x, y, z, w, h, d};
    }

    private static void part(PartDefinition root, String name, float px, float py, float pz, float[]... boxes) {
        CubeListBuilder b = CubeListBuilder.create();
        for (float[] c : boxes) b.texOffs(0, 0).addBox(c[0], c[1], c[2], c[3], c[4], c[5]);
        root.addOrReplaceChild(name, b, PartPose.offset(px, py, pz));
    }

    static LayerDefinition heli() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", 0, 0, 0, box(-14, 8, -24, 28, 10, 50), box(-14, 18, -24, 28, 24, 8), box(-13, 42, -24, 26, 3, 44), box(-11, 8, 26, 22, 9, 7), box(-8, 9, 33, 16, 6, 4),
                box(-14, 18, 24, 2, 24, 2), box(12, 18, 24, 2, 24, 2), box(-14, 18, 2, 2, 24, 3), box(12, 18, 2, 2, 24, 3),
                box(-8, 26, -38, 16, 16, 14), box(-4, 32, -84, 8, 8, 46), box(-1.5F, 32, -96, 3, 24, 13), box(-14, 34, -78, 28, 2, 8), box(-7, 45, -14, 14, 5, 22));
        part(r, "glass", 0, 0, 0, box(-13.5F, 18, -16, 27, 24, 41), box(-10.5F, 17, 25, 21, 14, 7));
        part(r, "dark", 0, 0, 0, box(-17, 0, -22, 3, 2, 50), box(14, 0, -22, 3, 2, 50), box(-16, 2, -12, 2, 7, 2), box(14, 2, -12, 2, 7, 2), box(-16, 2, 14, 2, 7, 2), box(14, 2, 14, 2, 7, 2),
                box(-2, 50, -4, 4, 6, 4), box(-12, 18, 19, 24, 7, 4));
        part(r, "seats", 0, 0, 0, box(1, 14, 9, 10, 6, 9), box(1, 20, 8, 10, 14, 2), box(-11, 14, 9, 10, 6, 9), box(-11, 20, 8, 10, 14, 2), box(1, 14, -8, 10, 6, 9), box(1, 20, -10, 10, 14, 2), box(-11, 14, -8, 10, 6, 9), box(-11, 20, -10, 10, 14, 2));
        part(r, "stripe", 0, 0, 0, box(-14.3F, 12, -23.5F, 28.6F, 3, 49), box(-4.3F, 35, -80, 8.6F, 2, 30));
        part(r, "tank", 0, 0, 0, box(-9, 3, -14, 18, 6, 28), box(-14.4F, 28, -23, 0.5F, 8, 6), box(13.9F, 28, -23, 0.5F, 8, 6));
        part(r, "hold", 0, 0, 0, box(-14.4F, 18, -17, 1.5F, 23, 20), box(12.9F, 18, -17, 1.5F, 23, 20), box(-14.6F, 20, -15, 0.4F, 19, 1), box(-14.6F, 20, -7, 0.4F, 19, 1), box(-14.6F, 20, 1, 0.4F, 19, 1),
                box(14.2F, 20, -15, 0.4F, 19, 1), box(14.2F, 20, -7, 0.4F, 19, 1), box(14.2F, 20, 1, 0.4F, 19, 1));
        part(r, "crates", 0, 0, 0, box(-11, 2, -18, 10, 6, 14), box(1, 2, -18, 10, 6, 14), box(-11, 2, -2, 22, 6, 14));
        part(r, "sign", 0, 0, 0, box(-15, 24, -11, 0.6F, 10, 10), box(14.4F, 24, -11, 0.6F, 10, 10), box(-8.3F, 28, -39.5F, 16.6F, 10, 1.6F));
        part(r, "cross", 0, 0, 0, box(-14.5F, 26, -21, 0.6F, 12, 3), box(-14.5F, 30.5F, -23.5F, 0.6F, 3, 8), box(13.9F, 26, -21, 0.6F, 12, 3), box(13.9F, 30.5F, -23.5F, 0.6F, 3, 8));
        part(r, "front", 0, 0, 0, box(-6, 10, 36.6F, 4, 3, 1), box(2, 10, 36.6F, 4, 3, 1));
        part(r, "beacon", 0, 0, 0, box(-1.5F, 56, -96, 3, 2, 4), box(-2, 6, -20, 4, 2, 4));
        part(r, "rotor", 0, 57, -2, box(-70, 0, -3, 140, 1, 6), box(-3, 0, -70, 6, 1, 140), box(-4, -1, -4, 8, 3, 8));
        part(r, "tail", 3, 46, -90, box(0, -12, -1.5F, 1, 24, 3), box(0, -1.5F, -12, 1, 3, 24));
        return LayerDefinition.create(m, 64, 64);
    }

    static LayerDefinition plane() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        part(r, "body", 0, 0, 0, box(-14, 9, -34, 28, 11, 58), box(-14, 20, -34, 28, 22, 8), box(-13, 9, 24, 26, 18, 18), box(-9, 11, 42, 18, 14, 5), box(-10, 14, -62, 20, 22, 28), box(-6, 20, -92, 12, 14, 30),
                box(-14, 20, 22, 2, 22, 2), box(12, 20, 22, 2, 22, 2), box(-14, 20, -4, 2, 22, 3), box(12, 20, -4, 2, 22, 3),
                box(-88, 42, -6, 176, 4, 26), box(-14, 42, -34, 28, 3, 58), box(-1.5F, 34, -96, 3, 28, 18), box(-32, 28, -94, 64, 3, 14));
        part(r, "glass", 0, 0, 0, box(-13.5F, 20, -26, 27, 22, 49));
        part(r, "dark", 0, 0, 0, box(-20, 0, -6, 4, 10, 10), box(16, 0, -6, 4, 10, 10), box(-2, 0, 30, 4, 8, 8), box(-18, 6, -3, 5, 4, 4), box(13, 6, -3, 5, 4, 4), box(-1, 7, 32, 2, 4, 3), box(-12, 20, 18, 24, 5, 4),
                box(-60, 20, 4, 2, 0.5F, 2), box(-2, 15, 47, 4, 5, 4));
        part(r, "seats", 0, 0, 0, box(1, 13, 5, 10, 6, 9), box(1, 19, 3, 10, 14, 2), box(-11, 13, 5, 10, 6, 9), box(-11, 19, 3, 10, 14, 2), box(1, 13, -13, 10, 6, 9), box(1, 19, -15, 10, 14, 2), box(-11, 13, -13, 10, 6, 9), box(-11, 19, -15, 10, 14, 2));
        part(r, "stripe", 0, 0, 0, box(-14.3F, 14, -33.5F, 28.6F, 3, 57), box(-10.3F, 22, -61.5F, 20.6F, 3, 27), box(-88.5F, 41.7F, -5.8F, 8, 4.6F, 25.6F), box(80.5F, 41.7F, -5.8F, 8, 4.6F, 25.6F), box(-1.8F, 52, -95.8F, 3.6F, 5, 17.6F));
        part(r, "tank", 0, 0, 0);
        part(r, "cross", 0, 0, 0);
        part(r, "front", 0, 0, 0, box(-70, 43, 20, 6, 2, 0.8F), box(64, 43, 20, 6, 2, 0.8F));
        part(r, "beacon", 0, 0, 0, box(-1.5F, 62, -90, 3, 2, 3));
        part(r, "rotor", 0, 18, 51, box(-2.5F, -24, 0, 5, 48, 1), box(-24, -2.5F, 0.2F, 48, 5, 1), box(-3, -3, -1, 6, 6, 3));
        part(r, "tail", 0, 0, 0);
        return LayerDefinition.create(m, 64, 64);
    }

    private AircraftModel() {}
}
