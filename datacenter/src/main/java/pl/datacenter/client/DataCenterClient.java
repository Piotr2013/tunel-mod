package pl.datacenter.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import pl.datacenter.DataCenter;

@Mod(value = DataCenter.ID, dist = Dist.CLIENT)
public final class DataCenterClient {
    public DataCenterClient(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(DataCenter.TECHNICIAN.get(), TechnicianRenderer::new));
        if (Boolean.getBoolean("datacenter.fotki")) { // tylko przy budowaniu na GitHubie
            try {
                Class.forName("pl.datacenter.client.Fotki").getConstructor().newInstance();
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }
}
