package pl.drogi;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

/** Karta dostepu. Dziala z panelem, przy ktorym ja zarejestrowano. */
public class CardItem extends Item {
    public CardItem(Properties p) {
        super(p);
    }

    @Nullable
    static UUID code(ItemStack s) {
        if (!(s.getItem() instanceof CardItem)) return null;
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return t.hasUUID("kod") ? t.getUUID("kod") : null;
    }

    static void register(ItemStack s, UUID code) {
        CompoundTag t = new CompoundTag();
        t.putUUID("kod", code);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    static ItemStack of(UUID code) {
        ItemStack s = new ItemStack(Drogi.CARD.get());
        register(s, code);
        return s;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        UUID code = code(s);
        t.add(code == null ? Component.translatable("tooltip.drogi.karta_pusta") : Component.literal("§7Numer: " + code.toString().substring(0, 6).toUpperCase()));
    }
}
