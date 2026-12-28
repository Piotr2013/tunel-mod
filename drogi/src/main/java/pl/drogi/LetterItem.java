package pl.drogi;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** List: klik osoby ustawia adresata, klik w powietrzu otwiera okno, klik skrzynki wysyla. */
public class LetterItem extends Item {
    public static final int MAX = 400;
    private static final String[] NAMES = {"Zosia", "Staszek", "Hania", "Kuba", "Lena", "Wojtek", "Basia", "Olek", "Marysia", "Franek", "Tosia", "Adam"};
    /** Okno pisania, ustawiane tylko po stronie klienta. */
    public static BiConsumer<ItemStack, InteractionHand> screen = (s, h) -> { };

    public LetterItem(Properties p) {
        super(p);
    }

    public static CompoundTag data(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static void set(ItemStack s, CompoundTag t) {
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    /** Mieszkaniec bez imienia dostaje je przy pierwszym liscie. */
    static void introduce(LivingEntity e) {
        if (!(e instanceof Player) && !e.hasCustomName()) e.setCustomName(Component.literal(NAMES[e.getRandom().nextInt(NAMES.length)]));
    }

    static void address(ItemStack s, UUID id, String name, boolean player) {
        CompoundTag t = data(s);
        t.putUUID("do", id);
        t.putString("do_kto", name);
        t.putBoolean("gracz", player);
        set(s, t);
    }

    static ItemStack received(MailData.Mail m) {
        ItemStack s = new ItemStack(Drogi.LETTER.get());
        CompoundTag t = new CompoundTag();
        t.putBoolean("odebrany", true);
        t.putUUID("od", m.from);
        t.putString("od_kto", m.fromName);
        t.putString("do_kto", m.toName);
        t.putString("tekst", m.text);
        set(s, t);
        return s;
    }

    static void click(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof LetterItem) || !(e.getTarget() instanceof LivingEntity who)) return;
        if (!(who instanceof Player) && !(who instanceof Staff) && !LicenseItem.canDrive(who)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (data(e.getItemStack()).getBoolean("odebrany")) {
            Drogi.say(e.getEntity(), "To list do Ciebie. Żeby odpisać, otwórz go i kliknij „Odpisz”.");
            return;
        }
        introduce(who);
        address(e.getItemStack(), who.getUUID(), MailData.name(who), who instanceof Player);
        Drogi.say(e.getEntity(), "List zaadresowany: §e" + MailData.name(who) + "§f. " + (data(e.getItemStack()).getString("tekst").isBlank() ? "Teraz kliknij nim w powietrzu i napisz treść." : "Wrzuć go do skrzynki pocztowej."));
    }

    /** Klik skrzynki albo okienka poczty z listem w rece. Prezent bierze z drugiej reki. */
    static void send(Player p, ItemStack s) {
        CompoundTag t = data(s);
        if (t.getBoolean("odebrany")) {
            Drogi.say(p, "To list do Ciebie. Otwórz go i kliknij „Odpisz”.");
            return;
        }
        if (!t.hasUUID("do")) {
            Drogi.say(p, "§eTen list nie ma adresata. Kliknij nim osobę, do której piszesz.");
            return;
        }
        if (t.getString("tekst").isBlank()) {
            Drogi.say(p, "§eList jest pusty. Kliknij nim w powietrzu i coś napisz.");
            return;
        }
        if (!Money.pay(p, MailData.STAMP)) {
            Drogi.say(p, "§cZnaczek kosztuje " + MailData.STAMP + " zł.");
            return;
        }
        MailData.Mail m = new MailData.Mail();
        m.from = p.getUUID();
        m.fromName = p.getName().getString();
        m.to = t.getUUID("do");
        m.toName = t.getString("do_kto");
        m.player = t.getBoolean("gracz");
        m.text = t.getString("tekst");
        ItemStack gift = p.getOffhandItem();
        if (!gift.isEmpty() && !(gift.getItem() instanceof LetterItem) && p.getMainHandItem() == s) m.gift = gift.copyAndClear();
        MailData.get(p.level()).post(m, p.level().getServer().overworld().getGameTime());
        Drogi.say(p, "§aList do: " + m.toName + " wysłany!" + (m.gift.isEmpty() ? "" : " §fDołączony prezent: " + m.gift.getHoverName().getString() + " x" + m.gift.getCount() + "."));
        s.shrink(1);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (level.isClientSide) screen.accept(s, hand);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack s) {
        CompoundTag t = data(s);
        if (t.getBoolean("odebrany")) return Component.literal("List od: " + t.getString("od_kto"));
        return t.contains("do_kto") ? Component.literal("List do: " + t.getString("do_kto")) : super.getName(s);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.list"));
    }
}
