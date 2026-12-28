package pl.drogi.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import pl.drogi.Drogi;
import pl.drogi.Kind;

@Mod(value = Drogi.ID, dist = Dist.CLIENT)
public final class DrogiClient {
    public DrogiClient(IEventBus modBus) {
        new BuildingPreview();
        Uniforms.init();
        Uniforms.initSigns();
        modBus.addListener(Uniforms::addLayers);
        CameraView.init();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent e) -> {
            var p = net.minecraft.client.Minecraft.getInstance().player;
            if (p != null && p.getVehicle() instanceof pl.drogi.Vehicle v && (v.kind.air() || v.kind.big())) e.setDistance(v.kind.air() ? 13 : 9);
        });
        pl.drogi.Vehicle.climbKeys = p -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (p != mc.player || mc.screen != null) return 0;
            return mc.options.keyJump.isDown() ? 1 : mc.options.keySprint.isDown() ? -1 : 0;
        };
        pl.drogi.GazetteItem.screen = s -> net.minecraft.client.Minecraft.getInstance().setScreen(new GazetteScreen(s));
        pl.drogi.LetterItem.screen = (s, h) -> net.minecraft.client.Minecraft.getInstance().setScreen(new LetterScreen(s, h));
        pl.drogi.SecurityBlock.screen = PanelScreen::receive;
        pl.drogi.BoardBlock.editor = be -> net.minecraft.client.Minecraft.getInstance().setScreen(new BoardScreen(be));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(Drogi.DEVICE_BE.get(), c -> new LaserRenderer());
            e.registerBlockEntityRenderer(Drogi.BOARD_BE.get(), BoardRenderer::new);
            e.registerEntityRenderer(Drogi.STAFF.get(), StaffRenderer::new);
            for (Kind k : Kind.values()) e.registerEntityRenderer(k.type(), c -> k.air() ? new AircraftRenderer(c, k) : new VehicleRenderer(c, k));
        });
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> {
            e.registerLayerDefinition(VehicleModel.CAR, VehicleModel::car);
            e.registerLayerDefinition(VehicleModel.SPORT, VehicleModel::sport);
            e.registerLayerDefinition(VehicleModel.SUV, VehicleModel::suv);
            e.registerLayerDefinition(VehicleModel.FIRETRUCK, VehicleModel::firetruck);
            e.registerLayerDefinition(VehicleModel.AMBULANCE, VehicleModel::ambulance);
            e.registerLayerDefinition(AircraftModel.HELI, AircraftModel::heli);
            e.registerLayerDefinition(AircraftModel.PLANE, AircraftModel::plane);
            e.registerLayerDefinition(VehicleModel.BUS, VehicleModel::bus);
            e.registerLayerDefinition(VehicleModel.VAN, VehicleModel::van);
            e.registerLayerDefinition(VehicleModel.TRUCK, VehicleModel::truck);
        });
        if (Boolean.getBoolean("drogi.fotki")) { // tylko przy budowaniu na GitHubie
            try {
                Class.forName("pl.drogi.client.Fotki").getConstructor().newInstance();
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }
}
