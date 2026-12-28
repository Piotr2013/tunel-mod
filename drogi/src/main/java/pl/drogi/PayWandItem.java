package pl.drogi;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Rozdzka wyplat. Klik skrzyni, a potem pracownikow (dowolnie wielu), albo najpierw pracownik, potem skrzynia.
 * Miejsce zapisuje sie w danych stworzenia, wiec czyta je tez mod Data Center.
 */
public class PayWandItem extends Item {
    static final String KEY = "drogi_wyplata";
    static final int RANGE = 64;

    public PayWandItem(Properties p) {
        super(p);
    }

    static boolean paid(Entity e) {
        return e instanceof Staff s ? Wages.of(s.role()) > 0 : BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("datacenter:technik");
    }

    private static CompoundTag data(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static void click(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof PayWandItem)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide || e.getHand() != InteractionHand.MAIN_HAND) return;
        Player p = e.getEntity();
        Entity who = e.getTarget();
        if (who.getVehicle() instanceof Vehicle v && who == v.mobDriver()) who = v; // klik w kierowce znaczy to samo, co w auto
        if (who instanceof Vehicle v && !driver(v, p)) return;
        if (who instanceof net.minecraft.world.entity.Mob m && !paid(m) && LicenseItem.canDrive(m)) {
            Drogi.say(p, "Kierowcę najpierw posadź za kierownicą prawem jazdy, a potem kliknij go tą różdżką.");
            return;
        }
        if (!(who instanceof Vehicle) && !paid(who)) {
            Drogi.say(p, "§eTa osoba nie bierze wypłaty ze skrzyni.");
            return;
        }
        CompoundTag t = data(e.getItemStack());
        if (t.contains("skrzynia")) {
            assign(who, BlockPos.of(t.getLong("skrzynia")), p);
            return;
        }
        t.putUUID("pracownik", who.getUUID());
        e.getItemStack().set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        Drogi.say(p, "Wybrano: " + name(who) + ". Kliknij teraz skrzynię z jego wypłatą.");
    }

    private static String name(Entity e) {
        return e instanceof Vehicle v && v.mobDriver() != null ? v.mobDriver().getName().getString() : e.getName().getString();
    }

    /** Czy kierowcy tego pojazdu placi gracz. */
    private static boolean driver(Vehicle v, Player p) {
        String no = v.kind == Kind.VAN || v.kind == Kind.BANK_HELI ? "Konwojentowi płaci bank, 2 zł za kurs." : v.kind.service() ? "Policji, straży i pogotowiu płaci państwo." : v.civil ? "To prywatne auto mieszkańca." : null;
        if (no != null) Drogi.say(p, no);
        return no == null;
    }

    static boolean assign(Entity who, BlockPos chest, @Nullable Player p) {
        if (!(who instanceof Vehicle) && !chest.closerThan(who.blockPosition(), RANGE)) {
            if (p != null) Drogi.say(p, "§eZa daleko. Skrzynia może być do " + RANGE + " bloków od pracownika.");
            return false;
        }
        who.getPersistentData().putLong(KEY, chest.asLong());
        if (p != null) {
            Drogi.say(p, "§a" + name(who) + " będzie brać wypłatę z tej skrzyni." + (who instanceof Vehicle ? " §fPo każdym rozładunku: 4 zł + bramki + paliwo." : ""));
            Vec3 a = who.getEyePosition(), d = chest.getCenter().subtract(a);
            int n = Math.min(80, (int) (d.length() * 2) + 1);
            for (int i = 0; i <= n; i++) {
                Vec3 at = a.add(d.scale(i / (double) n));
                ((ServerLevel) who.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        return true;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack s, UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = c.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof Container) || level.getBlockEntity(pos) instanceof DeviceBlockEntity || level.getBlockEntity(pos) instanceof PressBlockEntity) {
            Drogi.say(p, "Kliknij skrzynię albo beczkę z pieniędzmi.");
            return InteractionResult.SUCCESS;
        }
        CompoundTag t = data(s);
        if (t.hasUUID("pracownik") && level.getEntity(t.getUUID("pracownik")) instanceof Entity who) assign(who, pos, p);
        else Drogi.say(p, "§aSkrzynia wypłat wybrana. §fKlikaj teraz pracowników, którzy mają z niej brać.");
        t.remove("pracownik");
        t.putLong("skrzynia", pos.asLong());
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!p.isSecondaryUseActive() || !s.has(DataComponents.CUSTOM_DATA)) return InteractionResultHolder.pass(s);
        s.remove(DataComponents.CUSTOM_DATA);
        if (!level.isClientSide) Drogi.say(p, "Różdżka wyczyszczona. Wybierz nową skrzynię.");
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.rozdzka_wyplat"));
    }
}
