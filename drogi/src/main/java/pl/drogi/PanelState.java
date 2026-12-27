package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Stan panelu dla okna u gracza. open = otworz okno, inaczej tylko odswiez. */
public record PanelState(BlockPos pos, boolean open, CompoundTag data) implements CustomPacketPayload {
    static final Type<PanelState> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Drogi.ID, "stan_panelu"));
    static final StreamCodec<RegistryFriendlyByteBuf, PanelState> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, PanelState::pos,
            ByteBufCodecs.BOOL, PanelState::open, ByteBufCodecs.COMPOUND_TAG, PanelState::data, PanelState::new);

    @Override
    public Type<PanelState> type() {
        return TYPE;
    }
}
