package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Napady: zawsze czarnym autem i z bronia. Miejsca do napadu opisuje klasa Targets. */
final class Robbery {
    static final int BLACK = 0x101014;
    static final int MAX_LOOT = 500;
    private static final int STATION_RANGE = 128;
    private static final int CAR_RANGE = 24;

    /** Sprawdzane co sekunde, czyli srednio jeden napad na 6 minut. */
    static final int CHANCE = 360;

    static void tick(ServerLevel level) {
        if (level.players().isEmpty() || level.random.nextInt(CHANCE) != 0) return;
        Player p = level.players().get(level.random.nextInt(level.players().size()));
        if (!p.isSpectator()) attack(level, p.blockPosition());
    }

    /** Losuje cel w okolicy i wysyla zlodziei. Zwraca, co napadli, albo null. */
    @Nullable
    static String attack(ServerLevel level, BlockPos near) {
        if (!level.getEntitiesOfClass(Vehicle.class, new net.minecraft.world.phys.AABB(near).inflate(160), v -> v.heist != 0).isEmpty()) return null;
        java.util.List<BlockPos> all = Targets.around(level, near);
        while (!all.isEmpty()) {
            BlockPos at = all.remove(level.random.nextInt(all.size()));
            if (random(level, at)) return Targets.name(level.getBlockState(at));
        }
        return null;
    }

    static void register(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> d) {
        d.register(net.minecraft.commands.Commands.literal("napad").requires(s -> s.hasPermission(2)).executes(c -> {
            String what = attack(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(what == null
                    ? "[Drogi] Nie ma kogo napaść: potrzebne miejsce z pieniędzmi do 96 bloków i droga do niego." : "[Drogi] Złodzieje jadą na " + what + "."), false);
            return what == null ? 0 : 1;
        }));
    }

    static boolean black(Vehicle v) {
        int c = v.color();
        return v.kind == Kind.CAR && (c >> 16 & 255) < 45 && (c >> 8 & 255) < 45 && (c & 255) < 45;
    }

    static boolean armed(LivingEntity e) {
        return e.getMainHandItem().getItem() instanceof GunItem;
    }

    @Nullable
    static Vehicle blackCar(Level level, Entity near) {
        for (Vehicle v : level.getEntitiesOfClass(Vehicle.class, near.getBoundingBox().inflate(CAR_RANGE))) if (black(v) && v.heist == 0) return v;
        return null;
    }

    /** Szuka drogi z dala od banku i wysyla stamtad zlodziei. */
    static boolean random(ServerLevel level, BlockPos vault) {
        for (int i = 0; i < 8; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            int r = 28 + level.random.nextInt(24);
            BlockPos at = vault.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
            BlockPos road = level.isLoaded(at) ? RoadPath.nearest(level, at, 5) : null;
            if (road == null || RoadPath.find(level, road.above(), vault, 10) == null) continue;
            Vehicle van = null;
            if (level.getBlockEntity(vault) instanceof VaultBlockEntity || level.getBlockEntity(vault) instanceof PressBlockEntity) for (Vehicle v : level.getEntitiesOfClass(Vehicle.class, new net.minecraft.world.phys.AABB(vault).inflate(64))) {
                if (v.kind == Kind.VAN && v.cash > 0 && v.mobDriver() != null) van = v;
            }
            start(level, vault, road.above(), van);
            return true;
        }
        return false;
    }

    static Vehicle start(ServerLevel level, BlockPos vault, BlockPos from, @Nullable Vehicle van) {
        Vehicle car = Drogi.CAR.get().create(level);
        car.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5, 0, 0);
        car.setColor(BLACK);
        level.addFreshEntity(car);
        for (int i = 0; i < 2; i++) {
            Staff t = Drogi.STAFF.get().create(level);
            t.moveTo(car.position());
            t.become(Staff.Role.THIEF, vault);
            level.addFreshEntity(t);
            t.startRiding(car, true);
            t.setNoAi(true);
        }
        car.vault = vault;
        car.prey = van;
        car.heist = 1;
        return car;
    }

    static void alarm(Level level, BlockPos at, String what) {
        News.add(level, what);
        for (Player p : level.players()) if (p.blockPosition().closerThan(at, 96)) Drogi.say(p, "§c§lALARM! §r§f" + what);
    }

    static void wanted(Vehicle car, String crime) {
        car.wanted = 1800;
        car.crime = crime;
    }

    /** Gracz strzela w auto: furgonetke z gotowka mozna tak zatrzymac. */
    static void shotAt(Vehicle v, Player p) {
        v.slow = 60;
        if (v.kind != Kind.VAN || v.cash == 0) return;
        Vehicle car = blackCar(v.level(), p);
        if (car == null) {
            Drogi.say(p, "§eNapad robi się czarnym autem. Postaw je do " + CAR_RANGE + " bloków stąd.");
            return;
        }
        if (v.hits++ == 0) alarm(v.level(), v.blockPosition(), "Ktoś napada na furgonetkę bankową!");
        wanted(car, "napad na furgonetkę");
        if (v.hits < 6) return;
        v.hits = 0;
        car.loot += v.cash;
        Money.stacks(v.cash).forEach(s -> Block.popResource(v.level(), v.blockPosition().above(), s));
        Drogi.say(p, "§6Z furgonetki wypadło " + v.cash + " zł! §fUciekaj czarnym autem.");
        v.cash = 0;
    }

    /** Policja dogonila zlodziei: pieniadze wracaja do skarbca, a oni ida do celi. */
    static void arrest(Vehicle car) {
        alarm(car.level(), car.blockPosition(), "§aPolicja złapała złodziei! Odzyskano " + car.cash + " zł.");
        if (car.vault != null) {
            Targets.take(car.level(), car.vault, -car.cash);
            if (car.level().getBlockEntity(car.vault) instanceof VaultBlockEntity v) v.alarm = 0;
            else if (HoldUp.at(car.level(), car.vault) instanceof HoldUp h) h.alarm = 1;
        } else BankData.get(car.level()).store(car.cash);
        car.cash = 0;
        for (Entity e : java.util.List.copyOf(car.getPassengers())) if (e instanceof Staff s) jail(s);
        if (car.accomplice != null && car.accomplice.isAlive()) jail(car.accomplice);
        car.heist = 0;
        car.discard();
    }

    static void vanish(Vehicle car) {
        car.cash = 0;
        for (Entity e : java.util.List.copyOf(car.getPassengers())) if (e instanceof Staff) e.discard();
        if (car.accomplice != null) car.accomplice.discard();
        car.discard();
    }

    static void jail(Staff s) {
        s.stopRiding();
        s.setNoAi(false);
        s.setHealth(s.getMaxHealth());
        StationBlockEntity cell = Places.nearest(s.level(), s.blockPosition(), STATION_RANGE, StationBlockEntity.class);
        if (cell == null) {
            s.discard(); // bez komisariatu zabieraja go gdzie indziej
            return;
        }
        s.become(Staff.Role.JAILED, cell.getBlockPos());
        Staff.placeAt(s, cell.getBlockPos());
    }

    /** Zlapany gracz oddaje lup, placi i laduje na komisariacie. */
    static void punish(Vehicle car, Player p) {
        int back = Math.min(car.loot, Money.count(p.getInventory()));
        if (back > 0 && !p.hasInfiniteMaterials()) Money.pay(p, back);
        BlockPos at = car.blockPosition();
        VaultBlockEntity v = Places.nearest(car.level(), at, STATION_RANGE, VaultBlockEntity.class);
        if (v != null) v.add(back);
        else BankData.get(car.level()).store(back);
        car.loot = 0;
        StationBlockEntity cell = Places.nearest(car.level(), at, STATION_RANGE, StationBlockEntity.class);
        if (cell != null) {
            p.stopRiding();
            Staff.placeAt(p, cell.getBlockPos());
        }
        Drogi.say(p, "§9Aresztowanie za " + car.crime + "! §fPolicja zabrała " + back + " zł łupu.");
    }

    static Vec3 center(BlockPos p) {
        return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
    }

    private Robbery() {}
}
