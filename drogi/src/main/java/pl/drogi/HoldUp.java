package pl.drogi;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Trwajacy napad albo wyjacy alarm w miejscu innym niz skarbiec banku. */
final class HoldUp {
    static final int ALARM = 1200;
    private static final Map<Level, Map<BlockPos, HoldUp>> ALL = new WeakHashMap<>();
    @Nullable Player robber;
    private int time;
    int alarm = ALARM;

    @Nullable
    static HoldUp at(Level level, BlockPos p) {
        return ALL.getOrDefault(level, Map.of()).get(p);
    }

    /** Wlacza alarm w napadnietym miejscu. */
    static HoldUp ring(Level level, BlockPos p) {
        if (level.getBlockEntity(p) instanceof VaultBlockEntity v) {
            v.alarm = ALARM;
            return null;
        }
        HoldUp h = ALL.computeIfAbsent(level, x -> new HashMap<>()).computeIfAbsent(p.immutable(), x -> new HoldUp());
        h.alarm = ALARM;
        for (DeviceBlockEntity d : Places.all(level, p, DeviceBlockEntity.RANGE, DeviceBlockEntity.class)) {
            if (d.kind() == SecurityBlock.Kind.PANEL && d.alarm == 0) d.trigger("Napad na " + Targets.name(level.getBlockState(p)) + "!");
        }
        return h;
    }

    /** Klik bronia: gracz zaczyna napad. */
    static void click(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        BlockPos at = e.getPos();
        if (!Robbery.armed(p) || !Targets.is(e.getLevel().getBlockState(at)) || e.getLevel().getBlockState(at).is(Drogi.VAULT.get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!e.getLevel().isClientSide && e.getHand() == InteractionHand.MAIN_HAND) start(e.getLevel(), at, p);
    }

    static void start(Level level, BlockPos at, Player p) {
        if (at(level, at) != null) {
            Drogi.say(p, "§eAlarm już wyje!");
            return;
        }
        String what = Targets.name(level.getBlockState(at));
        if (Targets.cash(level, at) == 0) {
            Drogi.say(p, "§eTu nie ma teraz pieniędzy.");
            return;
        }
        Vehicle car = Robbery.blackCar(level, p);
        if (car == null) {
            Drogi.say(p, "§eNa napad przyjeżdża się czarnym autem. Przefarbuj auto czarnym barwnikiem i postaw blisko.");
            return;
        }
        HoldUp h = ring(level, at);
        h.robber = p;
        h.time = 0;
        Robbery.wanted(car, "napad na " + what);
        Robbery.alarm(level, at, p.getName().getString() + " napada na " + what + "!");
        Drogi.say(p, "§6Zabierasz pieniądze... §fStój tu z bronią 10 sekund.");
    }

    static void tick(ServerLevel level) {
        Map<BlockPos, HoldUp> all = ALL.get(level);
        if (all == null || all.isEmpty()) return;
        all.entrySet().removeIf(e -> e.getValue().step(level, e.getKey()));
    }

    private boolean step(ServerLevel level, BlockPos at) {
        if (!level.isLoaded(at) || !Targets.is(level.getBlockState(at))) return true;
        if (alarm % 10 == 0) level.playSound(null, at, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 3, alarm % 20 == 0 ? 0.7F : 1.1F);
        if (robber != null) rob(level, at);
        return --alarm <= 0;
    }

    private void rob(ServerLevel level, BlockPos at) {
        Player p = robber;
        if (!p.isAlive() || p.isRemoved() || !Robbery.armed(p) || p.distanceToSqr(at.getCenter()) > 36) {
            robber = null;
            Drogi.say(p, "§eNapad przerwany.");
            return;
        }
        if (++time < VaultBlockEntity.ROB_TICKS) return;
        robber = null;
        int n = Math.min(Robbery.MAX_LOOT, Targets.cash(level, at));
        Targets.take(level, at, n);
        Money.give(p, n);
        Vehicle car = Robbery.blackCar(level, p);
        if (car != null) {
            car.loot += n;
            Robbery.wanted(car, "napad na " + Targets.name(level.getBlockState(at)));
        }
        Drogi.say(p, "§6Masz " + n + " zł! §fUciekaj, zanim przyjedzie policja.");
    }
}
