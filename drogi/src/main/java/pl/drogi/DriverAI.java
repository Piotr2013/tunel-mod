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
    private int pass;
    final Signs signs;
    /** Stoi za kims, kto czeka przed swiatlami albo znakiem. */
    private boolean queue;
    @Nullable private BlockPos station;
    @Nullable private BlockPos lastToll;
    private int noStation;
    @Nullable private BlockPos goal;
    String status = "Czeka na trasę";

    DriverAI(Vehicle v) {
        this.v = v;
        this.signs = new Signs(v);
    }

    void tick() {
        if (lastToll != null && !lastToll.closerThan(v.blockPosition(), 14)) lastToll = null;
        if (v.race != null) {
            race();
            return;
        }
        if (v.taxi != null) {
            taxi(v.taxi);
            return;
        }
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
        if (HouseTrip.active(v)) HouseTrip.tick(v, this);
        else if (v.kind == Kind.FIRETRUCK) fireService();
        else if (v.kind == Kind.AMBULANCE) ambulance();
        else if (v.kind == Kind.VAN) courier();
        else if (v.kind == Kind.MAIL) mailRound();
        else if (v.kind == Kind.BUS) busRound();
        else if (!v.route.isEmpty()) deliver();
        else if (v.civil && v.garage != null) toGarage();
        else if (v.kind == Kind.POLICE || v.civil) patrol();
        else brake();
    }

    /** Powolny dojazd prosto do punktu poza droga. */
    boolean roll(Vec3 to, double max) {
        double left = to.subtract(v.position()).horizontalDistance();
        if (left < 0.7) {
            path = null;
            return true;
        }
        if (pass > 0) pass--;
        if (obstacle()) {
            if (++blocked > 100) pass = 60;
            brake();
            return false;
        }
        blocked = 0;
        steerTo(to, Math.min(max, 0.05 + left * 0.06));
        return false;
    }

    boolean plan(BlockPos from, BlockPos to, int reach) {
        goal = to;
        setPath(RoadPath.find(v.level(), from, to, reach));
        return path != null;
    }

    /** Jedzie dalej, a po wczytaniu swiata szuka trasy od nowa. Bez trasy tez zwraca true. */
    boolean resume(@Nullable BlockPos to, int reach) {
        if (path == null || to != null && !to.equals(goal)) {
            if (to == null || !plan(v.blockPosition(), to, reach)) return true;
        }
        if (!follow(v.maxSpeed() * 0.6)) return false;
        path = null;
        return true;
    }

    void rest(int ticks) {
        wait = ticks;
        path = null;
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
        if (v.level().getBlockEntity(stop) instanceof TransferBlockEntity t) t.exchange(v);
        else StopBlock.transfer(v.level(), stop, v.trunk);
        BlockState s = v.level().getBlockState(stop);
        if (s.getBlock() instanceof StopBlock && s.getValue(StopBlock.UNLOAD)) v.unpaid = true;
        else nextStop();
    }

    /** Ile gotowki czeka razem we wszystkich prasach jednej fabryki. */
    static int ready(Level level, BlockPos press) {
        return Places.all(level, press, FACTORY, PressBlockEntity.class).stream().mapToInt(x -> x.printed).sum();
    }

    /** Zbiera gotowke ze wszystkich pras fabryki, najwyzej pelny kurs. */
    static void collect(Vehicle v, BlockPos press) {
        for (PressBlockEntity x : Places.all(v.level(), press, FACTORY, PressBlockEntity.class)) {
            int n = Math.min(MAX_LOAD - v.cash, x.printed);
            x.printed -= n;
            v.cash += n;
            x.setChanged();
        }
    }

    /** Punkty przeladunku w zasiegu, w ktorych auto oddaje (true) albo zabiera pieniadze. */
    private List<TransferBlockEntity> points(boolean drop) {
        return Places.all(v.level(), v.blockPosition(), COURIER_RANGE, TransferBlockEntity.class).stream().filter(x -> x.toAir() == drop).toList();
    }

    /** Skad furgonetka moze wziac pieniadze i ile ich tam czeka. */
    private int waiting(BlockPos p) {
        return v.level().getBlockEntity(p) instanceof TransferBlockEntity t ? t.toAir() ? 0 : t.cash : v.level().getBlockEntity(p) instanceof PressBlockEntity ? ready(v.level(), p) : 0;
    }

    /** Furgonetka: z fabryki albo od helikoptera do skarbca albo do helikoptera, i z powrotem. */
    private void courier() {
        boolean loaded = v.cash > 0;
        if (path == null) {
            goal = null;
            List<BlockPos> options = new java.util.ArrayList<>();
            if (loaded) {
                points(true).forEach(x -> options.add(x.getBlockPos())); // punkt "z auta do helikoptera" jest wazniejszy niz bank
                Places.all(v.level(), v.blockPosition(), COURIER_RANGE, VaultBlockEntity.class).forEach(x -> options.add(x.getBlockPos()));
            } else {
                // najpierw miejsca, w ktorych czeka juz gotowka na caly kurs
                List<BlockPos> all = new java.util.ArrayList<>(points(false).stream().map(x -> x.getBlockPos()).toList());
                Places.all(v.level(), v.blockPosition(), COURIER_RANGE, PressBlockEntity.class).forEach(x -> all.add(x.getBlockPos()));
                all.stream().filter(x -> waiting(x) >= MIN_LOAD).forEach(options::add);
                all.stream().filter(x -> !options.contains(x)).forEach(options::add);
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
        boolean point = v.level().getBlockEntity(goal) instanceof TransferBlockEntity;
        status = loaded ? "Wiezie " + v.cash + " zł do " + (point ? "helikoptera" : "banku") : point ? "Jedzie po pieniądze od helikoptera" : "Jedzie po pieniądze do fabryki";
        if (!follow(v.maxSpeed() * 0.7)) return;
        if (loaded && v.level().getBlockEntity(goal) instanceof VaultBlockEntity vault) {
            vault.add(Math.max(0, v.cash - Wages.COURIER)); // konwojent bierze swoje
            v.cash = 0;
            path = null;
            wait = 100;
        } else if (loaded && v.level().getBlockEntity(goal) instanceof TransferBlockEntity t && t.toAir()) {
            t.cash += v.cash;
            v.cash = 0;
            t.done();
            path = null;
            wait = 100;
        } else if (!loaded && (v.level().getBlockEntity(goal) instanceof PressBlockEntity || v.level().getBlockEntity(goal) instanceof TransferBlockEntity t && !t.toAir())) {
            BlockPos here = goal;
            if (waiting(here) < MIN_LOAD) {
                status = point ? "Czeka na helikopter z pieniędzmi. W punkcie jest " + waiting(here) + " zł z " + MIN_LOAD
                        : "Czeka pod fabryką. Gotowe jest " + waiting(here) + " zł z " + MIN_LOAD + ". Sprawdź papier i drukarzy";
                wait = 40;
                boolean other = points(false).stream().anyMatch(x -> !x.getBlockPos().equals(here) && x.cash >= MIN_LOAD)
                        || Places.all(v.level(), v.blockPosition(), COURIER_RANGE, PressBlockEntity.class).stream().anyMatch(x -> !x.getBlockPos().closerThan(here, FACTORY) && waiting(x.getBlockPos()) >= MIN_LOAD);
                if (other) path = null; // gdzie indziej sa juz pieniadze
                return;
            }
            if (v.level().getBlockEntity(here) instanceof TransferBlockEntity t) {
                int n = Math.min(MAX_LOAD, t.cash);
                t.cash -= n;
                v.cash += n;
                t.done();
            } else collect(v, here);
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
        if (post.equals(lastToll) || v.kind.ownColors() || !(v.level().getBlockEntity(post) instanceof TollBlockEntity be)) return;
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
        if ((suspect.heist != 0 || suspect.racing()) && dist < 24 && v.tickCount % 30 == 0 && v.mobDriver() != null) {
            GunItem.effect((net.minecraft.server.level.ServerLevel) v.level(), v.mobDriver(), suspect.position().add(0, 0.4, 0));
            suspect.slow = 50; // strzal w opony
        }
        if (dist < 7 && (suspect.measured < 0.06 || (suspect.heist != 0 || suspect.racing()))) {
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

    // ---- straz i pogotowie ----

    private static final int CALL_RANGE = 160;
    private static final int HOSE = 16;
    @Nullable private BlockPos call;
    @Nullable private Staff casualty;

    /** 1 = na miejscu, 0 = jedzie, -1 = nie ma drogi. */
    private int drive(BlockPos to, int reach, double speed) {
        if (path == null || !to.equals(goal)) {
            goal = to;
            setPath(RoadPath.find(v.level(), v.blockPosition(), to, reach, !v.siren()));
            if (path == null) return -1;
        }
        return follow(speed) ? 1 : 0;
    }

    private void alarm(boolean on) {
        v.setSiren(on);
        if (on) Police.siren(v);
    }

    private void goHome(String waiting) {
        alarm(false);
        if (v.home == null || Math.sqrt(v.home.distToCenterSqr(v.position())) < 2.5) {
            brake();
            path = null;
            status = waiting;
            return;
        }
        status = "Wraca do bazy";
        if (drive(v.home, 4, v.maxSpeed() * 0.5) != 0) {
            brake();
            status = waiting;
        }
    }

    private void fireService() {
        var level = (net.minecraft.server.level.ServerLevel) v.level();
        if (call != null && !Incidents.burning(level, call)) call = Incidents.nearestFire(level, call, 24);
        if (call == null && v.tickCount % 20 == 0) {
            call = Incidents.nearestFire(level, v.blockPosition(), CALL_RANGE);
            if (call != null) path = null;
        }
        if (call == null) {
            goHome("Czeka na wezwanie");
            return;
        }
        alarm(true);
        double d = Math.sqrt(call.distToCenterSqr(v.position()));
        int r = d < HOSE ? 1 : drive(call, 14, v.maxSpeed());
        if (r == 0) status = "Jedzie do pożaru!";
        else if (r < 0) {
            status = "Nie ma drogi do pożaru";
            call = null;
            wait = 100;
            alarm(false);
        } else {
            brake();
            status = "Gasi pożar";
            if (v.tickCount % 8 == 0 && v.speed < 0.05) {
                Incidents.line(level, v.position().add(0, 2.9, 0), call.getCenter(), net.minecraft.core.particles.ParticleTypes.SPLASH);
                Incidents.line(level, v.position().add(0, 2.9, 0), call.getCenter(), net.minecraft.core.particles.ParticleTypes.FALLING_WATER);
                if (v.tickCount % 24 == 0) {
                    BlockPos p = call;
                    Incidents.extinguish(level, p);
                    call = Incidents.nearestFire(level, p, 24);
                    if (call == null) {
                        Payroll.near(level, p, "§aStraż ugasiła pożar!");
                        News.add(level, "Strażacy ugasili pożar. Brawo!");
                    }
                }
            }
        }
    }

    private void ambulance() {
        var level = (net.minecraft.server.level.ServerLevel) v.level();
        Staff inside = null;
        for (var e : v.getPassengers()) if (e instanceof Staff s && s.role() == Staff.Role.INJURED) inside = s;
        if (inside != null) {
            EmergencyBlockEntity hospital = hospital();
            alarm(true);
            status = "Wiezie pacjenta do szpitala";
            if (hospital == null) {
                Incidents.release(inside, v.blockPosition());
                return;
            }
            int r = Math.sqrt(hospital.getBlockPos().distToCenterSqr(v.position())) < 12 ? 1 : drive(hospital.getBlockPos(), 14, v.maxSpeed());
            if (r == 0) return;
            Incidents.admit(inside, hospital.getBlockPos());
            path = null;
            wait = 60;
            Payroll.near(level, v.blockPosition(), "§aKaretka dowiozła pacjenta do szpitala.");
            return;
        }
        if (casualty != null && (!casualty.isAlive() || casualty.isPassenger() || casualty.role() != Staff.Role.INJURED)) casualty = null;
        if (casualty == null && v.tickCount % 20 == 0) {
            casualty = Incidents.nearestCasualty(level, v.blockPosition(), CALL_RANGE);
            timer = 0;
            if (casualty != null) path = null;
        }
        if (casualty == null) {
            goHome("Czeka na wezwanie");
            return;
        }
        alarm(true);
        double d = casualty.distanceTo(v);
        int r = d < 8 ? 1 : drive(casualty.blockPosition(), 10, v.maxSpeed());
        if (r == 0) status = "Jedzie do wypadku!";
        else if (r < 0 || d > 16) {
            status = "Nie ma drogi do poszkodowanego";
            casualty = null;
            wait = 100;
            alarm(false);
        } else {
            brake();
            status = "Ratownik opatruje poszkodowanego";
            if (v.tickCount % 10 == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, casualty.getX(), casualty.getY() + 0.7, casualty.getZ(), 1, 0.3, 0.2, 0.3, 0);
            if (++timer < 100) return;
            path = null;
            if (hospital() == null) Incidents.release(casualty, null); // bez szpitala pomaga na miejscu
            else casualty.startRiding(v, true);
            casualty = null;
        }
    }

    @Nullable
    private EmergencyBlockEntity hospital() {
        for (EmergencyBlockEntity e : Places.all(v.level(), v.blockPosition(), CALL_RANGE, EmergencyBlockEntity.class)) if (!e.fire()) return e;
        return null;
    }

    // ---- poczta ----

    @Nullable private MailData.Mail letter;
    /** Dokad jedzie z tym listem. Adresat moze chodzic, ale trasa zostaje ta sama. */
    @Nullable private BlockPos letterTo;

    /** Odbiera listy z poczty i rozwozi je po kolei, na koncu wraca do bazy. */
    private void mailRound() {
        var level = (net.minecraft.server.level.ServerLevel) v.level();
        MailData data = MailData.get(level);
        if (letter != null && !data.moving.contains(letter)) letter = null;
        if (letter == null) {
            letter = data.moving.stream().filter(m -> m.stage == MailData.IN_VAN && v.getUUID().equals(m.van)).findFirst().orElse(null);
            letterTo = letter == null ? null : addressee(data, letter);
            path = null;
            if (letter != null && letterTo == null) { // gracz bez skrzynki odbierze na poczcie, a nieobecny mieszkaniec poczeka
                data.deliver(level, letter);
                letter = null;
                return;
            }
        }
        if (letter != null) {
            status = "Wiezie list: " + letter.toName;
            int r = drive(letterTo, 12, v.maxSpeed() * 0.6);
            if (r == 0) return;
            data.deliver(level, letter); // na miejscu albo bez drogi: ostatni kawalek idzie na piechote
            letter = null;
            path = null;
            wait = 60;
            return;
        }
        if (data.moving.stream().noneMatch(m -> m.stage == MailData.POSTED)) {
            goHome("Czeka na nowe listy");
            return;
        }
        PostBlockEntity office = Places.nearest(level, v.blockPosition(), CALL_RANGE, PostBlockEntity.class);
        if (office == null) {
            status = "Nie widzi poczty w promieniu " + CALL_RANGE + " bloków";
            wait = 100;
            return;
        }
        status = "Jedzie na pocztę po listy";
        int r = drive(office.getBlockPos(), 12, v.maxSpeed() * 0.6);
        if (r == 0) return;
        path = null;
        wait = r > 0 ? 40 : 200;
        if (r < 0) {
            status = "Nie ma drogi na pocztę";
            return;
        }
        int n = 0;
        for (MailData.Mail m : data.moving) {
            if (m.stage != MailData.POSTED || n++ >= 10) continue;
            m.stage = MailData.IN_VAN;
            m.van = v.getUUID();
            m.due = level.getServer().overworld().getGameTime() + MailData.SLOW; // na wypadek, gdyby auto utknelo
        }
        data.setDirty();
    }

    @Nullable
    private BlockPos addressee(MailData data, MailData.Mail m) {
        if (m.player) return v.level().dimension() == net.minecraft.world.level.Level.OVERWORLD ? data.boxes.get(m.to) : null;
        var e = MailData.find(v.level().getServer(), m.to);
        return e == null || e.level() != v.level() ? null : e.blockPosition();
    }

    // ---- wyscig ----

    private void race() {
        status = "Ściga się";
        if (v.race.countdown > 0) {
            brake();
            return;
        }
        if (path == null) setPath(RoadPath.find(v.level(), v.blockPosition(), v.race.finish, 5, false));
        if (path == null) {
            v.race.lost(v);
            brake();
        } else if (path.isEmpty() || follow(v.maxSpeed() * 0.9)) {
            v.race.arrived(v);
            brake();
        }
    }

    // ---- taksowka ----

    private void taxi(Taxi x) {
        x.timer++;
        if (x.who.isRemoved() || x.who.level() != v.level() || x.timer > 4800) {
            Robbery.vanish(v);
            return;
        }
        switch (x.state) {
            case Taxi.COMING -> {
                status = "Taksówka jedzie po Ciebie";
                if (v.distanceToSqr(x.who) > 64 && drive(x.pickup, 5, v.maxSpeed() * 0.7) == 0) return;
                path = null;
                x.state = Taxi.WAITING;
                x.timer = 0;
                Drogi.say(x.who, "§eTaksówka czeka! §fWsiadaj, stoi " + (int) v.distanceTo(x.who) + " m od Ciebie.");
            }
            case Taxi.WAITING -> {
                status = "Taksówka czeka na Ciebie";
                brake();
                if (x.aboard(v)) {
                    x.state = Taxi.DRIVING;
                    x.timer = 0;
                    Drogi.say(x.who, "Taksówkarz: Jedziemy! Cel: " + x.name + ".");
                } else if (x.timer > 1200) {
                    Drogi.say(x.who, "§eTaksówkarz nie doczekał się i odjechał.");
                    Robbery.vanish(v);
                }
            }
            case Taxi.DRIVING -> {
                status = "Kurs: " + x.name;
                boolean near = Math.sqrt(x.dest.distToCenterSqr(v.position())) < 9;
                if (x.aboard(v) && !near && drive(x.dest, 14, v.maxSpeed() * 0.7) == 0) return;
                if (x.aboard(v)) {
                    Drogi.say(x.who, "§aTaksówkarz: Jesteśmy na miejscu! §f" + x.name + ".");
                    x.who.stopRiding();
                }
                path = null;
                x.state = Taxi.DONE;
                x.timer = 0;
            }
            default -> {
                status = "Kurs skończony";
                brake();
                if (x.timer > 100) Robbery.vanish(v);
            }
        }
    }

    // ---- autobus ----

    private final java.util.Set<BlockPos> served = new java.util.HashSet<>();
    @Nullable private BlockPos busStop;

    /** Objezdza wszystkie przystanki w zasiegu, zawsze do najblizszego jeszcze nieodwiedzonego. */
    private void busRound() {
        if (busStop != null && v.level().isLoaded(busStop) && !(v.level().getBlockEntity(busStop) instanceof BusStopBlockEntity)) busStop = null;
        if (busStop == null) {
            List<BlockPos> all = Places.all(v.level(), v.blockPosition(), BusStopBlockEntity.RANGE, BusStopBlockEntity.class).stream().map(b -> b.getBlockPos()).toList();
            if (all.isEmpty()) {
                goHome("Nie widzi przystanków autobusowych");
                return;
            }
            if (served.containsAll(all)) {
                served.clear();
                if (all.size() > 1) served.add(all.getFirst()); // przy tym wlasnie stoi
            }
            for (BlockPos p : all) if (busStop == null && !served.contains(p)) busStop = p;
            path = null;
        }
        BusStopBlockEntity stop = v.level().getBlockEntity(busStop) instanceof BusStopBlockEntity b ? b : null;
        if (path == null) status = "Następny przystanek: " + (stop == null ? "?" : stop.title());
        int r = drive(busStop, 9, v.maxSpeed() * 0.6);
        if (r == 0) return;
        path = null;
        served.add(busStop);
        busStop = null;
        if (r < 0) {
            status = "Nie ma drogi do przystanku. Droga musi dochodzić do 9 bloków od słupka";
            wait = 100;
            return;
        }
        if (stop != null) stop.serve(v);
        wait = 100;
    }

    // ---- zlodzieje ----

    private int timer;

    private void heist() {
        timer++;
        BlockState target = v.level().getBlockState(v.vault);
        if (!Targets.is(target) || timer > 6000) {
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
                    HoldUp.ring(v.level(), v.vault);
                    Robbery.alarm(v.level(), v.vault, "Napad na " + Targets.name(target) + "! Złodzieje przyjechali czarnym autem.");
                    Robbery.wanted(v, "napad na " + Targets.name(target));
                    step(2);
                }
            }
            case 2 -> {
                brake();
                boolean gone = v.accomplice == null || !v.accomplice.isAlive() || v.accomplice.role() != Staff.Role.THIEF;
                if (gone || timer > 700) flee();
                else if (v.accomplice.distanceToSqr(v.vault.getCenter()) < 12) {
                    if (++caught < 100) return;
                    v.cash = Math.min(Robbery.MAX_LOOT, Targets.cash(v.level(), v.vault));
                    Targets.take(v.level(), v.vault, v.cash);
                    step(3);
                }
            }
            case 3 -> {
                brake();
                Staff s = v.accomplice;
                if (s == null || !s.isAlive() || s.role() != Staff.Role.THIEF) {
                    Targets.take(v.level(), v.vault, -v.cash); // zlapany z workiem w reku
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

    /** Zajezdzaja droge furgonetce i zabieraja gotowke. */
    private void raidVan() {
        double d = Math.sqrt(v.distanceToSqr(v.prey));
        if (timer % 20 == 1 || path == null) setPath(RoadPath.find(v.level(), v.blockPosition(), v.prey.blockPosition()));
        if (timer > 1200) v.prey = null;
        else if (d < 7) {
            brake();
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
        for (int i = Math.min(at + 6, path.size() - 1); i >= at; i--) if (flat(path.get(i)) < 2.2) { // sciety zakret tez zalicza punkty
            at = i + 1;
            break;
        }
        if (at >= path.size()) {
            v.speed = Math.min(v.speed, 0.1);
            return true;
        }
        int next = Math.min(at + 2, path.size() - 1);
        Vec3 to = Vec3.atBottomCenterOf(path.get(next));
        if (next < path.size() - 1) to = keepRight(to, path.get(Math.max(0, next - 1)), path.get(next));
        double left = path.size() - at;
        double target = Math.min(max, 0.12 + Math.min(left, straight()) * 0.05);
        if (pass > 0) pass--;
        if (obstacle()) {
            if (queue) blocked = 0;
            else if (++blocked > (v.siren() || v.race != null ? 30 : 200)) pass = 50; // omija stojace auto lewa strona
            brake();
            still = 0;
            return false;
        }
        blocked = 0;
        target = signs.obey(target);
        if (signs.holding && target <= 0) {
            status = signs.why;
            brake();
            still = 0;
            return false;
        }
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

    /** Ile punktow prosto przed autem: przed zakretem trzeba zwolnic. */
    private int straight() {
        if (at + 1 >= path.size()) return 1;
        BlockPos d = path.get(at + 1).subtract(path.get(at));
        int n = 1;
        for (int i = at + 1; i + 1 < path.size() && n < 24; i++, n++) {
            BlockPos e = path.get(i + 1).subtract(path.get(i));
            if (e.getX() * d.getX() + e.getZ() * d.getZ() <= 0) return n + 2;
        }
        return 24;
    }

    boolean waiting() {
        return signs.holding || queue;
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
        return !wide ? to : pass > 0 ? to.add(dz, 0, -dx) : to.add(-dz, 0, dx);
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
        queue = false;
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
        if (stop || pass > 0) return stop;
        double reach = v.kind.big() ? 3.4 : 2.8;
        AABB front = AABB.ofSize(v.position().add(f.x * reach, 0.9, f.z * reach), 1.8, 1.4, 1.8);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, front)) if (e.getVehicle() == null) return true;
        for (Vehicle o : level.getEntitiesOfClass(Vehicle.class, front, o -> o != v)) {
            if (o.forward().dot(f) > 0.3) { // tylko auta jadace w te sama strone
                queue = o.mobDriver() != null && o.waiting();
                return true;
            }
        }
        return false;
    }
}
