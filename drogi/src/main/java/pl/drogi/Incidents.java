package pl.drogi;

import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Losowe akcje: pozary i wypadki. Dzieja sie tylko tam, gdzie stoi remiza albo szpital i ktos jest w poblizu. */
final class Incidents {
    static final int RANGE = 128;
    private static final int AREA = 56;
    private static final Map<Level, Set<BlockPos>> FIRES = new WeakHashMap<>();

    static Set<BlockPos> fires(Level level) {
        return FIRES.computeIfAbsent(level, l -> new HashSet<>());
    }

    static boolean burning(Level level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockState(p).is(Drogi.BLAZE.get());
    }

    @Nullable
    static BlockPos nearestFire(Level level, BlockPos at, int range) {
        BlockPos best = null;
        for (BlockPos p : List.copyOf(fires(level))) {
            if (level.isLoaded(p) && !burning(level, p)) fires(level).remove(p);
            else if (p.closerThan(at, range) && (best == null || p.distSqr(at) < best.distSqr(at))) best = p;
        }
        return best;
    }

    @Nullable
    static Staff nearestCasualty(Level level, BlockPos at, int range) {
        Staff best = null;
        for (Staff s : level.getEntitiesOfClass(Staff.class, new AABB(at).inflate(range), s -> s.role() == Staff.Role.INJURED && !s.isPassenger())) {
            if (best == null || s.blockPosition().distSqr(at) < best.blockPosition().distSqr(at)) best = s;
        }
        return best;
    }

    // ---- losowanie ----

    private static boolean floor(Level level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockState(p).isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
    }

    /** Pozar w budynku miejskim albo na ulicy, zawsze w zasiegu drogi. */
    @Nullable
    static BlockPos randomFire(ServerLevel level, BlockPos base) {
        var r = level.random;
        List<BlockEntity> buildings = new ArrayList<>();
        for (BlockEntity be : Places.all(level, base, AREA, BlockEntity.class)) {
            if (be instanceof ShopBlockEntity || be instanceof BoardBlockEntity || be instanceof PressBlockEntity || be instanceof VaultBlockEntity) buildings.add(be);
        }
        for (int i = 0; i < 12; i++) {
            BlockPos at = i % 2 == 0 && !buildings.isEmpty() ? buildings.get(r.nextInt(buildings.size())).getBlockPos()
                    : base.offset(r.nextInt(AREA * 2) - AREA, 0, r.nextInt(AREA * 2) - AREA);
            BlockPos road = RoadPath.nearest(level, at, 12);
            if (road == null || road.closerThan(base, 14)) continue;
            BlockPos place = i % 2 == 0 && !buildings.isEmpty() ? at : road.above();
            if (startFire(level, place, 5 + r.nextInt(6)) > 2) return place;
        }
        return null;
    }

    static int startFire(ServerLevel level, BlockPos at, int size) {
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -2, -4), at.offset(4, 2, 4))) if (floor(level, p)) spots.add(p.immutable());
        java.util.Map<BlockPos, Double> order = new java.util.HashMap<>(); // losowane raz, inaczej sortowanie potrafi rzucic wyjatek
        for (BlockPos p : spots) order.put(p, p.distSqr(at) + level.random.nextInt(8));
        spots.sort(java.util.Comparator.comparingDouble(order::get));
        int n = 0;
        for (BlockPos p : spots) {
            if (n >= size) break;
            level.setBlock(p, Drogi.BLAZE.get().defaultBlockState(), 3);
            n++;
        }
        return n;
    }

    /** Potracony pieszy przy ulicy. */
    @Nullable
    static Staff randomAccident(ServerLevel level, BlockPos base) {
        var r = level.random;
        for (int i = 0; i < 12; i++) {
            BlockPos at = base.offset(r.nextInt(AREA * 2) - AREA, 0, r.nextInt(AREA * 2) - AREA);
            BlockPos road = RoadPath.nearest(level, at, 6);
            if (road == null || road.closerThan(base, 14)) continue;
            BlockPos side = null;
            for (BlockPos p : BlockPos.betweenClosed(road.offset(-4, 0, -4), road.offset(4, 2, 4))) {
                if (floor(level, p) && !RoadPath.isRoad(level, p.below()) && (side == null || p.distSqr(road) < side.distSqr(road))) side = p.immutable();
            }
            return casualty(level, side != null ? side : road.above(), null);
        }
        return null;
    }

    static Staff casualty(ServerLevel level, BlockPos at, @Nullable Villager who) {
        Staff s = Drogi.STAFF.get().create(level);
        Vec3 pos = who != null ? who.position() : at.getBottomCenter();
        s.moveTo(pos.x, pos.y, pos.z, level.random.nextInt(360), 0);
        s.become(Staff.Role.INJURED, at);
        if (who != null) { // po leczeniu wraca ten sam mieszkaniec, z zawodem i handlem
            CompoundTag t = new CompoundTag();
            who.saveWithoutId(t);
            s.before = t;
            who.releasePoi(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME);
            who.releasePoi(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE);
            who.releasePoi(net.minecraft.world.entity.ai.memory.MemoryModuleType.MEETING_POINT);
            who.discard();
        }
        level.addFreshEntity(s);
        return s;
    }

    /** Gracz potracil mieszkanca autem. */
    static void hit(Villager v, Vehicle car, Player driver) {
        ServerLevel level = (ServerLevel) v.level();
        casualty(level, v.blockPosition(), v);
        level.playSound(null, car, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1, 0.7F);
        car.speed *= 0.4;
        Police.report(car, "potrącenie pieszego");
        call(level, v.blockPosition(), "Potrącony pieszy! Potrzebna karetka", driver);
    }

    static void call(Level level, BlockPos at, String what, @Nullable Player also) {
        for (Player p : level.players()) {
            if (p == also || p.blockPosition().closerThan(at, 128)) Drogi.say(p, "§c§lWEZWANIE! §r§f" + what + " (X " + at.getX() + ", Z " + at.getZ() + ").");
        }
        level.playSound(null, at, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 4, 0.8F);
    }

    // ---- gaszenie i leczenie ----

    static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions what) {
        Vec3 d = to.subtract(from);
        int n = (int) (d.length() * 3) + 1;
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n;
            level.sendParticles(what, from.x + d.x * k, from.y + d.y * k + Math.sin(k * Math.PI) * d.length() * 0.12, from.z + d.z * k, 1, 0.08, 0.08, 0.08, 0);
        }
    }

    static void extinguish(ServerLevel level, BlockPos p) {
        level.removeBlock(p, false);
        level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.2F);
    }

    /** Lozko w szpitalu, a gdy wszystkie sa zajete, miejsce obok recepcji. */
    static void admit(Staff s, BlockPos hospital) {
        Level level = s.level();
        s.stopRiding();
        s.become(Staff.Role.PATIENT, hospital);
        s.setNoAi(true);
        for (BlockPos p : BlockPos.betweenClosed(hospital.offset(-12, -2, -12), hospital.offset(12, 2, 12))) {
            BlockState b = level.getBlockState(p);
            if (!(b.getBlock() instanceof BedBlock) || b.getValue(BedBlock.PART) != BedPart.HEAD || b.getValue(BedBlock.OCCUPIED)) continue;
            s.startSleeping(p.immutable());
            return;
        }
        Staff.placeAt(s, hospital);
    }

    static void release(Staff s, @Nullable BlockPos door) {
        ServerLevel level = (ServerLevel) s.level();
        if (s.isSleeping()) s.stopSleeping();
        s.stopRiding();
        if (s.before != null) {
            Villager v = EntityType.VILLAGER.create(level);
            v.load(s.before);
            v.setUUID(java.util.UUID.randomUUID());
            v.setHealth(v.getMaxHealth());
            v.moveTo(s.position());
            if (door != null) Staff.placeAt(v, door);
            level.addFreshEntity(v);
        }
        level.sendParticles(ParticleTypes.HEART, s.getX(), s.getY() + 0.8, s.getZ(), 6, 0.4, 0.4, 0.4, 0);
        s.discard();
    }

    // ---- komenda ----

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("akcja").requires(s -> s.hasPermission(2))
                .then(Commands.literal("pozar").executes(c -> trigger(c.getSource(), true)))
                .then(Commands.literal("wypadek").executes(c -> trigger(c.getSource(), false))));
    }

    private static int trigger(CommandSourceStack s, boolean fire) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Player p = s.getPlayerOrException();
        if (!begin(s.getLevel(), p.blockPosition(), fire)) {
            Drogi.say(p, "§eNie ma tu gdzie zrobić akcji. W pobliżu musi być droga, co najmniej 14 bloków od Ciebie.");
            return 0;
        }
        return 1;
    }

    static boolean begin(ServerLevel level, BlockPos base, boolean fire) {
        if (fire) {
            BlockPos at = randomFire(level, base);
            if (at != null) call(level, at, "Pożar! Straż pożarna potrzebna", null);
            return at != null;
        }
        Entity e = randomAccident(level, base);
        if (e != null) call(level, e.blockPosition(), "Wypadek na ulicy! Potrzebna karetka", null);
        return e != null;
    }

    private Incidents() {}
}
