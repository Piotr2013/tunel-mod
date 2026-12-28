package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Zasady policji: kogo lapie i ile kosztuje mandat. */
final class Police {
    static final int FINE = 5;
    private static final int RANGE = 64;
    private static final int MARGIN = 5;
    private static final int CHASE_TICKS = 1200;
    private static final String DEBT = "drogi_mandaty";

    /** Zglasza wykroczenie. Poscig zacznie sie, gdy w poblizu jest radiowoz. */
    static void report(Vehicle v, String crime) {
        if (v.wanted > 0) return;
        v.wanted = CHASE_TICKS;
        v.crime = crime;
    }

    @Nullable
    static Vehicle findSuspect(Vehicle police) {
        Vehicle best = null;
        for (Vehicle o : police.level().getEntitiesOfClass(Vehicle.class, police.getBoundingBox().inflate(RANGE, 24, RANGE), o -> o != police)) {
            if ((o.heist != 0 || o.racing()) && o.wanted > 0) return o; // zlodzieje maja pierwszenstwo
            if (o.kind.air() || !(o.getControllingPassenger() instanceof Player p)) continue;
            if (o.wanted <= 0 && o.kmh() > 30) {
                int limit = o.limit();
                if (o.kmh() > limit + MARGIN) report(o, "jazda " + o.kmh() + " km/h przy ograniczeniu do " + limit);
            }
            if (o.wanted > 0 && (best == null || o.distanceToSqr(police) < best.distanceToSqr(police))) best = o;
            if (best == o) Drogi.say(p, "§9Policja! §fZatrzymaj się: " + o.crime + ".");
        }
        return best;
    }

    static void siren(Vehicle police) {
        if (police.tickCount % 10 == 0) {
            police.level().playSound(null, police, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 1.5F, police.tickCount % 20 == 0 ? 1.0F : 1.4F);
        }
    }

    private static CompoundTag data(Player p) {
        CompoundTag all = p.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    static int debt(Player p) {
        return data(p).getInt(DEBT);
    }

    static void fine(Vehicle v) {
        v.wanted = 0;
        if (v.heist != 0) {
            Robbery.arrest(v);
            return;
        }
        if (v.racing()) {
            Race.arrest(v);
            return;
        }
        if (!(v.getControllingPassenger() instanceof Player p)) {
            escaped(v); // kierowca uciekl pieszo
            return;
        }
        v.culprit = null;
        if (v.loot > 0) Robbery.punish(v, p);
        if (!Court.offer(p, v.crime, FINE)) charge(p, FINE, "Mandat", v.crime);
    }

    /** Pobiera kare razem z dawnym dlugiem. Czego brakuje, zostaje jako dlug. */
    static void charge(Player p, int sum, String title, String crime) {
        int due = sum + debt(p);
        int paid = p.hasInfiniteMaterials() ? due : Math.min(due, Money.count(p.getInventory()));
        Money.pay(p, paid);
        data(p).putInt(DEBT, due - paid);
        Drogi.say(p, "§9" + title + ": " + due + " zł§f za: " + crime + "."
                + (paid < due ? " §cBrakuje " + (due - paid) + " zł, policja doliczy je następnym razem." : " Zapłacono."));
    }

    /** Ucieczka nic nie daje: przychodzi wezwanie do sadu, a bez sadu mandat czeka podwojony. */
    static void escaped(Vehicle v) {
        Player p = v.getControllingPassenger() instanceof Player d ? d : v.culprit == null ? null : v.level().getPlayerByUUID(v.culprit);
        v.culprit = null;
        if (p != null) {
            if (Court.summon(p, v.crime, v.loot > 0 ? 50 : FINE * 2)) return;
            data(p).putInt(DEBT, debt(p) + FINE * 2);
            Drogi.say(p, "§9Policja zapisała Twoje numery. §fPrzy następnym zatrzymaniu zapłacisz podwójnie.");
        }
    }

    private Police() {}
}
