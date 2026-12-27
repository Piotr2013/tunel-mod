package pl.drogi;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Villager za kierownica: trasa po przystankach, a w radiowozie patrol i poscig. */
final class DriverAI {
    private static final int COURIER_RANGE = 96;
    private static final int FACTORY = 16;
    static final int MIN_LOAD = 100;
    private static final int MAX_LOAD = 1000;
    private final Vehicle v;
    @Nullable private List<BlockPos> path;
    private int at;
    private int wait;
    private int still;
    private int blocked;
    private Vec3 lastPos = Vec3.ZERO;
    @Nullable private Vehicle suspect;
    private int caught;
    @Nullable private BlockPos station;
    @Nullable private BlockPos lastToll;
    private int noStation;
    @Nullable private BlockPos goal;
    String status = "Czeka na trasę";

    DriverAI(Vehicle v) {
        this.v = v;
    }

    void tick() {
        if (lastToll != null && !lastToll.closerThan(v.blockPosition(), 14)) lastToll = null;
        if (v.heist != 0) {
            heist();
            return;
        }
        if (v.kind == Kind.POLICE && chase()) return;
        if (wait > 0) {
            wait--;
            brake();
            return;
        }
        if (v.kind == Kind.VAN) courier();
        else if (!v.route.isEmpty()) deliver();
        else if (v.civil && v.garage != null) toGarage();
        else if (v.kind == Kind.POLICE || v.civil) patrol();
        else brake();
    }

    private void brake() {
        v.speed = Math.max(0, v.speed - 0.08);
    }

    private void setPath(@Nullable List<BlockPos> p) {
        path = p;
        at = 0;
        still = 0;
    }

    private void deliver() {
        v.stop = Math.floorMod(v.stop, v.route.size());
        BlockPos stop = v.route.get(v.stop);
        if (v.unpaid) {
            status = "Czeka na wypłatę";
            brake();
            if (v.tickCount % 20 == 0 && Payroll.settle(v, stop)) nextStop();
            return;
        }
        if (station == null && v.fuel() < v.tank() * 0.35 && v.tickCount >= noStation) {
            station = FuelBlock.nearest(v.level(), v.blockPosition());
            noStation = v.tickCount + 600;
            if (station != null) path = null;
            else if (v.fuel() < v.tank() * 0.15) {
                Payroll.near(v.level(), v.blockPosition(), "§eKierowcy kończy się paliwo, a w pobliżu nie ma dystrybutora!");
                noStation = v.tickCount + 1200;
            }
        }
        if (path == null) {
            setPath(RoadPath.find(v.level(), v.blockPosition(), station != null ? station : stop));
            if (path == null) {
                status = station != null ? "Nie ma drogi do dystrybutora" : "Nie ma drogi do przystanku " + stop.toShortString();
                station = null;
                wait = 100; // brak drogi albo mapa nie jest wczytana
                return;
            }
        }
        status = station != null ? "Jedzie zatankować" : "Jedzie na przystanek " + (v.stop + 1);
        if (!follow(v.fuel() == 0 ? 0.08 : v.maxSpeed() * 0.6)) return;
        path = null;
        wait = 40;
        if (station != null) {
            FuelBlock.fillOnBill(v);
            station = null;
            return;
        }
        StopBlock.transfer(v.level(), stop, v.trunk);
        BlockState s = v.level().getBlockState(stop);
        if (s.getBlock() instanceof StopBlock && s.getValue(StopBlock.UNLOAD)) v.unpaid = true;
        else nextStop();
    }

    /** Ile gotowki czeka razem we wszystkich prasach jednej fabryki. */
    private int ready(BlockPos press) {
        return Places.all(v.level(), press, FACTORY, PressBlockEntity.class).stream().mapToInt(x -> x.printed).sum();
    }

    /** Furgonetka: z fabryki pieniedzy do skarbca i z powrotem. */
    private void courier() {
        boolean loaded = v.cash > 0;
        if (path == null) {
            goal = null;
            List<BlockPos> options = new java.util.ArrayList<>();
            if (loaded) Places.all(v.level(), v.blockPosition(), COURIER_RANGE, VaultBlockEntity.class).forEach(x -> options.add(x.getBlockPos()));
            else {
                // najpierw fabryki, w ktorych czeka juz gotowka na caly kurs
                List<PressBlockEntity> all = Places.all(v.level(), v.blockPosition(), COURIER_RANGE, PressBlockEntity.class);
                all.stream().filter(x -> ready(x.getBlockPos()) >= MIN_LOAD).forEach(x -> options.add(x.getBlockPos()));
                all.stream().filter(x -> !options.contains(x.getBlockPos())).forEach(x -> options.add(x.getBlockPos()));
            }
            if (options.isEmpty()) {
                status = loaded ? "Nie widzi skarbca w promieniu " + COURIER_RANGE + " bloków" : "Nie widzi fabryki pieniędzy w promieniu " + COURIER_RANGE + " bloków";
                wait = 100;
                return;
            }
            for (int i = 0; i < Math.min(5, options.size()) && path == null; i++) {
                goal = options.get(i);
                setPath(RoadPath.find(v.level(), v.blockPosition(), goal, 10));
            }
            if (path == null) {
                status = RoadPath.nearest(v.level(), v.blockPosition(), 6) == null ? "Furgonetka stoi za daleko od drogi"
                        : "Nie ma drogi do " + (loaded ? "skarbca" : "fabryki") + ". Droga musi dochodzić do 10 bloków od niej i nie może mieć przerw";
                wait = 100;
                return;
            }
        }
        status = loaded ? "Wiezie " + v.cash + " zł do banku" : "Jedzie po pieniądze do fabryki";
        if (!follow(v.maxSpeed() * 0.7)) return;
        if (loaded && v.level().getBlockEntity(goal) instanceof VaultBlockEntity vault) {
            vault.add(Math.max(0, v.cash - Wages.COURIER)); // konwojent bierze swoje
            v.cash = 0;
            path = null;
            wait = 100;
        } else if (!loaded && v.level().getBlockEntity(goal) instanceof PressBlockEntity) {
            if (ready(goal) < MIN_LOAD) {
                status = "Czeka pod fabryką. Gotowe jest " + ready(goal) + " zł z " + MIN_LOAD + ". Sprawdź papier i drukarzy";
                wait = 40;
                BlockPos here = goal;
                if (Places.all(v.level(), v.blockPosition(), COURIER_RANGE, PressBlockEntity.class).stream()
                        .anyMatch(x -> !x.getBlockPos().closerThan(here, FACTORY) && ready(x.getBlockPos()) >= MIN_LOAD)) path = null; // inna fabryka ma juz pieniadze
                return;
            }
            for (PressBlockEntity x : Places.all(v.level(), goal, FACTORY, PressBlockEntity.class)) { // zbiera ze wszystkich pras w fabryce
                int n = Math.min(MAX_LOAD - v.cash, x.printed);
                x.printed -= n;
                v.cash += n;
                x.setChanged();
            }
            path = null;
            wait = 100;
        } else {
            path = null; // cel zniknal w trakcie kursu
            wait = 40;
        }
    }

    private void nextStop() {
        v.unpaid = false;
        v.stop = (v.stop + 1) % v.route.size();
    }

    /** Za kazdy przejazd przez bramke placi sie raz. */
    private void toll(BlockPos post) {
        if (post.equals(lastToll) || v.kind == Kind.POLICE || v.kind == Kind.VAN || !(v.level().getBlockEntity(post) instanceof TollBlockEntity be)) return;
        lastToll = post;
        v.tolls += be.price();
        be.add(be.price());
    }

    /** Mieszkaniec jedzie do mechanika po lepszy silnik. */
    private void toGarage() {
        if (goal == null || !goal.equals(v.garage)) {
            goal = v.garage;
            setPath(RoadPath.find(v.level(), v.blockPosition(), goal, 10));
        }
        status = "Jedzie do mechanika";
        if (path != null && !follow(0.5)) return;
        if (path != null && v.level().getBlockEntity(goal) instanceof ShopBlockEntity s) s.service(v);
        v.garage = null;
        goal = null;
        path = null;
        wait = 100;
    }

    private void patrol() {
        if (path == null) {
            BlockPos c = v.blockPosition();
            for (int i = 0; i < 6 && path == null; i++) {
                BlockPos p = c.offset(v.getRandom().nextInt(81) - 40, 0, v.getRandom().nextInt(81) - 40);
                BlockPos road = v.level().isLoaded(p) ? RoadPath.nearest(v.level(), p, 4) : null;
                if (road != null && road.distSqr(c) > 100) setPath(RoadPath.find(v.level(), c, road));
            }
            status = path == null ? "Nie widzi drogi do patrolowania" : v.civil ? "Jeździ po okolicy" : "Patroluje";
            if (path == null) {
                wait = 60;
                return;
            }
        }
        if (follow(0.5)) {
            path = null;
            wait = 20;
        }
    }

    // ---- policja ----

    private boolean chase() {
        if (v.tickCount % 10 == 0 && suspect == null) suspect = Police.findSuspect(v);
        if (suspect == null || suspect.isRemoved() || suspect.wanted <= 0 || suspect.distanceToSqr(v) > 96 * 96) {
            if (suspect != null) path = null;
            suspect = null;
            caught = 0;
            v.setSiren(false);
            return false;
        }
        v.setSiren(true);
        status = "Ściga: " + suspect.crime;
        Police.siren(v);
        double dist = Math.sqrt(suspect.distanceToSqr(v));
        if (suspect.heist != 0 && dist < 24 && v.tickCount % 30 == 0 && v.mobDriver() != null) {
            GunItem.effect((net.minecraft.server.level.ServerLevel) v.level(), v.mobDriver(), suspect.position().add(0, 0.4, 0));
            suspect.slow = 50; // strzal w opony
        }
        if (dist < 7 && (suspect.measured < 0.06 || suspect.heist != 0)) {
            if (suspect.measured < 0.06) brake();
            else steerTo(suspect.position(), suspect.measured);
            if (++caught > 30) Police.fine(suspect);
            return true;
        }
        caught = 0;
        if (path == null || v.tickCount % 20 == 0) setPath(RoadPath.find(v.level(), v.blockPosition(), suspect.blockPosition()));
        if (path == null || dist < 9) steerTo(suspect.position(), dist < 6 ? Math.min(v.maxSpeed(), suspect.measured) : v.maxSpeed());
        else follow(v.maxSpeed());
        return true;
    }

    // ---- zlodzieje ----

    private int timer;

    private void heist() {
        timer++;
        VaultBlockEntity bank = v.level().getBlockEntity(v.vault) instanceof VaultBlockEntity b ? b : null;
        if (bank == null || timer > 6000) {
            Robbery.vanish(v);
            return;
        }
        switch (v.heist) {
            case 1 -> {
                if (v.prey != null && (v.prey.isRemoved() || v.prey.cash == 0)) {
                    v.prey = null;
                    path = null;
                }
                if (v.prey != null) {
                    raidVan();
                    return;
                }
                if (path == null) setPath(RoadPath.find(v.level(), v.blockPosition(), v.vault, 10));
                if (path == null) Robbery.vanish(v);
                else if (follow(v.maxSpeed() * 0.8)) {
                    v.accomplice = v.getPassengers().size() > 1 && v.getPassengers().get(1) instanceof Staff s ? s : null;
                    if (v.accomplice != null) v.accomplice.stopRiding();
                    bank.alarm = 1200;
                    Robbery.alarm(v.level(), v.vault, "Napad na bank! Złodzieje przyjechali czarnym autem.");
                    Robbery.wanted(v, "napad na bank");
                    step(2);
                }
            }
            case 2 -> {
                brake();
                boolean gone = v.accomplice == null || !v.accomplice.isAlive() || v.accomplice.role() != Staff.Role.THIEF;
                if (gone || timer > 700) flee();
                else if (v.accomplice.distanceToSqr(v.vault.getCenter()) < 12) {
                    if (++caught < 100) return;
                    v.cash = Math.min(Robbery.MAX_LOOT, bank.cash);
                    bank.add(-v.cash);
                    step(3);
                }
            }
            case 3 -> {
                brake();
                Staff s = v.accomplice;
                if (s == null || !s.isAlive() || s.role() != Staff.Role.THIEF) {
                    bank.add(v.cash); // zlapany z workiem w reku
                    v.cash = 0;
                    flee();
                } else {
                    s.getNavigation().moveTo(v, 0.8);
                    if (s.distanceToSqr(v) > 9 && timer < 200) return;
                    s.startRiding(v, true);
                    s.setNoAi(true);
                    v.accomplice = null;
                    flee();
                }
            }
            default -> {
                if (v.wanted < 2 || timer > 1800) {
                    Robbery.alarm(v.level(), v.vault, "Złodzieje uciekli" + (v.cash > 0 ? " z " + v.cash + " zł" : " z niczym") + "!");
                    Robbery.vanish(v);
                    return;
                }
                if (path == null) for (int i = 0; i < 4 && path == null; i++) {
                    BlockPos p = v.blockPosition().offset(v.getRandom().nextInt(121) - 60, 0, v.getRandom().nextInt(121) - 60);
                    BlockPos road = v.level().isLoaded(p) ? RoadPath.nearest(v.level(), p, 4) : null;
                    if (road != null && road.distSqr(v.blockPosition()) > 100) setPath(RoadPath.find(v.level(), v.blockPosition(), road));
                }
                if (path == null) brake();
                else if (follow(v.maxSpeed())) path = null;
            }
        }
    }

    private void step(int n) {
        v.heist = n;
        timer = 0;
        caught = 0;
        path = null;
    }

    private void flee() {
        step(4);
        Robbery.wanted(v, "napad");
    }

    /** Zajezdzaja droge furgonetce i zabieraja gotowke. Przy fabryce czekaja, az odjedzie. */
    private void raidVan() {
        double d = Math.sqrt(v.distanceToSqr(v.prey));
        if (timer % 20 == 1 || path == null) setPath(RoadPath.find(v.level(), v.blockPosition(), v.prey.blockPosition()));
        if (timer > 1200) v.prey = null;
        else if (d < 7) {
            brake();
            if (Places.nearest(v.level(), v.prey.blockPosition(), 16, PressBlockEntity.class) != null) return;
            if (caught++ == 0) {
                Robbery.alarm(v.level(), v.blockPosition(), "Złodzieje napadli na furgonetkę bankową!");
                Robbery.wanted(v, "napad na furgonetkę");
            }
            v.prey.slow = 40;
            if (caught % 20 == 0 && v.mobDriver() != null) GunItem.effect((net.minecraft.server.level.ServerLevel) v.level(), v.mobDriver(), v.prey.position().add(0, 0.5, 0));
            if (caught < 100) return;
            v.cash = v.prey.cash;
            v.prey.cash = 0;
            v.prey = null;
            flee();
        } else if (path != null) follow(v.maxSpeed());
        else brake();
    }

    // ---- prowadzenie ----

    /** Jedzie po trasie, zwraca true na koncu. */
    private boolean follow(double max) {
        while (at < path.size() && flat(path.get(at)) < 2.2) at++;
        if (at >= path.size()) {
            v.speed = Math.min(v.speed, 0.1);
            return true;
        }
        int next = Math.min(at + 2, path.size() - 1);
        Vec3 to = Vec3.atBottomCenterOf(path.get(next));
        if (next < path.size() - 1) to = keepRight(to, path.get(Math.max(0, next - 1)), path.get(next));
        double left = path.size() - at;
        double target = Math.min(max, 0.12 + left * 0.05);
        if (obstacle()) {
            blocked++;
            brake();
            still = 0;
            return false;
        }
        blocked = 0;
        steerTo(to, target);
        still = v.position().distanceToSqr(lastPos) < 0.0009 ? still + 1 : 0;
        lastPos = v.position();
        if (still > 100) { // utknal: wraca na srodek drogi
            BlockPos p = path.get(at);
            v.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, v.getYRot(), 0);
            still = 0;
        }
        return false;
    }

    private double flat(BlockPos p) {
        return Vec3.atBottomCenterOf(p).subtract(v.position()).horizontalDistance();
    }

    /** Ruch prawostronny, jesli droga jest dosc szeroka. */
    private Vec3 keepRight(Vec3 to, BlockPos a, BlockPos b) {
        int dx = Integer.signum(b.getX() - a.getX()), dz = Integer.signum(b.getZ() - a.getZ());
        if (dx != 0 && dz != 0 || dx == 0 && dz == 0) return to;
        BlockPos road = b.below();
        boolean wide = RoadPath.isRoad(v.level(), road.offset(-dz, 0, dx)) && RoadPath.isRoad(v.level(), road.offset(-dz * 2, 0, dx * 2));
        return wide ? to.add(-dz, 0, dx) : to;
    }

    private void steerTo(Vec3 to, double target) {
        Vec3 d = to.subtract(v.position());
        float want = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float diff = Mth.wrapDegrees(want - v.getYRot());
        v.setYRot(v.getYRot() + Mth.clamp(diff, -9, 9));
        double t = Math.abs(diff) > 60 ? Math.min(target, 0.1) : Math.abs(diff) > 20 ? Math.min(target, 0.25) : target;
        v.speed += Mth.clamp(t - v.speed, -0.08, 0.03);
    }

    private boolean obstacle() {
        Level level = v.level();
        Vec3 f = v.forward();
        boolean stop = false;
        for (int i = 1; i <= 6; i++) {
            for (int w = -1; w <= 1; w++) {
                BlockPos p = BlockPos.containing(v.getX() + f.x * i - f.z * w, v.getY() + 0.5, v.getZ() + f.z * i + f.x * w);
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof GateArmBlock) {
                    BlockPos post = GateArmBlock.post(level, p);
                    if (post != null && i <= 4) toll(post);
                    if (s.getValue(GateArmBlock.OPEN)) continue;
                    if (post != null) GatePostBlock.openFor(level, post, 40);
                    stop |= i <= 4;
                } else if (s.getBlock() instanceof GarageDoorBlock && !s.getValue(GarageDoorBlock.OPEN)) {
                    GarageDoorBlock.openFor(level, p, 40);
                    stop |= i <= 4;
                }
            }
        }
        if (stop || blocked > 200) return stop;
        double reach = v.kind == Kind.TRUCK ? 3.4 : 2.8;
        AABB front = AABB.ofSize(v.position().add(f.x * reach, 0.9, f.z * reach), 1.8, 1.4, 1.8);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, front)) if (e.getVehicle() == null) return true;
        for (Vehicle o : level.getEntitiesOfClass(Vehicle.class, front, o -> o != v)) {
            if (o.forward().dot(f) > 0.3) return true; // tylko auta jadace w te sama strone
        }
        return false;
    }
}
