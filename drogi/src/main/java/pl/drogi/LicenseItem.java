package pl.drogi;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Klik villagera, potem klik pojazdu: villager siada za kierownica. */
public class LicenseItem extends Item {
    private static final String[] NAMES = {"Zenek", "Heniek", "Grażyna", "Rysiek", "Wanda", "Mirek", "Bożena", "Zbyszek"};

    public LicenseItem(Properties p) {
        super(p);
    }

    /** Zwykly villager albo pracownik z moda Wioska. */
    static boolean canDrive(Entity e) {
        return e instanceof Villager v && !v.isBaby()
                || e instanceof Mob && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("wioska:pracownik");
    }

    static void pick(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof LicenseItem) || !canDrive(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        CompoundTag t = new CompoundTag();
        t.putUUID("kierowca", e.getTarget().getUUID());
        e.getItemStack().set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        Drogi.say(e.getEntity(), e.getTarget().getName().getString() + " zdał na prawo jazdy! Teraz kliknij pojazd.");
    }

    static InteractionResult use(ItemStack s, Vehicle v, Player p) {
        if (p.isSecondaryUseActive()) {
            if (v.mobDriver() != null) {
                v.mobDriver().stopRiding();
                Drogi.say(p, "Kierowca wysiadł.");
            }
            return InteractionResult.CONSUME;
        }
        if (v.mobDriver() != null) {
            Drogi.say(p, v.mobDriver().getName().getString() + ": " + v.status());
            return InteractionResult.CONSUME;
        }
        if (v.kind.air()) {
            Drogi.say(p, v.kind.helicopter() ? "Helikopterem lata pilot. Kliknij villagera hełmem pilota." : "Samolotem latasz tylko Ty. Wsiądź pustą ręką.");
            return InteractionResult.CONSUME;
        }
        if (v.kind == Kind.BUS) {
            Drogi.say(p, "Do autobusu potrzebny jest kierowca autobusu. Kliknij villagera czapką kierowcy autobusu.");
            return InteractionResult.CONSUME;
        }
        if (v.kind.service()) {
            Drogi.say(p, v.kind == Kind.POLICE ? "Do radiowozu potrzebny jest policjant. Zatrudnij go odznaką." : v.kind == Kind.FIRETRUCK ? "Do wozu potrzebny jest strażak. Zatrudnij go hełmem strażaka."
                    : "Do karetki potrzebny jest ratownik. Zatrudnij go torbą ratownika.");
            return InteractionResult.CONSUME;
        }
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        Entity e = t.hasUUID("kierowca") ? ((ServerLevel) v.level()).getEntity(t.getUUID("kierowca")) : null;
        if (!(e instanceof Mob m) || !m.isAlive()) Drogi.say(p, "Najpierw kliknij villagera.");
        else if (m.distanceToSqr(v) > 32 * 32) Drogi.say(p, "Kierowca jest za daleko od pojazdu.");
        else if (!v.hire(m)) Drogi.say(p, "Miejsce kierowcy jest zajęte.");
        else {
            s.remove(DataComponents.CUSTOM_DATA);
            if (!m.hasCustomName()) m.setCustomName(Component.literal("Kierowca " + NAMES[m.getRandom().nextInt(NAMES.length)]));
            Drogi.say(p, v.kind == Kind.VAN ? "§aKonwojent będzie woził pieniądze z fabryki do banku!" : v.route.isEmpty() ? "§aKierowca siedzi za kółkiem. Daj mu jeszcze rozkład jazdy." : "§aKierowca rusza w trasę!");
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.prawo_jazdy"));
    }
}
