package pl.drogi;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Tresc listu z okna pisania albo prosba o odpowiedz na odebrany list. */
public record LetterPayload(boolean offhand, String text, boolean answer) implements CustomPacketPayload {
    static final Type<LetterPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Drogi.ID, "list"));
    static final StreamCodec<RegistryFriendlyByteBuf, LetterPayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, LetterPayload::offhand,
            ByteBufCodecs.stringUtf8(LetterItem.MAX * 4), LetterPayload::text, ByteBufCodecs.BOOL, LetterPayload::answer, LetterPayload::new);

    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, CODEC, (m, c) -> m.apply(c.player()));
    }

    void apply(Player p) {
        ItemStack s = p.getItemInHand(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(s.getItem() instanceof LetterItem)) return;
        CompoundTag t = LetterItem.data(s);
        if (t.getBoolean("odebrany") != answer) return;
        if (answer) { // odebrany list zmienia sie w czysty, juz zaadresowany
            java.util.UUID to = t.getUUID("od");
            boolean player = p.getServer().getProfileCache() != null && p.getServer().getProfileCache().get(to).isPresent() || p.getServer().getPlayerList().getPlayer(to) != null;
            LetterItem.set(s, new CompoundTag());
            LetterItem.address(s, to, t.getString("od_kto"), player);
            return;
        }
        t.putString("tekst", text.length() > LetterItem.MAX ? text.substring(0, LetterItem.MAX) : text);
        LetterItem.set(s, t);
    }

    @Override
    public Type<LetterPayload> type() {
        return TYPE;
    }
}
