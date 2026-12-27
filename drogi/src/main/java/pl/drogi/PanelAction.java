package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Klikniecie w oknie panelu. Serwer sprawdza dostep i odleglosc. */
public record PanelAction(BlockPos pos, int what) implements CustomPacketPayload {
    public enum Type { REFRESH, ARM, LOCK, ALARM, CARD }

    static final CustomPacketPayload.Type<PanelAction> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Drogi.ID, "panel"));
    static final StreamCodec<RegistryFriendlyByteBuf, PanelAction> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, PanelAction::pos, ByteBufCodecs.VAR_INT, PanelAction::what, PanelAction::new);

    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(TYPE, CODEC, (m, c) -> m.apply(c.player()));
        r.playToClient(PanelState.TYPE, PanelState.CODEC, (m, c) -> SecurityBlock.screen.accept(m));
    }

    boolean apply(Player p) {
        if (what < 0 || what >= Type.values().length || !p.level().isLoaded(pos) || p.distanceToSqr(pos.getCenter()) > 100) return false;
        if (!(p.level().getBlockEntity(pos) instanceof DeviceBlockEntity d) || d.kind() != SecurityBlock.Kind.PANEL || !d.allowed(p)) return false;
        d.action(p, Type.values()[what]);
        if (p instanceof ServerPlayer sp && sp.connection != null) PacketDistributor.sendToPlayer(sp, new PanelState(pos, false, d.state()));
        return true;
    }

    @Override
    public CustomPacketPayload.Type<PanelAction> type() {
        return TYPE;
    }
}
