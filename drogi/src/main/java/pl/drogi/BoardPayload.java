package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Nowy napis na szyldzie, wyslany z okna edycji do serwera. */
public record BoardPayload(BlockPos pos, String text, int style, boolean lit) implements CustomPacketPayload {
    static final Type<BoardPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Drogi.ID, "szyld"));
    static final StreamCodec<RegistryFriendlyByteBuf, BoardPayload> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, BoardPayload::pos,
            ByteBufCodecs.stringUtf8(256), BoardPayload::text, ByteBufCodecs.VAR_INT, BoardPayload::style, ByteBufCodecs.BOOL, BoardPayload::lit, BoardPayload::new);

    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, CODEC, (m, c) -> m.apply(c.player()));
    }

    /** Serwer sam sprawdza, czy gracz stoi blisko i moze tu budowac. */
    boolean apply(Player p) {
        if (!p.level().isLoaded(pos) || !p.mayBuild() || p.distanceToSqr(pos.getCenter()) > 144 || !p.level().mayInteract(p, pos)) return false;
        if (!(p.level().getBlockEntity(pos) instanceof BoardBlockEntity be) || !(be.getBlockState().getBlock() instanceof BoardBlock b) || b.city) return false;
        be.set(text, style, lit);
        return true;
    }

    @Override
    public Type<BoardPayload> type() {
        return TYPE;
    }
}
