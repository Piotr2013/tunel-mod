package pl.drogi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Przystanek: zbiera pasazerow, a autobus ich zabiera i wysadza. */
public class BusStopBlockEntity extends BlockEntity {
    static final int RANGE = 200;
    static final int TICKET = 2;
    /** Cel podrozy mieszkanca i liczba przystankow, po ktorych i tak wysiadzie. */
    private static final String TO = "drogi_autobus", LEFT = "drogi_autobus_ile";
    final Map<UUID, Integer> waiting = new HashMap<>();
    private int ticks;

    public BusStopBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.BUS_STOP_BE.get(), p, s);
    }

    /** Przystanek nazywa sie jak najblizszy szyld. */
    String title() {
        BoardBlockEntity b = Places.nearest(level, worldPosition, 24, BoardBlockEntity.class);
        return b == null || b.text.isBlank() ? "Kablowo " + Math.floorMod(worldPosition.getX() * 31 + worldPosition.getZ(), 90) : b.text;
    }

    void describe(Player p) {
        boolean bus = running();
        Drogi.say(p, "§2Przystanek: " + title() + ". §fCzeka osób: " + waiting.size() + (bus ? ". Autobus jest w drodze, bilet kosztuje " + TICKET + " zł."
                : ". §eNie jeździ tu żaden autobus. Postaw autobus na drodze i kliknij villagera czapką kierowcy autobusu."));
        if (others().isEmpty()) Drogi.say(p, "§ePostaw co najmniej jeszcze jeden przystanek, do " + RANGE + " bloków stąd.");
    }

    private boolean running() {
        return !level.getEntitiesOfClass(Vehicle.class, new AABB(worldPosition).inflate(RANGE), v -> v.kind == Kind.BUS && v.mobDriver() != null).isEmpty();
    }

    private List<BusStopBlockEntity> others() {
        List<BusStopBlockEntity> all = new ArrayList<>(Places.all(level, worldPosition, RANGE, BusStopBlockEntity.class));
        all.remove(this);
        return all;
    }

    void serverTick() {
        if (++ticks % 20 != 0) return;
        waiting.entrySet().removeIf(e -> {
            if (!(((ServerLevel) level).getEntity(e.getKey()) instanceof Villager v) || !v.isAlive() || v.isPassenger() || v.isSleeping() || e.getValue() <= 0) return true;
            e.setValue(e.getValue() - 20);
            if (v.distanceToSqr(worldPosition.getCenter()) > 9) v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(worldPosition, 0.6F, 2));
            return false;
        });
        if (ticks % 200 != 0 || waiting.size() >= 4 || level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 96, false) == null || !running()) return;
        List<Villager> near = level.getEntitiesOfClass(Villager.class, new AABB(worldPosition).inflate(24), v -> !v.isSleeping() && !v.isPassenger() && !v.isNoAi() && !waiting.containsKey(v.getUUID()));
        if (near.isEmpty()) return;
        Villager v = near.get(level.random.nextInt(near.size()));
        BlockPos to = wants(v);
        if (to != null) invite(v, to);
    }

    void invite(Villager v, BlockPos to) {
        v.getPersistentData().putLong(TO, to.asLong());
        v.getPersistentData().putInt(LEFT, 8);
        waiting.put(v.getUUID(), 3600);
    }

    /** Dziecko rano jedzie do szkoly, wieczorem kazdy wraca do domu, a w dzien jezdzi, gdzie chce. */
    @Nullable
    private BlockPos wants(Villager v) {
        List<BusStopBlockEntity> all = others();
        if (all.isEmpty()) return null;
        BlockPos goal = null;
        if (v.isBaby() && SchoolBlockEntity.hours(level)) {
            SchoolBlockEntity s = Places.nearest(level, worldPosition, RANGE, SchoolBlockEntity.class);
            if (s != null) goal = s.getBlockPos();
        } else if (level.getDayTime() % 24000 > 10500) {
            goal = v.getBrain().getMemory(MemoryModuleType.HOME).filter(h -> h.dimension() == level.dimension()).map(net.minecraft.core.GlobalPos::pos).orElse(null);
        }
        if (goal == null) return v.isBaby() && SchoolBlockEntity.hours(level) ? null : all.get(level.random.nextInt(all.size())).worldPosition;
        BlockPos best = worldPosition;
        for (BusStopBlockEntity b : all) if (b.worldPosition.distSqr(goal) < best.distSqr(goal)) best = b.worldPosition;
        return best.equals(worldPosition) ? null : best;
    }

    /** Autobus stoi na przystanku: najpierw wysiadaja, potem wsiadaja. */
    void serve(Vehicle bus) {
        String name = title();
        for (Entity e : List.copyOf(bus.getPassengers())) {
            if (e == bus.mobDriver()) continue;
            if (e instanceof Player p) {
                p.displayClientMessage(Component.literal("§2Przystanek: " + name + ". §fShift, żeby wysiąść"), true);
            } else if (e instanceof LivingEntity l) {
                CompoundTag t = l.getPersistentData();
                t.putInt(LEFT, t.getInt(LEFT) - 1);
                if (t.getLong(TO) != worldPosition.asLong() && t.getInt(LEFT) > 0) continue;
                l.stopRiding();
                Staff.placeAt(l, worldPosition);
                t.remove(TO);
                t.remove(LEFT);
            }
        }
        for (UUID id : List.copyOf(waiting.keySet())) {
            if (bus.getPassengers().size() >= bus.kind.seats) break;
            if (!(((ServerLevel) level).getEntity(id) instanceof Villager v) || v.distanceToSqr(worldPosition.getCenter()) > 196 || !v.startRiding(bus, true)) continue;
            v.setNoAi(true); // siedzi i nie probuje wysiasc
            waiting.remove(id);
            Money.stacks(TICKET).forEach(bus.trunk::addItem);
        }
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7F, 1.2F);
    }
}
