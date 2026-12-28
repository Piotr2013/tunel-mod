package pl.drogi;

import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Zatrudnia villagera w sluzbach: policji, strazy albo pogotowiu. Sam wsiada do najblizszego wolnego wozu. */
public class PoliceBadgeItem extends Item {
    private static final int RANGE = 32;
    private static final String[] NAMES = {"Marek", "Ewa", "Tomek", "Ania", "Krzysiek", "Magda", "Paweł", "Ola"};
    final Kind kind;

    public PoliceBadgeItem(Properties p, Kind kind) {
        super(p);
        this.kind = kind;
    }

    private static String tag(Kind k) {
        return k == Kind.POLICE ? "drogi_policjant" : "drogi_sluzba_" + k.name();
    }

    static String title(Kind k) {
        return k == Kind.FIRE_HELI ? "Pilot" : k == Kind.POLICE ? "Policjant" : k == Kind.FIRETRUCK ? "Strażak" : k == Kind.MAIL ? "Listonosz" : k == Kind.BUS ? "Kierowca autobusu" : "Ratownik";
    }

    private static String car(Kind k) {
        return k == Kind.FIRE_HELI ? "helikopter gaśniczy albo ratunkowy" : k == Kind.POLICE ? "radiowóz" : k == Kind.FIRETRUCK ? "wóz strażacki" : k == Kind.MAIL ? "auto pocztowe" : k == Kind.BUS ? "autobus" : "karetkę";
    }

    /** Pilot lata oboma helikopterami sluzb, reszta tylko swoim pojazdem. */
    private static boolean fits(Kind badge, Kind car) {
        return badge == Kind.FIRE_HELI ? car.rescue() : badge == car;
    }

    static boolean isOfficer(Mob m, Kind k) {
        return m.getPersistentData().getBoolean(tag(k));
    }

    static void click(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof PoliceBadgeItem badge) || !LicenseItem.canDrive(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        Mob m = (Mob) e.getTarget();
        Kind k = badge.kind;
        if (!isOfficer(m, k)) {
            hire(m, k);
            e.getItemStack().consume(1, e.getEntity());
        }
        Vehicle car = board(m, k);
        Drogi.say(e.getEntity(), "§a" + m.getName().getString() + (car != null ? " wsiada i czeka na akcję!"
                : " gotowy do służby! §fPostaw " + car(k) + " do " + RANGE + " bloków stąd i kliknij pojazd tym samym przedmiotem."));
        if (car != null) warn(car, e.getEntity());
    }

    static void hire(Mob m) {
        hire(m, Kind.POLICE);
    }

    static void hire(Mob m, Kind k) {
        for (Kind other : new Kind[] {Kind.POLICE, Kind.FIRETRUCK, Kind.AMBULANCE, Kind.MAIL, Kind.BUS, Kind.FIRE_HELI}) m.getPersistentData().remove(tag(other));
        m.getPersistentData().putBoolean(tag(k), true);
        m.setPersistenceRequired();
        m.setCustomName(Component.literal(title(k) + " " + NAMES[m.getRandom().nextInt(NAMES.length)]));
    }

    @Nullable
    static Vehicle board(Mob m) {
        return board(m, Kind.POLICE);
    }

    @Nullable
    static Vehicle board(Mob m, Kind k) {
        Vehicle car = m.level().getEntitiesOfClass(Vehicle.class, m.getBoundingBox().inflate(RANGE), v -> fits(k, v.kind) && v.getPassengers().isEmpty())
                .stream().min(Comparator.comparingDouble(m::distanceToSqr)).orElse(null);
        return car != null && car.hire(m) ? car : null;
    }

    private static void warn(Vehicle car, Player p) {
        if (!car.kind.air() && RoadPath.nearest(car.level(), car.blockPosition(), 6) == null) Drogi.say(p, "§ePojazd stoi z dala od drogi. Postaw go na asfalcie, żeby mógł jeździć.");
    }

    /** Klik wozu: wsiada ktos z okolicy albo widac, co robi obecny. */
    static InteractionResult use(ItemStack badge, Vehicle v, Player p) {
        Kind k = ((PoliceBadgeItem) badge.getItem()).kind;
        if (!fits(k, v.kind)) Drogi.say(p, title(k) + " potrzebuje innego pojazdu: " + car(k) + ".");
        else if (v.mobDriver() != null) {
            Drogi.say(p, v.mobDriver().getName().getString() + ": " + v.status());
            warn(v, p);
        } else {
            Mob m = v.level().getEntitiesOfClass(Mob.class, v.getBoundingBox().inflate(RANGE), x -> isOfficer(x, k) && x.getVehicle() == null)
                    .stream().min(Comparator.comparingDouble(v::distanceToSqr)).orElse(null);
            if (m == null) Drogi.say(p, "W okolicy nie ma nikogo wolnego. Kliknij tym przedmiotem villagera, żeby go zatrudnić.");
            else if (v.hire(m)) {
                Drogi.say(p, "§a" + m.getName().getString() + " wsiada!");
                warn(v, p);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable(kind == Kind.FIRE_HELI ? "tooltip.drogi.helm_pilota" : kind == Kind.POLICE ? "tooltip.drogi.odznaka" : kind == Kind.FIRETRUCK ? "tooltip.drogi.helm_strazaka" : kind == Kind.MAIL ? "tooltip.drogi.torba_listonosza" : kind == Kind.BUS ? "tooltip.drogi.czapka_kierowcy" : "tooltip.drogi.torba_ratownika"));
    }
}
