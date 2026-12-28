package pl.drogi;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Nielegalny wyscig uliczny. Policja sciga wszystkich, ktorzy w nim jada. */
final class Race {
    static final int STAKE = 10;
    static final String CRIME = "nielegalny wyścig uliczny";
    private static final int MIN_LENGTH = 40, JOIN = 200, LIMIT = 2400;
    private static final int[] PAINT = {0xE8E8EC, 0xF07A1C, 0x7A3E9D, 0x18B0C8, 0xD8283C, 0xF2D030};
    private static final Map<ServerLevel, List<Race>> ALL = new WeakHashMap<>();

    static final class Racer {
        final Vehicle car;
        @Nullable final Player player;
        int place;
        boolean out;
        private int away;

        Racer(Vehicle car, @Nullable Player player) {
            this.car = car;
            this.player = player;
        }

        boolean done() {
            return out || place > 0;
        }
    }

    final ServerLevel level;
    final BlockPos start, finish;
    final List<Racer> racers = new ArrayList<>();
    int countdown;
    private final int length;
    private int time;
    private int places;
    private int closing;
    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("Nielegalny wyścig"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    private Race(ServerLevel level, BlockPos start, BlockPos finish, int length, int countdown) {
        this.level = level;
        this.start = start;
        this.finish = finish;
        this.length = length;
        this.countdown = countdown;
    }

    /** Najdluzsza z kilku wylosowanych tras albo null, gdy droga jest za krotka. */
    @Nullable
    private static List<BlockPos> track(ServerLevel level, BlockPos from) {
        List<BlockPos> best = null;
        for (int i = 0; i < 6 && (best == null || best.size() < 90); i++) {
            BlockPos to = RoadPath.far(level, from, level.random);
            List<BlockPos> p = to == null ? null : RoadPath.find(level, from, to, 5, false);
            if (p != null && p.size() >= MIN_LENGTH && (best == null || p.size() > best.size())) best = p;
        }
        return best;
    }

    static Race begin(ServerLevel level, List<BlockPos> track, int npcs, int countdown) {
        Race r = new Race(level, track.getFirst(), track.getLast(), track.size(), countdown);
        BlockPos a = track.getFirst(), b = track.get(Math.min(6, track.size() - 1));
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        for (int i = 1; i <= npcs; i++) {
            BlockPos behind = RoadPath.nearest(level, BlockPos.containing(a.getX() - dx / len * 6 * i, a.getY(), a.getZ() - dz / len * 6 * i), 2);
            BlockPos at = behind != null ? behind.above() : track.get(Math.min(6 * i, track.size() - 1)); // za startem nie ma drogi, to staja przed nim
            Vehicle car = Drogi.SPORT.get().create(level);
            car.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
            car.setColor(PAINT[level.random.nextInt(PAINT.length)]);
            level.addFreshEntity(car);
            Staff s = Drogi.STAFF.get().create(level);
            s.moveTo(car.position());
            s.become(Staff.Role.RACER, at);
            level.addFreshEntity(s);
            s.startRiding(car, true);
            s.setNoAi(true);
            car.race = r;
            r.racers.add(new Racer(car, null));
        }
        ALL.computeIfAbsent(level, k -> new ArrayList<>()).add(r);
        return r;
    }

    /** Gracz macha flaga w aucie: zaczyna wyscig albo dolacza do tego, ktory zaraz ruszy. */
    static void wave(Player p) {
        if (!(p.level() instanceof ServerLevel level)) return;
        if (!(p.getVehicle() instanceof Vehicle car) || car.getControllingPassenger() != p) {
            Drogi.say(p, "§eNajpierw wsiądź za kierownicę auta i stań na drodze.");
            return;
        }
        if (car.race != null) {
            Drogi.say(p, "§eJuż się ścigasz!");
            return;
        }
        for (Race r : ALL.getOrDefault(level, List.of())) if (r.countdown > 0 && r.start.closerThan(car.blockPosition(), 32)) {
            r.join(car, p);
            return;
        }
        List<BlockPos> track = track(level, car.blockPosition());
        if (track == null) {
            Drogi.say(p, "§eTa droga jest za krótka. Potrzeba co najmniej " + MIN_LENGTH + " bloków asfaltu.");
            return;
        }
        if (!p.hasInfiniteMaterials() && Money.count(p.getInventory()) < STAKE) {
            Drogi.say(p, "§cStawka to " + STAKE + " zł.");
            return;
        }
        Race r = begin(level, track, 2, JOIN);
        r.join(car, p);
        Payroll.near(level, r.start, "§cNielegalny wyścig za 10 sekund! §fMożna dołączyć: wsiądź do auta w pobliżu i pomachaj flagą.");
    }

    boolean join(Vehicle car, Player p) {
        if (!Money.pay(p, STAKE)) {
            Drogi.say(p, "§cStawka to " + STAKE + " zł.");
            return false;
        }
        car.race = this;
        racers.add(new Racer(car, p));
        if (p instanceof ServerPlayer s) bar.addPlayer(s);
        Drogi.say(p, "§6Wyścig! §fStawka: " + STAKE + " zł, meta: " + finish.getX() + ", " + finish.getZ() + " (" + length + " m). Szukaj słupa iskier. Uważaj na policję!");
        return true;
    }

    int pot() {
        return STAKE * racers.size();
    }

    static void tick(ServerLevel level) {
        List<Race> all = ALL.get(level);
        if (all != null) all.removeIf(Race::step);
        if (level.getGameTime() % 20 != 0 || level.players().isEmpty()) return;
        long t = level.getDayTime() % 24000;
        if (t < 13000 || t > 23000 || all != null && !all.isEmpty() || level.random.nextInt(600) != 0) return; // w nocy srednio co 10 minut
        night(level, level.players().get(level.random.nextInt(level.players().size())).blockPosition());
    }

    static boolean night(ServerLevel level, BlockPos near) {
        for (int i = 0; i < 6; i++) {
            BlockPos p = near.offset(level.random.nextInt(81) - 40, 0, level.random.nextInt(81) - 40);
            BlockPos road = level.isLoaded(p) ? RoadPath.nearest(level, p, 5) : null;
            List<BlockPos> track = road == null ? null : track(level, road.above());
            if (track == null) continue;
            begin(level, track, 3, 100);
            Robbery.alarm(level, near, "Ryk silników! Ktoś urządza nielegalny wyścig uliczny.");
            return true;
        }
        return false;
    }

    /** true = wyscig sie skonczyl. */
    private boolean step() {
        if (countdown > 0) {
            countdown--;
            if (countdown == 60 || countdown == 40 || countdown == 20) tell("§e" + countdown / 20 + "...", 0.8F);
            if (countdown > 0) return false;
            tell("§a§lSTART!", 1.6F);
            for (Racer r : racers) Police.report(r.car, CRIME);
        }
        time++;
        for (Racer r : racers) {
            if (r.done()) continue;
            boolean gone = r.car.isRemoved() || r.player != null && r.car.getControllingPassenger() != r.player;
            if (gone && (r.player == null || ++r.away > 200)) {
                r.out = true;
                if (r.player != null) Drogi.say(r.player, "§cWypadasz z wyścigu.");
            } else if (!gone) {
                r.away = 0;
                if (r.player != null && finish.distToCenterSqr(r.car.position()) < 36) arrived(r.car);
            }
        }
        if (time % 5 == 0) show();
        boolean players = racers.stream().anyMatch(r -> r.player != null);
        boolean over = time > LIMIT || racers.stream().allMatch(Racer::done) || players && racers.stream().allMatch(r -> r.player == null || r.done());
        if (!over || ++closing < 60) return false;
        for (Racer r : racers) {
            r.car.race = null;
            if (r.player == null && !r.car.isRemoved()) Robbery.vanish(r.car);
        }
        bar.removeAllPlayers();
        return true;
    }

    private void tell(String text, float pitch) {
        level.playSound(null, start, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 2, pitch);
        for (Racer r : racers) if (r.player != null) Drogi.say(r.player, text);
    }

    private void show() {
        for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(finish, 160)) {
            for (int y = 0; y < 14; y += 2) level.sendParticles(p, ParticleTypes.END_ROD, true, finish.getX() + 0.5, finish.getY() + y, finish.getZ() + 0.5, 1, 0.1, 0.5, 0.1, 0);
        }
        Racer me = racers.stream().filter(r -> r.player != null && !r.done()).findFirst().orElse(null);
        if (me == null) return;
        double d = Math.sqrt(finish.distToCenterSqr(me.car.position()));
        long ahead = racers.stream().filter(r -> r != me && !r.out && (r.place > 0 || finish.distToCenterSqr(r.car.position()) < d * d)).count();
        bar.setName(Component.literal("Meta: " + (int) d + " m, miejsce " + (ahead + 1) + " z " + racers.size()));
        bar.setProgress((float) Mth.clamp(1 - d / Math.max(1, Math.sqrt(start.distSqr(finish))), 0, 1));
    }

    void arrived(Vehicle car) {
        Racer r = racers.stream().filter(x -> x.car == car).findFirst().orElse(null);
        if (r == null || r.done()) return;
        r.place = ++places;
        if (r.player == null) {
            if (r.place == 1) Payroll.near(level, finish, "§eUliczny rajdowiec pierwszy na mecie!");
            return;
        }
        if (r.place == 1) {
            Money.give(r.player, pot());
            News.add(level, "Nielegalny wyścig wygrywa " + r.player.getName().getString() + "! Policja jest wściekła.");
            Drogi.say(r.player, "§6§lWYGRANA! §r§fZgarniasz " + pot() + " zł. Teraz uciekaj przed policją!");
        } else Drogi.say(r.player, "§eMiejsce " + r.place + ". §fTym razem bez nagrody.");
        level.playSound(null, finish, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1, 1);
    }

    /** Rajdowiec nie ma jak dojechac. */
    void lost(Vehicle car) {
        for (Racer r : racers) if (r.car == car) r.out = true;
    }

    /** Policja zatrzymala rajdowca: kierowca idzie do celi, auto przepada. */
    static void arrest(Vehicle car) {
        Payroll.near(car.level(), car.blockPosition(), "§9Policja zatrzymała ulicznego rajdowca!");
        News.add(car.level(), "Policja zatrzymała ulicznego rajdowca. Auto przepadło.");
        for (Entity e : List.copyOf(car.getPassengers())) if (e instanceof Staff s) Robbery.jail(s);
        car.discard();
    }

    static void register(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> d) {
        d.register(net.minecraft.commands.Commands.literal("wyscig").requires(s -> s.hasPermission(2)).executes(c -> {
            boolean ok = night(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
            c.getSource().sendSuccess(() -> Component.literal(ok ? "[Drogi] Rajdowcy grzeją silniki." : "[Drogi] W pobliżu nie ma drogi o długości " + MIN_LENGTH + " bloków."), false);
            return ok ? 1 : 0;
        }));
    }
}
