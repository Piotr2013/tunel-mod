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

/** Zatrudnia villagera w policji. Policjant sam wsiada do najblizszego wolnego radiowozu. */
public class PoliceBadgeItem extends Item {
    private static final String TAG = "drogi_policjant";
    private static final int RANGE = 32;
    private static final String[] NAMES = {"Marek", "Ewa", "Tomek", "Ania", "Krzysiek", "Magda", "Paweł", "Ola"};

    public PoliceBadgeItem(Properties p) {
        super(p);
    }

    static boolean isOfficer(Mob m) {
        return m.getPersistentData().getBoolean(TAG);
    }

    static void click(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof PoliceBadgeItem) || !LicenseItem.canDrive(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        Mob m = (Mob) e.getTarget();
        if (!isOfficer(m)) {
            hire(m);
            e.getItemStack().consume(1, e.getEntity());
        }
        Vehicle car = board(m);
        Drogi.say(e.getEntity(), "§a" + m.getName().getString() + (car == null ? " jest w policji! §fPostaw radiowóz do " + RANGE + " bloków stąd i kliknij go odznaką."
                : " jest w policji i wsiada do radiowozu!"));
        if (car != null) warn(car, e.getEntity());
    }

    static void hire(Mob m) {
        m.getPersistentData().putBoolean(TAG, true);
        m.setPersistenceRequired();
        m.setCustomName(Component.literal("Policjant " + NAMES[m.getRandom().nextInt(NAMES.length)]));
    }

    @Nullable
    static Vehicle board(Mob m) {
        Vehicle car = m.level().getEntitiesOfClass(Vehicle.class, m.getBoundingBox().inflate(RANGE), v -> v.kind == Kind.POLICE && v.getPassengers().isEmpty())
                .stream().min(Comparator.comparingDouble(m::distanceToSqr)).orElse(null);
        return car != null && car.hire(m) ? car : null;
    }

    private static void warn(Vehicle car, Player p) {
        if (RoadPath.nearest(car.level(), car.blockPosition(), 6) == null) Drogi.say(p, "§eRadiowóz stoi z dala od drogi. Postaw go na asfalcie, żeby mógł patrolować.");
    }

    /** Klik radiowozu odznaka: wsiada policjant z okolicy albo widac, co robi obecny. */
    static InteractionResult use(Vehicle v, Player p) {
        if (v.kind != Kind.POLICE) Drogi.say(p, "To nie jest radiowóz.");
        else if (v.mobDriver() != null) {
            Drogi.say(p, v.mobDriver().getName().getString() + ": " + v.status());
            warn(v, p);
        } else {
            Mob m = v.level().getEntitiesOfClass(Mob.class, v.getBoundingBox().inflate(RANGE), x -> isOfficer(x) && x.getVehicle() == null)
                    .stream().min(Comparator.comparingDouble(v::distanceToSqr)).orElse(null);
            if (m == null) Drogi.say(p, "W okolicy nie ma wolnego policjanta. Kliknij odznaką villagera, żeby go zatrudnić.");
            else if (v.hire(m)) {
                Drogi.say(p, "§a" + m.getName().getString() + " rusza na patrol!");
                warn(v, p);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.odznaka"));
    }
}
